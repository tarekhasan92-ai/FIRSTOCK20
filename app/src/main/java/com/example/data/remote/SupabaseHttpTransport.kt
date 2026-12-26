package com.example.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class SupabaseHttpTransport(
    override val config: SupabaseConfig = SupabaseConfig(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) : CloudSyncTransport {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun requireConfig() {
        if (!config.isConfigured) {
            throw IllegalStateException("SUPABASE_ANON_KEY is not configured")
        }
    }

    private fun Request.Builder.withSupabaseAuth(prefer: String? = null): Request.Builder {
        val key = config.anonKey
        val userJwt = SupabaseAuthSession.activeAccessTokenOrNull()
        header("apikey", key)
        // Prefer user JWT when signed in (required for strict RLS); fallback to anon JWT when present.
        if (!userJwt.isNullOrBlank()) {
            header("Authorization", "Bearer $userJwt")
        } else if (key.count { it == '.' } == 2) {
            header("Authorization", "Bearer $key")
        }
        header("Accept", "application/json")
        if (!prefer.isNullOrBlank()) {
            header("Prefer", prefer)
        }
        return this
    }

    override suspend fun checkTablesReady(): RemoteHealthResult = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext RemoteHealthResult(ok = false, error = "SUPABASE_ANON_KEY missing")
        }
        val missing = mutableListOf<String>()
        var firstError: String? = null
        for (table in SupabaseSchema.ALL_REMOTE_TABLES) {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/$table?select=*&limit=1")
                .withSupabaseAuth()
                .get()
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val bodyText = resp.body?.string().orEmpty()
                        if (resp.code == 404 || bodyText.contains("PGRST205") || bodyText.contains("does not exist")) {
                            missing.add(table)
                        } else if (firstError == null) {
                            firstError = "HTTP ${resp.code}: ${bodyText.take(180)}"
                        }
                    }
                }
            }.onFailure { e ->
                if (firstError == null) {
                    firstError = e.message ?: "Network error"
                }
            }
        }
        RemoteHealthResult(
            ok = missing.isEmpty() && firstError == null,
            missingTables = missing,
            error = if (missing.isNotEmpty()) "Missing tables: ${missing.take(5).joinToString(", ")}" else firstError
        )
    }

    override suspend fun fetchTableRows(tableName: String): JSONArray = withContext(Dispatchers.IO) {
        requireConfig()
        val combined = JSONArray()
        var offset = 0
        val pageSize = 1000
        val orderCol = SupabaseSchema.TABLE_SPECS_BY_NAME[tableName]?.primaryKey
            ?: if (tableName == SupabaseSchema.TABLE_DELETED_RECORDS || tableName == SupabaseSchema.TABLE_SETTINGS) "id" else null
        while (true) {
            val orderParam = if (orderCol != null) "&order=${URLEncoder.encode(orderCol, "UTF-8")}.asc" else ""
            val url = "${config.url}/rest/v1/$tableName?select=*$orderParam&limit=$pageSize&offset=$offset"
            val req = Request.Builder()
                .url(url)
                .withSupabaseAuth()
                .get()
                .build()
            val pageArray = client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Supabase GET $tableName failed (${resp.code}): ${body.take(220)}")
                }
                JSONArray(if (body.isBlank()) "[]" else body)
            }
            for (i in 0 until pageArray.length()) {
                combined.put(pageArray.getJSONObject(i))
            }
            if (pageArray.length() < pageSize) break
            offset += pageSize
        }
        combined
    }

    override suspend fun upsertRows(
        tableName: String,
        conflictColumns: String,
        rows: JSONArray
    ) = withContext(Dispatchers.IO) {
        requireConfig()
        if (rows.length() == 0) return@withContext

        val chunkSize = 250
        var idx = 0
        while (idx < rows.length()) {
            val end = minOf(idx + chunkSize, rows.length())
            val normalizedChunk = normalizeChunkKeys(rows, idx, end)
            val encConflict = URLEncoder.encode(conflictColumns, "UTF-8")
            val url = "${config.url}/rest/v1/$tableName?on_conflict=$encConflict"
            val body = normalizedChunk.toString().toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url(url)
                .withSupabaseAuth(prefer = "resolution=merge-duplicates,return=minimal")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Supabase UPSERT $tableName failed (${resp.code}): ${respBody.take(240)}")
                }
            }
            idx = end
        }
    }

    override suspend fun deleteRow(
        tableName: String,
        primaryKeyColumn: String,
        recordId: String
    ) = withContext(Dispatchers.IO) {
        requireConfig()
        val encodedId = URLEncoder.encode(recordId, "UTF-8")
        val url = "${config.url}/rest/v1/$tableName?$primaryKeyColumn=eq.$encodedId"
        val req = Request.Builder()
            .url(url)
            .withSupabaseAuth(prefer = "return=minimal")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful && resp.code != 404) {
                throw IllegalStateException("Supabase DELETE $tableName/$recordId failed (${resp.code}): ${respBody.take(220)}")
            }
        }
    }

    override suspend fun fetchSettings(): JSONObject? = withContext(Dispatchers.IO) {
        requireConfig()
        val url = "${config.url}/rest/v1/${SupabaseSchema.TABLE_SETTINGS}?id=eq.global&select=*&limit=1"
        val req = Request.Builder()
            .url(url)
            .withSupabaseAuth()
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Supabase GET settings failed (${resp.code}): ${body.take(220)}")
            }
            val arr = JSONArray(if (body.isBlank()) "[]" else body)
            if (arr.length() == 0) null else arr.getJSONObject(0)
        }
    }

    override suspend fun upsertSettings(settingsRow: JSONObject) = withContext(Dispatchers.IO) {
        requireConfig()
        val payload = JSONArray().put(settingsRow)
        upsertRows(SupabaseSchema.TABLE_SETTINGS, "id", payload)
    }

    override suspend fun fetchDeletedRecords(): List<RemoteTombstone> = withContext(Dispatchers.IO) {
        requireConfig()
        val arr = fetchTableRows(SupabaseSchema.TABLE_DELETED_RECORDS)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val table = o.optString("table_name")
                val recordId = o.optString("record_id")
                val deletedAt = o.optLong("deleted_at", 0L)
                if (id.isNotBlank() && table.isNotBlank() && recordId.isNotBlank()) {
                    add(RemoteTombstone(id, table, recordId, deletedAt))
                }
            }
        }
    }

    override suspend fun insertDeletedRecords(tombstones: List<RemoteTombstone>) {
        if (tombstones.isEmpty()) return
        val arr = JSONArray()
        tombstones.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("table_name", t.tableName)
                    .put("record_id", t.recordId)
                    .put("deleted_at", t.deletedAt)
            )
        }
        upsertRows(SupabaseSchema.TABLE_DELETED_RECORDS, "id", arr)
    }

    override fun observeRealtimeEvents(
        onStateChanged: (Boolean) -> Unit,
        onTableChanged: (String) -> Unit
    ): AutoCloseable {
        if (!config.isConfigured) {
            onStateChanged(false)
            return AutoCloseable {}
        }

        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + kotlinx.coroutines.CoroutineExceptionHandler { _, _ ->
                onStateChanged(false)
            }
        )
        val closed = AtomicBoolean(false)
        val refCounter = AtomicInteger(1)
        var activeSocket: WebSocket? = null
        var heartbeatJob: Job? = null
        var reconnectJob: Job? = null
        var backoffMs = 2_000L

        fun scheduleConnect() {
            if (closed.get()) return
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                val delayNow = backoffMs
                delay(delayNow)
                backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
                if (!closed.get()) {
                    val req = runCatching {
                        Request.Builder()
                            .url(config.realtimeWebSocketUrl())
                            .build()
                    }.getOrNull() ?: return@launch
                    activeSocket = runCatching {
                        client.newWebSocket(req, object : WebSocketListener() {
                            override fun onOpen(webSocket: WebSocket, response: Response) {
                                backoffMs = 2_000L
                                val joinMsg = JSONObject()
                                    .put("topic", "realtime:public")
                                    .put("event", "phx_join")
                                    .put(
                                        "payload",
                                        JSONObject().put(
                                            "config",
                                            JSONObject().put(
                                                "postgres_changes",
                                                JSONArray().put(
                                                    JSONObject()
                                                        .put("event", "*")
                                                        .put("schema", "public")
                                                )
                                            )
                                        )
                                    )
                                    .put("ref", refCounter.getAndIncrement().toString())
                                runCatching { webSocket.send(joinMsg.toString()) }

                                heartbeatJob?.cancel()
                                heartbeatJob = scope.launch {
                                    while (isActive && !closed.get()) {
                                        delay(25_000L)
                                        val hb = JSONObject()
                                            .put("topic", "phoenix")
                                            .put("event", "heartbeat")
                                            .put("payload", JSONObject())
                                            .put("ref", refCounter.getAndIncrement().toString())
                                        val sent = runCatching { webSocket.send(hb.toString()) }.getOrDefault(false)
                                        if (!sent) break
                                    }
                                }
                            }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            runCatching {
                                val msg = JSONObject(text)
                                when (msg.optString("event")) {
                                    "phx_reply" -> {
                                        val status = msg.optJSONObject("payload")?.optString("status")
                                        if (status == "ok" && msg.optString("topic") == "realtime:public") {
                                            onStateChanged(true)
                                        }
                                    }
                                    "postgres_changes" -> {
                                        val data = msg.optJSONObject("payload")?.optJSONObject("data")
                                        val table = data?.optString("table").orEmpty()
                                        if (table.isNotBlank()) {
                                            onTableChanged(table)
                                        }
                                    }
                                }
                            }
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                            heartbeatJob?.cancel()
                            onStateChanged(false)
                            if (!closed.get()) scheduleConnect()
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            heartbeatJob?.cancel()
                            onStateChanged(false)
                            if (!closed.get()) scheduleConnect()
                        }
                    })
                    }.getOrNull()
                }
            }
        }

        backoffMs = 0L
        scheduleConnect()

        return AutoCloseable {
            closed.set(true)
            reconnectJob?.cancel()
            heartbeatJob?.cancel()
            runCatching { activeSocket?.close(1000, "closed") }
            onStateChanged(false)
        }
    }

    /**
     * PostgREST rejects batch inserts/upserts if objects in the same array have differing keys.
     * Android org.json drops null keys via put(k, null), so we normalize every row in the chunk
     * to have the union of all keys with JSONObject.NULL for missing fields.
     */
    private fun normalizeChunkKeys(source: JSONArray, start: Int, end: Int): JSONArray {
        val allKeys = linkedSetOf<String>()
        for (i in start until end) {
            val obj = source.getJSONObject(i)
            val keys = obj.keys()
            while (keys.hasNext()) {
                allKeys.add(keys.next())
            }
        }
        val out = JSONArray()
        for (i in start until end) {
            val orig = source.getJSONObject(i)
            val norm = JSONObject()
            for (k in allKeys) {
                if (orig.has(k)) {
                    norm.put(k, orig.get(k))
                } else {
                    norm.put(k, JSONObject.NULL)
                }
            }
            out.put(norm)
        }
        return out
    }
}
