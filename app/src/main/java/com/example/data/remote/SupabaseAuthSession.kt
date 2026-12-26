package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SupabaseAuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val email: String,
    val expiresAtEpochSec: Long
)

/**
 * Holds the active Supabase Auth user JWT in memory so HTTP transports attach
 * the authenticated Bearer token instead of only the anonymous key when
 * strict RLS (migration 008) is enabled.
 */
object SupabaseAuthSession {
    @Volatile
    private var current: SupabaseAuthTokens? = null

    fun setSession(tokens: SupabaseAuthTokens?) {
        current = tokens
    }

    fun getSession(): SupabaseAuthTokens? = current

    fun activeAccessTokenOrNull(): String? {
        val session = current ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        return if (session.expiresAtEpochSec <= 0L || session.expiresAtEpochSec > nowSec + 30L) {
            session.accessToken.takeIf { it.isNotBlank() }
        } else {
            null
        }
    }

    fun clear() {
        current = null
    }
}

class SupabaseAuthClient(
    private val config: SupabaseConfig = SupabaseConfig(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun signInWithPassword(email: String, password: String): Result<SupabaseAuthTokens> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) {
                return@withContext Result.failure(IllegalStateException("SUPABASE_ANON_KEY is not configured"))
            }
            val cleanEmail = email.trim()
            if (cleanEmail.isBlank() || password.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Email and password are required"))
            }
            val body = JSONObject()
                .put("email", cleanEmail)
                .put("password", password)
                .toString()
                .toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url("${config.url}/auth/v1/token?grant_type=password")
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body)
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = runCatching { JSONObject(raw).optString("msg") }.getOrNull().orEmpty()
                            .ifBlank { runCatching { JSONObject(raw).optString("error_description") }.getOrNull().orEmpty() }
                            .ifBlank { "HTTP ${resp.code}" }
                        throw IllegalStateException("Supabase sign-in failed: $msg")
                    }
                    val obj = JSONObject(raw)
                    val access = obj.optString("access_token")
                    val refresh = obj.optString("refresh_token")
                    val expiresIn = obj.optLong("expires_in", 3600L)
                    val expiresAt = (System.currentTimeMillis() / 1000L) + expiresIn
                    val userEmail = obj.optJSONObject("user")?.optString("email").orEmpty().ifBlank { cleanEmail }
                    require(access.isNotBlank()) { "Missing access token in Supabase response" }
                    val tokens = SupabaseAuthTokens(access, refresh, userEmail, expiresAt)
                    SupabaseAuthSession.setSession(tokens)
                    tokens
                }
            }
        }

    suspend fun refreshSession(refreshToken: String): Result<SupabaseAuthTokens> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured || refreshToken.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Missing config or refresh token"))
            }
            val body = JSONObject()
                .put("refresh_token", refreshToken)
                .toString()
                .toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url("${config.url}/auth/v1/token?grant_type=refresh_token")
                .header("apikey", config.anonKey)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body)
                .build()
            runCatching {
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException("Session refresh failed (HTTP ${resp.code})")
                    val obj = JSONObject(raw)
                    val access = obj.optString("access_token")
                    val refresh = obj.optString("refresh_token").ifBlank { refreshToken }
                    val expiresIn = obj.optLong("expires_in", 3600L)
                    val expiresAt = (System.currentTimeMillis() / 1000L) + expiresIn
                    val userEmail = obj.optJSONObject("user")?.optString("email").orEmpty()
                    val tokens = SupabaseAuthTokens(access, refresh, userEmail, expiresAt)
                    SupabaseAuthSession.setSession(tokens)
                    tokens
                }
            }
        }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val token = SupabaseAuthSession.activeAccessTokenOrNull()
        SupabaseAuthSession.clear()
        if (!config.isConfigured || token.isNullOrBlank()) return@withContext
        val req = Request.Builder()
            .url("${config.url}/auth/v1/logout")
            .header("apikey", config.anonKey)
            .header("Authorization", "Bearer $token")
            .post("".toRequestBody(jsonMediaType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }
}
