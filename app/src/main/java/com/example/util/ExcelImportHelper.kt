package com.example.util

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.UserEntity
import com.example.domain.BulkProductImportLine
import com.example.domain.BulkProductImportPreview
import com.example.domain.BulkRetailerImportLine
import com.example.domain.BulkRetailerImportPreview
import com.example.domain.ProductStockRow
import com.example.domain.RetailerBalanceRow
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin ECMA-376 (.xlsx) and CSV reader + writer for bulk importing:
 *  1) Products (with IMEIs for smartphones AND non-IMEI stock for button phones)
 *  2) Retailers (with Opening Balance / previous dues & credit terms)
 */
object ExcelImportHelper {

    data class SpreadsheetReadResult(
        val rows: List<List<String>>,
        val errorMessage: String? = null
    )

    fun readSpreadsheetFromUri(context: Context, uri: Uri): SpreadsheetReadResult {
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        } catch (e: Exception) {
            return SpreadsheetReadResult(emptyList(), "Cannot read file: ${e.message ?: "I/O error"}")
        }
        return readSpreadsheetBytes(bytes)
    }

    fun readSpreadsheetBytes(bytes: ByteArray): SpreadsheetReadResult {
        if (bytes.isEmpty()) {
            return SpreadsheetReadResult(emptyList(), "Selected file is empty.")
        }
        // Check legacy binary .xls (OLE2 compound document: D0 CF 11 E0 A1 B1 1A E1)
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
        ) {
            return SpreadsheetReadResult(
                emptyList(),
                "Legacy binary .xls is not supported. Please Save As .xlsx (Excel Workbook) or .csv."
            )
        }
        // Check PKZIP header for .xlsx
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            return parseXlsxBytes(bytes)
        }
        // Fallback: UTF-8 / UTF-16 CSV or TSV text
        val text = decodeTextBytes(bytes)
        val rows = parseDelimitedTable(text)
        return SpreadsheetReadResult(rows)
    }

    private fun decodeTextBytes(bytes: ByteArray): String {
        return when {
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            else -> String(bytes, Charsets.UTF_8)
        }
    }

    internal fun parseXlsxBytes(bytes: ByteArray): SpreadsheetReadResult {
        return try {
            val entries = linkedMapOf<String, ByteArray>()
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val normalized = entry.name.trimStart('/').lowercase()
                        entries[normalized] = zis.readBytes()
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val sharedStrings = entries["xl/sharedstrings.xml"]?.let { parseSharedStringsXml(it) } ?: emptyList()

            val sheetPath = resolveFirstWorksheetPath(entries)
                ?: return SpreadsheetReadResult(emptyList(), "No worksheet found inside .xlsx file.")

            val sheetBytes = entries[sheetPath]
                ?: return SpreadsheetReadResult(emptyList(), "Worksheet '$sheetPath' could not be read.")

            val rows = parseWorksheetXml(sheetBytes, sharedStrings)
            SpreadsheetReadResult(rows)
        } catch (e: Exception) {
            SpreadsheetReadResult(emptyList(), "Invalid .xlsx workbook: ${e.message ?: "parse error"}")
        }
    }

    private fun resolveFirstWorksheetPath(entries: Map<String, ByteArray>): String? {
        val workbookBytes = entries["xl/workbook.xml"]
        val relsBytes = entries["xl/_rels/workbook.xml.rels"]
        if (workbookBytes != null && relsBytes != null) {
            val firstRid = parseFirstSheetRelId(workbookBytes)
            if (firstRid != null) {
                val target = parseRelTarget(relsBytes, firstRid)
                if (target != null) {
                    val clean = target.trimStart('/').lowercase()
                    val full = if (clean.startsWith("xl/")) clean else "xl/$clean"
                    if (entries.containsKey(full)) return full
                }
            }
        }
        return entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedWith(compareBy { path ->
                Regex("sheet(\\d+)\\.xml").find(path)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
            })
            .firstOrNull()
    }

    private fun newPullParser(xmlBytes: ByteArray): XmlPullParser {
        val text = decodeTextBytes(xmlBytes)
        return Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(StringReader(text))
        }
    }

    private fun parseFirstSheetRelId(workbookBytes: ByteArray): String? {
        val parser = newPullParser(workbookBytes)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "sheet") {
                for (i in 0 until parser.attributeCount) {
                    val attrName = parser.getAttributeName(i)
                    if (attrName == "r:id" || attrName == "id") {
                        return parser.getAttributeValue(i)
                    }
                }
            }
            event = parser.next()
        }
        return null
    }

    private fun parseRelTarget(relsBytes: ByteArray, rid: String): String? {
        val parser = newPullParser(relsBytes)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "Relationship") {
                val id = parser.getAttributeValue(null, "Id")
                val target = parser.getAttributeValue(null, "Target")
                if (id == rid && !target.isNullOrBlank()) return target
            }
            event = parser.next()
        }
        return null
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = newPullParser(bytes)
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "si" -> {
                            inSi = true
                            sb.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) sb.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    when (tag) {
                        "t" -> inT = false
                        "si" -> {
                            if (inSi) {
                                list.add(sb.toString())
                                inSi = false
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = newPullParser(bytes)
        var currentRow: MutableList<String>? = null
        var currentColIdx = 0
        var currentCellType = ""
        var inValueTag = false
        var inInlineTag = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "row" -> {
                            currentRow = mutableListOf()
                            currentColIdx = 0
                        }
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIdx = ref?.let { columnLettersToIndex(it) } ?: currentRow?.size ?: 0
                            currentCellType = parser.getAttributeValue(null, "t").orEmpty()
                            valueBuf.clear()
                        }
                        "v" -> if (currentRow != null) {
                            inValueTag = true
                            valueBuf.clear()
                        }
                        "t" -> if (currentRow != null && currentCellType == "inlineStr") {
                            inInlineTag = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValueTag || inInlineTag) {
                        valueBuf.append(parser.text ?: "")
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "v" -> inValueTag = false
                        "t" -> inInlineTag = false
                        "c" -> {
                            val row = currentRow
                            if (row != null) {
                                val raw = valueBuf.toString()
                                val decoded = when (currentCellType) {
                                    "s" -> {
                                        val idx = raw.trim().toIntOrNull()
                                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                    }
                                    "inlineStr", "str" -> raw
                                    "b" -> if (raw.trim() == "1" || raw.equals("true", true)) "TRUE" else "FALSE"
                                    "e" -> ""
                                    else -> normalizeExcelNumericString(raw)
                                }
                                while (row.size <= currentColIdx) row.add("")
                                row[currentColIdx] = decoded.trim()
                            }
                            currentCellType = ""
                            valueBuf.clear()
                        }
                        "row" -> {
                            val row = currentRow
                            if (row != null && row.any { it.isNotBlank() }) {
                                rows.add(row)
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun normalizeExcelNumericString(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        // Convert scientific notation (e.g. 3.56789101234561E14) back to plain integer string when exact
        if ((trimmed.contains('E', ignoreCase = true) || trimmed.endsWith(".0")) && trimmed.toDoubleOrNull() != null) {
            val bd = runCatching { BigDecimal(trimmed) }.getOrNull()
            if (bd != null) {
                val stripped = bd.stripTrailingZeros()
                if (stripped.scale() <= 0) return stripped.toPlainString()
                return stripped.toPlainString()
            }
        }
        return trimmed
    }

    private fun columnLettersToIndex(cellRef: String): Int {
        var idx = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    internal fun parseDelimitedTable(rawText: String): List<List<String>> {
        val text = rawText.trimStart('\uFEFF')
        if (text.isBlank()) return emptyList()

        // Sniff delimiter from first line outside quotes
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val commaCount = firstLine.count { it == ',' }
        val semiCount = firstLine.count { it == ';' }
        val tabCount = firstLine.count { it == '\t' }
        val delimiter = when {
            tabCount > commaCount && tabCount >= semiCount -> '\t'
            semiCount > commaCount -> ';'
            else -> ','
        }

        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString().trim())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
        }
        return rows
    }

    private fun normalizeHeaderKey(raw: String): String =
        raw.trim().trimStart('\uFEFF').lowercase()
            .replace("(", " ")
            .replace(")", " ")
            .replace("/", " ")
            .replace("-", "_")
            .replace(Regex("\\s+"), "_")
            .trim('_')

    private fun parseNumber(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val normalized = normalizeBengaliDigits(raw.trim())
            .replace("৳", "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        return normalized.toDoubleOrNull()
    }

    private fun normalizeBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '০' -> sb.append('0')
                '১' -> sb.append('1')
                '২' -> sb.append('2')
                '৩' -> sb.append('3')
                '৪' -> sb.append('4')
                '৫' -> sb.append('5')
                '৬' -> sb.append('6')
                '৭' -> sb.append('7')
                '৮' -> sb.append('8')
                '৯' -> sb.append('9')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun normalizeIsoDateOrNull(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val clean = normalizeBengaliDigits(raw.trim())
        // Excel serial date (e.g. 46025 -> days since 1899-12-30)
        val serial = clean.toDoubleOrNull()
        if (serial != null && serial in 30000.0..75000.0) {
            return runCatching {
                LocalDate.of(1899, 12, 30).plusDays(serial.toLong()).format(DateTimeFormatter.ISO_LOCAL_DATE)
            }.getOrNull()
        }
        val patterns = listOf(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("d-M-yyyy"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy")
        )
        for (fmt in patterns) {
            val parsed = runCatching { LocalDate.parse(clean, fmt) }.getOrNull()
            if (parsed != null) return parsed.format(DateTimeFormatter.ISO_LOCAL_DATE)
        }
        return null
    }

    // =========================================================================
    // 1. PRODUCT BULK IMPORT PARSER (Catalog + IMEI & Non-IMEI Stock)
    // =========================================================================

    fun parseProductsPreview(
        tableRows: List<List<String>>,
        existingProducts: List<ProductStockRow>,
        existingImeis: List<ImeiUnitEntity>,
        readError: String? = null
    ): BulkProductImportPreview {
        if (readError != null) {
            return BulkProductImportPreview(emptyList(), 0, fatalError = readError)
        }
        if (tableRows.isEmpty()) {
            return BulkProductImportPreview(emptyList(), 0, fatalError = "Spreadsheet has no data rows.")
        }

        val headerRow = tableRows.first()
        val normalizedHeaders = headerRow.map { normalizeHeaderKey(it) }
        val hasHeader = normalizedHeaders.any { h ->
            h.contains("name") || h.contains("product") || h.contains("price") ||
                h.contains("imei") || h.contains("পণ্যের") || h.contains("মডেল") || h.contains("মুল্য") || h.contains("মূল্য")
        }

        fun findCol(vararg aliases: String): Int {
            if (!hasHeader) return -1
            for (a in aliases) {
                val idx = normalizedHeaders.indexOfFirst { it == a || it.startsWith("${a}_") || it.contains(a) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val nameIdx = if (hasHeader) findCol("product_name", "name", "product", "পণ্যের_নাম", "নাম").takeIf { it >= 0 } ?: 0 else 0
        val modelIdx = if (hasHeader) findCol("model", "variant", "color", "মডেল") else 1
        val typeIdx = if (hasHeader) findCol("type", "category", "is_smartphone", "smartphone", "ধরন") else 2
        val sellIdx = if (hasHeader) findCol("selling_price", "sale_price", "mrp", "price", "বিক্রয়_মূল্য", "বিক্রয়_মূল্য", "দাম") else 3
        val costIdx = if (hasHeader) findCol("cost_price", "unit_cost", "purchase_cost", "purchase_price", "buy_price", "cost", "ক্রয়_মূল্য", "ক্রয়_মূল্য") else 4
        val qtyIdx = if (hasHeader) findCol("qty", "quantity", "stock_qty", "stock", "opening_stock", "পরিমাণ", "স্টক") else 5
        val imeiIdx = if (hasHeader) findCol("imeis", "imei_list", "imei1", "imei", "serial", "আইএমইআই") else 6
        val supplierIdx = if (hasHeader) findCol("supplier", "vendor", "company", "সাপ্লায়ার", "সাপ্লায়ার") else 7
        val refIdx = if (hasHeader) findCol("purchase_ref", "invoice_no", "invoice", "challan", "ref", "চালান") else 8
        val dateIdx = if (hasHeader) findCol("received_on", "date", "purchase_date", "তারিখ") else 9
        val threshIdx = if (hasHeader) findCol("low_stock_threshold", "low_stock", "min_stock", "threshold", "alert_qty", "সতর্কতা") else 10

        val dataRows = if (hasHeader) tableRows.drop(1) else tableRows
        if (dataRows.isEmpty()) {
            return BulkProductImportPreview(emptyList(), 0, fatalError = "No product rows found under header.")
        }

        val existingProdMap = existingProducts.associateBy {
            "${it.name.trim().lowercase()}|${it.model?.trim()?.lowercase().orEmpty()}"
        }
        val existingImeiSet = existingImeis.map { it.imei.trim() }.toHashSet()
        val seenFileImeis = mutableSetOf<String>()
        val warnings = mutableListOf<String>()

        data class Accumulator(
            val rowNumbers: MutableList<Int> = mutableListOf(),
            var name: String = "",
            var model: String? = null,
            var isSmartphone: Boolean = true,
            var sellingPrice: Double = 0.0,
            var unitCost: Double? = null,
            var explicitQtySum: Int = 0,
            val validImeis: LinkedHashSet<String> = linkedSetOf(),
            val errors: MutableList<String> = mutableListOf(),
            var supplier: String? = null,
            var purchaseRef: String? = null,
            var receivedOn: String? = null,
            var threshold: Int = 0,
            var existingProductId: String? = null
        )

        val groups = linkedMapOf<String, Accumulator>()

        dataRows.forEachIndexed { idx, cols ->
            val excelRowNum = idx + (if (hasHeader) 2 else 1)
            val name = cols.getOrNull(nameIdx)?.trim().orEmpty()
            if (name.isEmpty()) return@forEachIndexed

            val model = cols.getOrNull(modelIdx)?.trim()?.ifBlank { null }
            val key = "${name.lowercase()}|${model?.lowercase().orEmpty()}"
            val existing = existingProdMap[key]

            val acc = groups.getOrPut(key) {
                Accumulator(
                    name = existing?.name ?: name,
                    model = existing?.model ?: model,
                    isSmartphone = existing?.isSmartphone ?: true,
                    sellingPrice = existing?.sellingPrice ?: 0.0,
                    existingProductId = existing?.id
                )
            }
            acc.rowNumbers += excelRowNum

            val typeRaw = cols.getOrNull(typeIdx)?.trim()?.lowercase().orEmpty()
            val imeiCell = cols.getOrNull(imeiIdx)?.trim().orEmpty()
            val parsedImeisRaw = if (imeiCell.isNotBlank()) extractImeiTokens(imeiCell) else emptyList()

            if (existing == null) {
                val explicitType = when {
                    typeRaw.contains("button") || typeRaw.contains("feature") || typeRaw.contains("বাটন") ||
                        typeRaw == "false" || typeRaw == "0" || typeRaw == "no" -> false
                    typeRaw.contains("smart") || typeRaw.contains("স্মার্ট") ||
                        typeRaw == "true" || typeRaw == "1" || typeRaw == "yes" -> true
                    parsedImeisRaw.isNotEmpty() -> true
                    else -> null
                }
                if (explicitType != null) acc.isSmartphone = explicitType
            }

            val sellVal = parseNumber(cols.getOrNull(sellIdx))
            if (sellVal != null && sellVal >= 0.0) {
                acc.sellingPrice = sellVal
            } else if (existing == null && acc.sellingPrice <= 0.0 && cols.getOrNull(sellIdx)?.isNotBlank() == true) {
                acc.errors += "Row $excelRowNum: invalid selling price"
            }

            val costVal = parseNumber(cols.getOrNull(costIdx))
            if (costVal != null && costVal >= 0.0) {
                acc.unitCost = costVal
            }

            val qtyVal = parseNumber(cols.getOrNull(qtyIdx))?.toInt()?.coerceAtLeast(0) ?: 0
            acc.explicitQtySum += qtyVal

            for (token in parsedImeisRaw) {
                if (!Formatters.isValidImeiFormat(token)) {
                    acc.errors += "Row $excelRowNum: invalid IMEI '$token'"
                } else if (token in existingImeiSet) {
                    acc.errors += "Row $excelRowNum: IMEI already in inventory ($token)"
                } else if (!seenFileImeis.add(token)) {
                    acc.errors += "Row $excelRowNum: duplicate IMEI in Excel ($token)"
                } else {
                    acc.validImeis += token
                }
            }

            cols.getOrNull(supplierIdx)?.trim()?.takeIf { it.isNotBlank() }?.let { acc.supplier = it }
            cols.getOrNull(refIdx)?.trim()?.takeIf { it.isNotBlank() }?.let { acc.purchaseRef = it }
            normalizeIsoDateOrNull(cols.getOrNull(dateIdx))?.let { acc.receivedOn = it }
            parseNumber(cols.getOrNull(threshIdx))?.toInt()?.coerceAtLeast(0)?.let {
                if (it > acc.threshold) acc.threshold = it
            }
        }

        val lines = groups.values.map { acc ->
            val effectiveQty = if (acc.isSmartphone) {
                acc.validImeis.size
            } else {
                acc.explicitQtySum
            }
            if (acc.isSmartphone && acc.explicitQtySum > 0 && acc.validImeis.isEmpty()) {
                acc.errors += "Smartphone row(s) ${acc.rowNumbers.joinToString()} specify qty=${acc.explicitQtySum} without IMEIs. Add 15-digit IMEIs or set type to Button Phone."
            }
            if (acc.isSmartphone && acc.explicitQtySum > 0 && acc.validImeis.isNotEmpty() && acc.explicitQtySum != acc.validImeis.size) {
                warnings += "${acc.name}: adjusted qty ${acc.explicitQtySum} → ${acc.validImeis.size} to match valid IMEIs"
            }
            if (!acc.isSmartphone && acc.validImeis.isNotEmpty()) {
                acc.errors += "Button Phone '${acc.name}' cannot have IMEIs."
            }
            if (acc.sellingPrice < 0.0) {
                acc.errors += "Negative selling price not allowed."
            }

            BulkProductImportLine(
                rowNumbers = acc.rowNumbers,
                name = acc.name,
                model = acc.model,
                isSmartphone = acc.isSmartphone,
                sellingPrice = acc.sellingPrice,
                unitCost = acc.unitCost,
                qty = effectiveQty,
                imeis = acc.validImeis.toList(),
                supplier = acc.supplier,
                purchaseReference = acc.purchaseRef,
                receivedOn = acc.receivedOn,
                lowStockThreshold = acc.threshold,
                existingProductId = acc.existingProductId,
                error = acc.errors.firstOrNull()
            )
        }

        return BulkProductImportPreview(
            lines = lines,
            totalRowsRead = dataRows.size,
            warningMessages = warnings
        )
    }

    private fun extractImeiTokens(cell: String): List<String> {
        val norm = normalizeBengaliDigits(cell)
        val rawTokens = norm.split(Regex("[\\r\\n,;\\t ]+"))
            .map { it.trim().trim('"') }
            .filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        for (tok in rawTokens) {
            if (tok.none { it.isDigit() }) continue
            val extracted = Formatters.extractAllValidImeis(tok)
            if (extracted.isNotEmpty()) {
                result.addAll(extracted)
            } else {
                result.add(tok.replace(Regex("\\D"), "").ifBlank { tok })
            }
        }
        return result
    }

    // =========================================================================
    // 2. RETAILER BULK IMPORT PARSER (with Opening Balance & Credit Terms)
    // =========================================================================

    fun parseRetailersPreview(
        tableRows: List<List<String>>,
        existingRetailers: List<RetailerBalanceRow>,
        users: List<UserEntity>,
        defaultSalesmanId: String,
        readError: String? = null
    ): BulkRetailerImportPreview {
        if (readError != null) {
            return BulkRetailerImportPreview(emptyList(), 0, fatalError = readError)
        }
        if (tableRows.isEmpty()) {
            return BulkRetailerImportPreview(emptyList(), 0, fatalError = "Spreadsheet has no data rows.")
        }

        val headerRow = tableRows.first()
        val normalizedHeaders = headerRow.map { normalizeHeaderKey(it) }
        val hasHeader = normalizedHeaders.any { h ->
            h.contains("name") || h.contains("retailer") || h.contains("shop") ||
                h.contains("balance") || h.contains("due") || h.contains("দোকান") || h.contains("বাকি") || h.contains("নাম")
        }

        fun findCol(vararg aliases: String): Int {
            if (!hasHeader) return -1
            for (a in aliases) {
                val idx = normalizedHeaders.indexOfFirst { it == a || it.startsWith("${a}_") || it.contains(a) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val nameIdx = if (hasHeader) findCol("retailer_name", "shop_name", "name", "retailer", "shop", "দোকানের_নাম", "রিটেইলার", "নাম").takeIf { it >= 0 } ?: 0 else 0
        val phoneIdx = if (hasHeader) findCol("phone", "mobile", "contact", "মোবাইল", "ফোন") else 1
        val addrIdx = if (hasHeader) findCol("address", "area", "location", "ঠিকানা", "এলাকা") else 2
        val srIdx = if (hasHeader) findCol("salesman", "sr_name", "sr_email", "assigned_sr", "sr", "সেলসম্যান", "এসআর") else 3
        val openBalIdx = if (hasHeader) findCol("opening_balance", "opening_due", "previous_due", "prev_due", "opening", "due", "balance", "ওপেনিং_ব্যালান্স", "পূর্বের_বাকি", "বাকি") else 4
        val openPaidIdx = if (hasHeader) findCol("opening_paid", "paid", "previous_paid", "advance", "পরিশোধ", "জমা") else 5
        val openDateIdx = if (hasHeader) findCol("opening_date", "due_date", "date", "তারিখ") else 6
        val refIdx = if (hasHeader) findCol("opening_reference", "reference", "invoice", "ref", "রেফারেন্স") else 7
        val notesIdx = if (hasHeader) findCol("opening_notes", "notes", "remark", "note", "নোট", "মন্তব্য") else 8
        val limitIdx = if (hasHeader) findCol("credit_limit", "limit", "বাকির_সীমা", "লিমিট") else 9
        val discIdx = if (hasHeader) findCol("discount_percent", "discount", "ডিসকাউন্ট") else 10
        val dueDaysIdx = if (hasHeader) findCol("payment_due_days", "due_days", "days", "মেয়াদ", "মেয়াদ") else 11

        val dataRows = if (hasHeader) tableRows.drop(1) else tableRows
        if (dataRows.isEmpty()) {
            return BulkRetailerImportPreview(emptyList(), 0, fatalError = "No retailer rows found under header.")
        }

        val activeSalesmen = users.filter { it.role == "salesman" && it.active }
        val fallbackSr = activeSalesmen.find { it.id == defaultSalesmanId }
            ?: users.find { it.id == defaultSalesmanId }
            ?: activeSalesmen.firstOrNull()
            ?: users.firstOrNull()

        val existingKeys = existingRetailers.map { r ->
            retailerKey(r.name, r.phone)
        }.toSet()
        val seenKeys = mutableSetOf<String>()
        val warnings = mutableListOf<String>()

        val lines = mutableListOf<BulkRetailerImportLine>()
        dataRows.forEachIndexed { idx, cols ->
            val excelRowNum = idx + (if (hasHeader) 2 else 1)
            val name = cols.getOrNull(nameIdx)?.trim().orEmpty()
            if (name.isEmpty()) return@forEachIndexed

            val phone = cols.getOrNull(phoneIdx)?.trim()?.let { normalizeBengaliDigits(it) }?.ifBlank { null }
            val address = cols.getOrNull(addrIdx)?.trim()?.ifBlank { null }
            val srHint = cols.getOrNull(srIdx)?.trim().orEmpty()
            val matchedSr = matchSalesman(srHint, activeSalesmen) ?: fallbackSr
            if (srHint.isNotBlank() && matchSalesman(srHint, activeSalesmen) == null && fallbackSr != null) {
                warnings += "Row $excelRowNum ($name): SR '$srHint' not found, using ${fallbackSr.fullName}"
            }

            val rawOpening = cols.getOrNull(openBalIdx)?.trim().orEmpty()
            val openingParsed = parseNumber(rawOpening)
            val openingBalance = openingParsed ?: 0.0

            val rawPaid = cols.getOrNull(openPaidIdx)?.trim().orEmpty()
            val openingPaid = (parseNumber(rawPaid) ?: 0.0).coerceAtLeast(0.0)

            val openingDate = normalizeIsoDateOrNull(cols.getOrNull(openDateIdx))
            val openingRef = cols.getOrNull(refIdx)?.trim()?.ifBlank { null }
            val openingNotes = cols.getOrNull(notesIdx)?.trim()?.ifBlank { null }

            val creditLimit = (parseNumber(cols.getOrNull(limitIdx)) ?: 0.0).coerceAtLeast(0.0)
            val discountPct = (parseNumber(cols.getOrNull(discIdx)) ?: 0.0).coerceIn(0.0, 100.0)
            val dueDays = (parseNumber(cols.getOrNull(dueDaysIdx))?.toInt() ?: 30).let { if (it <= 0) 30 else it.coerceIn(1, 365) }

            val key = retailerKey(name, phone)
            val dupDb = key in existingKeys
            val dupFile = !seenKeys.add(key)

            var error: String? = null
            if (rawOpening.isNotBlank() && openingParsed == null) {
                error = "Row $excelRowNum: invalid opening balance '$rawOpening'"
            } else if (openingBalance < 0.0) {
                error = "Row $excelRowNum: opening balance cannot be negative"
            } else if (matchedSr == null) {
                error = "Row $excelRowNum: no active Salesman available to assign"
            }

            lines += BulkRetailerImportLine(
                rowNumber = excelRowNum,
                name = name,
                phone = phone,
                address = address,
                salesmanId = matchedSr?.id ?: defaultSalesmanId,
                salesmanName = matchedSr?.fullName ?: "SR",
                openingBalance = openingBalance.coerceAtLeast(0.0),
                openingPaid = openingPaid,
                openingDate = openingDate,
                openingReference = openingRef,
                openingNotes = openingNotes,
                creditLimit = creditLimit,
                discountPercent = discountPct,
                paymentDueDays = dueDays,
                isDuplicate = dupDb || dupFile,
                error = error
            )
        }

        return BulkRetailerImportPreview(
            lines = lines,
            totalRowsRead = dataRows.size,
            warningMessages = warnings
        )
    }

    private fun retailerKey(name: String, phone: String?): String {
        val cleanName = name.trim().lowercase().replace(Regex("\\s+"), " ")
        val cleanPhone = phone?.filter { it.isDigit() }?.takeLast(10).orEmpty()
        return "$cleanName|$cleanPhone"
    }

    private fun matchSalesman(hint: String, activeSalesmen: List<UserEntity>): UserEntity? {
        if (hint.isBlank()) return null
        val q = hint.trim().lowercase()
        return activeSalesmen.firstOrNull { it.email.lowercase() == q }
            ?: activeSalesmen.firstOrNull { it.fullName.trim().lowercase() == q }
            ?: activeSalesmen.firstOrNull { !it.phone.isNullOrBlank() && it.phone.filter(Char::isDigit) == q.filter(Char::isDigit) && q.any(Char::isDigit) }
            ?: activeSalesmen.firstOrNull { it.fullName.lowercase().contains(q) }
    }

    // =========================================================================
    // 3. SAMPLE .XLSX GENERATOR (for App Downloads & Tests)
    // =========================================================================

    fun buildSampleProductsXlsxBytes(): ByteArray {
        val headers = listOf(
            "product_name",
            "model",
            "type",
            "selling_price",
            "cost_price",
            "qty",
            "imeis",
            "supplier",
            "purchase_ref",
            "received_on",
            "low_stock_threshold"
        )
        val rows = listOf(
            // Smartphone with comma-separated IMEIs in a single cell
            listOf(
                "Tecno Spark 30C",
                "KL5n 6/128GB Black",
                "Smartphone",
                "13999",
                "12600",
                "2",
                "356789101234563, 356789101234571",
                "Transsion BD",
                "PUR-2026-101",
                "2026-12-01",
                "5"
            ),
            // Smartphone with 1 IMEI per row (same product automatically grouped!)
            listOf(
                "Infinix Hot 50i",
                "X6531 4/128GB",
                "Smartphone",
                "12499",
                "11200",
                "1",
                "359012345678900",
                "Infinix Official",
                "PUR-2026-102",
                "2026-12-01",
                "4"
            ),
            listOf(
                "Infinix Hot 50i",
                "X6531 4/128GB",
                "Smartphone",
                "12499",
                "11200",
                "1",
                "359012345678918",
                "Infinix Official",
                "PUR-2026-102",
                "2026-12-01",
                "4"
            ),
            // Button Phone (non-IMEI) with initial quantity
            listOf(
                "Nokia 105 Classic",
                "TA-1575 Charcoal",
                "Button Phone",
                "1950",
                "1620",
                "25",
                "",
                "Nokia Distributor",
                "PUR-2026-103",
                "2026-12-01",
                "10"
            ),
            listOf(
                "Itel it2163S",
                "1.8-inch Black",
                "Button Phone",
                "1290",
                "1050",
                "40",
                "",
                "Transsion BD",
                "PUR-2026-104",
                "2026-12-01",
                "15"
            )
        )
        return buildXlsxBytes(sheetName = "Products_Bulk_Import", headers = headers, rows = rows, numericColIndices = setOf(3, 4, 5, 10))
    }

    fun buildSampleRetailersXlsxBytes(defaultSalesmanName: String = ""): ByteArray {
        val sr = defaultSalesmanName.ifBlank { "Rahim Salesman" }
        val headers = listOf(
            "retailer_name",
            "phone",
            "address",
            "salesman",
            "opening_balance",
            "opening_paid",
            "opening_date",
            "opening_reference",
            "opening_notes",
            "credit_limit",
            "discount_percent",
            "payment_due_days"
        )
        val rows = listOf(
            listOf(
                "Bismillah Telecom",
                "01711223344",
                "Konabari Bazar, Gazipur",
                sr,
                "45000",
                "5000",
                "2026-11-15",
                "INV-01",
                "Previous due opening statement",
                "150000",
                "2.5",
                "30"
            ),
            listOf(
                "Maa Electronics",
                "01819556677",
                "Chawrasta, Gazipur",
                sr,
                "18500",
                "0",
                "2026-11-25",
                "INV-02",
                "Opening due",
                "100000",
                "1.5",
                "21"
            ),
            listOf(
                "Madina Mobile Corner",
                "01912334455",
                "Board Bazar, Gazipur",
                sr,
                "0",
                "0",
                "",
                "",
                "No opening due",
                "80000",
                "0",
                "30"
            ),
            listOf(
                "Bhai Bhai Mobile Point",
                "01611998877",
                "Joydebpur Road, Gazipur",
                sr,
                "72300",
                "12300",
                "2026-11-01",
                "INV-04",
                "Previous balance with part payment",
                "200000",
                "3",
                "45"
            )
        )
        return buildXlsxBytes(sheetName = "Retailers_Opening_Due", headers = headers, rows = rows, numericColIndices = setOf(4, 5, 9, 10, 11))
    }

    fun buildXlsxBytes(
        sheetName: String,
        headers: List<String>,
        rows: List<List<String>>,
        numericColIndices: Set<Int> = emptySet()
    ): ByteArray {
        val safeSheetName = sheetName.replace(Regex("[\\\\/*?:\\[\\]]"), "_").take(31).ifBlank { "Sheet1" }
        val allRows = listOf(headers) + rows

        val contentTypes = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
              <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
              <Default Extension="xml" ContentType="application/xml"/>
              <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
              <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
              <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
            </Types>
        """.trimIndent()

        val rootRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
            </Relationships>
        """.trimIndent()

        val workbook = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <sheets>
                <sheet name="${escXml(safeSheetName)}" sheetId="1" r:id="rId1"/>
              </sheets>
            </workbook>
        """.trimIndent()

        val workbookRels = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
              <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
            </Relationships>
        """.trimIndent()

        // Style 0 = General, Style 1 = Text (@), Style 2 = Bold Header with fill
        val styles = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <fonts count="2">
                <font><sz val="11"/><name val="Calibri"/></font>
                <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
              </fonts>
              <fills count="3">
                <fill><patternFill patternType="none"/></fill>
                <fill><patternFill patternType="gray125"/></fill>
                <fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/></patternFill></fill>
              </fills>
              <borders count="1">
                <border><left/><right/><top/><bottom/><diagonal/></border>
              </borders>
              <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
              <cellXfs count="3">
                <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                <xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                <xf numFmtId="49" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyNumberFormat="1"/>
              </cellXfs>
            </styleSheet>
        """.trimIndent()

        val colWidthsXml = buildString {
            append("<cols>")
            headers.indices.forEach { colIdx ->
                val w = maxOf(14, (headers[colIdx].length + 4), rows.maxOfOrNull { (it.getOrNull(colIdx)?.length ?: 0) + 2 } ?: 14)
                    .coerceAtMost(38)
                append("""<col min="${colIdx + 1}" max="${colIdx + 1}" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
        }

        val sheetRowsXml = buildString {
            allRows.forEachIndexed { rIdx, row ->
                val rNum = rIdx + 1
                append("""<row r="$rNum">""")
                row.forEachIndexed { cIdx, value ->
                    val cellRef = "${colIndexToLetters(cIdx)}$rNum"
                    val isHeader = rIdx == 0
                    val numVal = if (!isHeader && cIdx in numericColIndices) value.toDoubleOrNull() else null
                    if (numVal != null) {
                        append("""<c r="$cellRef" s="0" t="n"><v>${escXml(value)}</v></c>""")
                    } else {
                        val style = if (isHeader) "2" else "1"
                        append("""<c r="$cellRef" s="$style" t="inlineStr"><is><t>${escXml(value)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
        }

        val worksheet = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              $colWidthsXml
              <sheetData>
                $sheetRowsXml
              </sheetData>
            </worksheet>
        """.trimIndent()

        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            fun put(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rootRels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", workbookRels)
            put("xl/styles.xml", styles)
            put("xl/worksheets/sheet1.xml", worksheet)
        }
        return bos.toByteArray()
    }

    private fun colIndexToLetters(index: Int): String {
        val sb = StringBuilder()
        var n = index + 1
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    // =========================================================================
    // 4. VOUCHER & PAST INVOICE BULK IMPORT PARSER
    // =========================================================================

    fun parseVouchersPreview(
        tableRows: List<List<String>>,
        readError: String? = null
    ): com.example.domain.BulkVoucherImportPreview {
        if (readError != null) {
            return com.example.domain.BulkVoucherImportPreview(emptyList(), 0, fatalError = readError)
        }
        if (tableRows.isEmpty()) {
            return com.example.domain.BulkVoucherImportPreview(emptyList(), 0, fatalError = "Spreadsheet has no data rows.")
        }

        val headerRow = tableRows.first()
        val normalizedHeaders = headerRow.map { normalizeHeaderKey(it) }
        val hasHeader = normalizedHeaders.any { h ->
            h.contains("voucher") || h.contains("type") || h.contains("amount") || h.contains("party") || h.contains("vouchertype") || h.contains("পরিমাণ") || h.contains("ধরন")
        }

        fun findCol(vararg aliases: String): Int {
            if (!hasHeader) return -1
            for (a in aliases) {
                val idx = normalizedHeaders.indexOfFirst { it == a || it.startsWith("${a}_") || it.contains(a) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val typeIdx = if (hasHeader) findCol("voucher_type", "type", "category", "v_type", "ভাউচার_টাইপ", "ধরন").takeIf { it >= 0 } ?: 0 else 0
        val dateIdx = if (hasHeader) findCol("voucher_date", "date", "transaction_date", "তারিখ") else 1
        val partyIdx = if (hasHeader) findCol("party_name", "party", "customer", "retailer", "supplier", "name", "পার্টি", "নাম") else 2
        val refIdx = if (hasHeader) findCol("reference_no", "invoice_no", "ref", "challan", "রেফারেন্স", "চালান") else 3
        val amtIdx = if (hasHeader) findCol("amount", "total", "total_amount", "মূল্য", "টাকা", "পরিমাণ") else 4
        val paidIdx = if (hasHeader) findCol("paid_amount", "paid", "collection", "পরিশোধ", "জমা") else 5
        val notesIdx = if (hasHeader) findCol("notes", "remark", "description", "নোট", "মন্তব্য") else 6

        val dataRows = if (hasHeader) tableRows.drop(1) else tableRows
        if (dataRows.isEmpty()) {
            return com.example.domain.BulkVoucherImportPreview(emptyList(), 0, fatalError = "No voucher rows found under header.")
        }

        val lines = mutableListOf<com.example.domain.BulkVoucherImportLine>()
        dataRows.forEachIndexed { idx, cols ->
            val excelRowNum = idx + (if (hasHeader) 2 else 1)
            val typeRaw = cols.getOrNull(typeIdx)?.trim().orEmpty()
            if (typeRaw.isEmpty()) return@forEachIndexed

            val dateStr = normalizeIsoDateOrNull(cols.getOrNull(dateIdx))
            val partyName = cols.getOrNull(partyIdx)?.trim().orEmpty()
            val refNo = cols.getOrNull(refIdx)?.trim()?.ifBlank { null }
            val amtVal = parseNumber(cols.getOrNull(amtIdx)) ?: 0.0
            val paidVal = parseNumber(cols.getOrNull(paidIdx)) ?: 0.0
            val notes = cols.getOrNull(notesIdx)?.trim()?.ifBlank { null }

            var error: String? = null
            val vType = when {
                typeRaw.contains("sale", true) || typeRaw.contains("invoice", true) || typeRaw.contains("বিক্রয়", true) -> "Sale"
                typeRaw.contains("receipt", true) || typeRaw.contains("collection", true) || typeRaw.contains("জমা", true) || typeRaw.contains("রিসিট", true) -> "Receipt"
                typeRaw.contains("payment", true) || typeRaw.contains("pay", true) || typeRaw.contains("পরিশোধ", true) -> "Payment"
                typeRaw.contains("expense", true) || typeRaw.contains("cost", true) || typeRaw.contains("খরচ", true) -> "Expense"
                else -> typeRaw
            }

            if (partyName.isBlank()) {
                error = "Row $excelRowNum: party name is required"
            } else if (amtVal <= 0.0) {
                error = "Row $excelRowNum: amount must be greater than zero"
            }

            lines += com.example.domain.BulkVoucherImportLine(
                rowNumber = excelRowNum,
                voucherType = vType,
                date = dateStr,
                partyName = partyName,
                referenceNo = refNo,
                amount = amtVal,
                paidAmount = paidVal.coerceAtLeast(0.0),
                notes = notes,
                error = error
            )
        }

        return com.example.domain.BulkVoucherImportPreview(
            lines = lines,
            totalRowsRead = dataRows.size
        )
    }

    fun buildSampleVouchersXlsxBytes(): ByteArray {
        val headers = listOf(
            "voucher_type",
            "voucher_date",
            "party_name",
            "reference_no",
            "amount",
            "paid_amount",
            "notes"
        )
        val rows = listOf(
            listOf(
                "Sale",
                "2026-12-01",
                "Bismillah Telecom",
                "INV-1001",
                "25000",
                "10000",
                "Previous Sale Invoice"
            ),
            listOf(
                "Receipt",
                "2026-12-02",
                "Bismillah Telecom",
                "MON-001",
                "15000",
                "15000",
                "Cash collection against due"
            ),
            listOf(
                "Expense",
                "2026-12-03",
                "Shop Rent",
                "EXP-01",
                "8000",
                "8000",
                "Monthly shop rent"
            ),
            listOf(
                "Payment",
                "2026-12-04",
                "Transsion BD",
                "PAY-01",
                "50000",
                "50000",
                "Supplier due payment"
            )
        )
        return buildXlsxBytes(sheetName = "Vouchers_Past_Invoices", headers = headers, rows = rows, numericColIndices = setOf(4, 5))
    }
}
