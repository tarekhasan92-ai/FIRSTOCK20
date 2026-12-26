package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.ui.theme.LocalSemanticColors
import com.example.util.CsvImportHelper
import com.example.util.ExcelImportHelper
import com.example.util.Formatters
import com.example.util.PrintAndExport

/**
 * Two-step wizard to convert a closing-stock non-IMEI product into an IMEI-tracked
 * smartphone product while preserving exact stockQty and inventory value.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImeiConversionWizardDialog(
    product: ProductStockRow,
    existingImeis: Set<String>,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult,
    onDismiss: () -> Unit,
    onConfirmConvert: (imeis: List<String>, warrantyMonths: Int, note: String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val bn = LocalAppLang.current == AppLang.BN
    val semantic = LocalSemanticColors.current

    var step by remember { mutableIntStateOf(1) }
    var warrantyMonths by remember { mutableIntStateOf(12) }
    var note by remember { mutableStateOf("") }
    var imeiLinesText by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    val requiredCount = product.stockQty.coerceAtLeast(0)
    val totalValue = requiredCount * (product.costPrice ?: 0.0)

    val parsedRaw = remember(imeiLinesText) {
        imeiLinesText.lines().map { Formatters.extractImei(it) }.filter { it.isNotEmpty() }
    }
    val validUniqueImeis = remember(parsedRaw, existingImeis) {
        val seen = linkedSetOf<String>()
        parsedRaw.forEach { im ->
            if (Formatters.isValidImeiFormat(im) && im !in existingImeis) {
                seen.add(im)
            }
        }
        seen.toList()
    }
    val invalidCount = remember(parsedRaw) { parsedRaw.count { !Formatters.isValidImeiFormat(it) } }
    val dupInDbCount = remember(parsedRaw, existingImeis) { parsedRaw.count { it in existingImeis } }
    val dupInListCount = remember(parsedRaw) { parsedRaw.size - parsedRaw.toSet().size }

    val remainingNonImei = (requiredCount - validUniqueImeis.size).coerceAtLeast(0)
    val readyToConvert = requiredCount > 0 &&
        validUniqueImeis.size in 1..requiredCount &&
        invalidCount == 0 &&
        dupInDbCount == 0 &&
        dupInListCount == 0

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val read = ExcelImportHelper.readSpreadsheetFromUri(context, uri)
            val text = if (read.rows.isNotEmpty()) {
                read.rows.flatten().joinToString("\n")
            } else {
                PrintAndExport.readTextFromUri(context, uri)
            }
            val parsed = CsvImportHelper.parseImeiList(text)
            if (parsed.validImeis.isEmpty()) {
                onShowToast(if (bn) "ফাইলে কোনো বৈধ ১৫-ডিজিট IMEI পাওয়া যায়নি" else "No valid 15-digit IMEIs found")
            } else {
                val merged = (parsedRaw + parsed.validImeis).distinct()
                imeiLinesText = merged.joinToString("\n")
                onShowToast(if (bn) "${parsed.validImeis.size}টি IMEI যুক্ত হয়েছে" else "Added ${parsed.validImeis.size} IMEIs")
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (bn) "IMEI কনভার্শন উইজার্ড (ধাপ $step/২)" else "IMEI Conversion Wizard (Step $step/2)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = FirozaCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (bn) {
                                "বর্তমান স্টক: $requiredCount পিস • ইউনিট কস্ট: ${Formatters.money(product.costPrice ?: 0.0)} • মোট মূল্য: ${Formatters.money(totalValue)}"
                            } else {
                                "Current stock: $requiredCount pcs • Cost: ${Formatters.money(product.costPrice ?: 0.0)} • Value: ${Formatters.money(totalValue)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (step == 1) {
                    Text(
                        text = if (bn) {
                            "এই উইজার্ডটি আপনার বর্তমান ক্লোজিং স্টক পরিমাণ ($requiredCount পিস) ও মোট স্টক মূল্য অক্ষুণ্ণ রেখে পণ্যটিকে IMEI-ট্র্যাকড স্মার্টফোন মোডে রূপান্তর করবে। কোনো কাল্পনিক IMEI যুক্ত করা হবে না—সঠিক $requiredCount টি ১৫-ডিজিট IMEI স্ক্যান বা ইমপোর্ট করতে হবে।"
                        } else {
                            "Converts this product to IMEI-tracked mode while preserving exact stock quantity ($requiredCount pcs) and value. No dummy IMEIs are generated—provide exactly $requiredCount real 15-digit IMEIs."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )

                    Text(
                        text = if (bn) "ওয়ারেন্টি মেয়াদ (মাস)" else "Default Warranty (months)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(6, 12, 18, 24).forEach { m ->
                            FilterChip(
                                selected = warrantyMonths == m,
                                onClick = { warrantyMonths = m },
                                label = { Text(if (bn) "$m মাস" else "$m mo") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (bn) "নোট (ঐচ্ছিক)" else "Conversion Note (Optional)") },
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val progress = if (requiredCount == 0) 0f else (validUniqueImeis.size.toFloat() / requiredCount).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (bn) "বৈধ IMEI: ${validUniqueImeis.size} / $requiredCount" else "Valid IMEIs: ${validUniqueImeis.size} / $requiredCount",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (readyToConvert) semantic.success else MaterialTheme.colorScheme.primary
                            )
                            if (readyToConvert) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = semantic.success, modifier = Modifier.size(18.dp))
                            }
                        }
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        if (validUniqueImeis.isNotEmpty() && remainingNonImei > 0) {
                            Text(
                                text = if (bn) "আংশিক রূপান্তর: বাকি $remainingNonImei পিস আলাদা নন-IMEI পণ্য হিসেবে সংরক্ষিত থাকবে।"
                                else "Partial conversion: remaining $remainingNonImei pcs stay as a separate non-IMEI product.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.warning
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showScanner = !showScanner },
                            shape = FirozaButtonShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showScanner) (if (bn) "স্ক্যানার বন্ধ" else "Hide Scanner") else (if (bn) "ক্যামেরা স্ক্যান" else "Scan IMEI"))
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            shape = FirozaButtonShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (bn) "CSV / Excel" else "CSV / Excel")
                        }
                    }

                    if (showScanner) {
                        ImeiScannerPanel(
                            mode = "receive",
                            salesmanId = "",
                            alreadyInCart = parsedRaw.toSet(),
                            onValidateImei = onValidateImei,
                            onAccepted = { imei, _, _, _ ->
                                val clean = Formatters.extractImei(imei)
                                if (clean.isNotEmpty() && clean !in parsedRaw) {
                                    imeiLinesText = if (imeiLinesText.isBlank()) clean else "$imeiLinesText\n$clean"
                                }
                            }
                        )
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = imeiLinesText,
                        onValueChange = { imeiLinesText = it },
                        label = { Text(if (bn) "প্রতি লাইনে একটি ১৫-ডিজিট IMEI লিখুন" else "One 15-digit IMEI per line") },
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("imei_conversion_textarea")
                    )

                    if (invalidCount > 0 || dupInDbCount > 0 || dupInListCount > 0) {
                        Surface(
                            shape = FirozaCardShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = buildList {
                                        if (invalidCount > 0) add(if (bn) "ভুল চেকসাম: $invalidCount" else "Invalid checksum: $invalidCount")
                                        if (dupInDbCount > 0) add(if (bn) "ইতিমধ্যে নিবন্ধিত: $dupInDbCount" else "Already in DB: $dupInDbCount")
                                        if (dupInListCount > 0) add(if (bn) "তালিকায় ডুপ্লিকেট: $dupInListCount" else "Duplicate in list: $dupInListCount")
                                    }.joinToString(" · "),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    enabled = requiredCount > 0,
                    shape = FirozaButtonShape,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("imei_conversion_next_btn")
                ) {
                    Text(if (bn) "পরবর্তী: IMEI যোগ করুন" else "Next: Add IMEIs")
                }
            } else {
                Button(
                    onClick = {
                        onConfirmConvert(validUniqueImeis, warrantyMonths, note.trim())
                    },
                    enabled = readyToConvert,
                    shape = FirozaButtonShape,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("imei_conversion_confirm_btn")
                ) {
                    Text(if (bn) "রূপান্তর সম্পন্ন করুন" else "Convert to IMEI")
                }
            }
        },
        dismissButton = {
            if (step == 2) {
                TextButton(onClick = { step = 1 }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (bn) "পিছনে" else "Back")
                }
            } else {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (bn) "বাতিল" else "Cancel")
                }
            }
        }
    )
}
