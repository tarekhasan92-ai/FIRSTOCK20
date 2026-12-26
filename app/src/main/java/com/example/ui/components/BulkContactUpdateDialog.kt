package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.RetailerBalanceRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.util.PrintAndExport

/**
 * Lets admins bulk-update phone and address for missing-contact retailers
 * (such as the 186 imported Troyee customers) via paste or CSV file.
 * Format per line: Retailer Name, Phone, Address
 */
@Composable
fun BulkContactUpdateDialog(
    retailers: List<RetailerBalanceRow>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmUpdate: (List<Triple<String, String?, String?>>) -> Unit
) {
    val context = LocalContext.current
    val bn = LocalAppLang.current == AppLang.BN
    var csvText by remember { mutableStateOf("") }

    val retailerByName = remember(retailers) {
        retailers.associateBy { it.name.trim().lowercase() }
    }

    val parsedMatches = remember(csvText, retailerByName) {
        csvText.lines().mapNotNull { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split(",", ";", "\t").map { it.trim() }
            val name = parts.getOrNull(0)?.lowercase().orEmpty()
            val phone = parts.getOrNull(1)?.ifBlank { null }
            val addr = parts.getOrNull(2)?.ifBlank { null }
            val ret = retailerByName[name] ?: return@mapNotNull null
            if (phone == null && addr == null) null else Triple(ret.id, phone, addr)
        }
    }

    val pickCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = PrintAndExport.readTextFromUri(context, uri)
            if (raw.isNotBlank()) csvText = raw
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (bn) "বাল্ক ফোন/ঠিকানা আপডেট" else "Bulk Contact Update", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (bn) {
                        "প্রতি লাইনে লিখুন: দোকানের নাম, ফোন নম্বর, ঠিকানা (CSV ফাইল থেকেও লোড করতে পারবেন)"
                    } else {
                        "One line per retailer: Name, Phone, Address (or import a CSV file)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { pickCsvLauncher.launch(arrayOf("text/*", "application/csv")) },
                    shape = FirozaButtonShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (bn) "CSV ফাইল লোড করুন" else "Load CSV File")
                }
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it },
                    label = { Text("Name, Phone, Address") },
                    minLines = 5,
                    maxLines = 10,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_contact_textarea")
                )
                Text(
                    text = if (bn) "মিলেছে: ${parsedMatches.size} টি রিটেইলার" else "Matched: ${parsedMatches.size} retailers",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmUpdate(parsedMatches) },
                enabled = !busy && parsedMatches.isNotEmpty(),
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("bulk_contact_confirm_btn")
            ) {
                Text(if (bn) "আপডেট করুন (${parsedMatches.size})" else "Update (${parsedMatches.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (bn) "বাতিল" else "Cancel")
            }
        }
    )
}
