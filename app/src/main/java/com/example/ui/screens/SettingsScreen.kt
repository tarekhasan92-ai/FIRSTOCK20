package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessAuditEntity
import com.example.data.local.DepositEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.PurchaseReturnEntity
import com.example.data.local.RetailerPaymentEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockReceiptEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.data.remote.RemoteHealthResult
import com.example.data.repository.FirozaRepository
import com.example.domain.ActionPermissions
import com.example.domain.BackupPreviewInfo
import com.example.domain.BackupSummary
import com.example.domain.BusinessInfo
import com.example.domain.CloudSyncStatus
import com.example.domain.CurrentUser
import com.example.domain.LastBackupMeta
import com.example.domain.RecordUpdateValues
import com.example.domain.ResetMode
import com.example.domain.RestoreOptions
import com.example.domain.SafetySnapshotMeta
import com.example.domain.SecuritySettings
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaFormDialog
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.OwnerPinSetupDialog
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.components.userRoleDisplayLabel
import com.example.ui.components.PermissionToggleRow
import com.example.ui.theme.LocalSemanticColors
import com.example.R
import com.example.util.AlertNotifier
import com.example.util.Formatters
import com.example.util.PrintAndExport
import com.example.widget.DailySummaryWidgetReceiver
import com.example.widget.DealerRiskWidgetReceiver
import com.example.widget.ImeiLookupWidgetReceiver
import com.example.widget.ProfitPulseWidgetReceiver
import com.example.widget.QuickCollectWidgetReceiver
import com.example.widget.QuickOpsWidgetReceiver
import com.example.widget.RetailerDuesWidgetReceiver
import com.example.widget.SalesmanCashWidgetReceiver
import com.example.widget.SupplierDuesWidgetReceiver
import com.example.widget.WarehouseStockWidgetReceiver
import com.example.widget.WidgetUpdater

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    lastBackupSummary: BackupSummary?,
    lastBackupMeta: LastBackupMeta?,
    safetySnapshotMeta: SafetySnapshotMeta?,
    productCount: Int,
    retailerCount: Int,
    userCount: Int,
    sales: List<SaleEntity>,
    movements: List<StockMovementEntity>,
    retailerPayments: List<RetailerPaymentEntity>,
    deposits: List<DepositEntity>,
    supplierPayments: List<SupplierPaymentEntity>,
    stockReceipts: List<StockReceiptEntity>,
    imeis: List<ImeiUnitEntity>,
    expenses: List<ExpenseEntity> = emptyList(),
    salesReturns: List<SalesReturnEntity> = emptyList(),
    purchaseReturns: List<PurchaseReturnEntity> = emptyList(),
    assignmentCount: Int = 0,
    approvalCount: Int = 0,
    auditLogs: List<BusinessAuditEntity>,
    overdueDaysThreshold: Int = 30,
    alertsEnabled: Boolean = true,
    securitySettings: SecuritySettings = SecuritySettings(),
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus(),
    busy: Boolean,
    onSetLang: (AppLang) -> Unit,
    onSaveBusinessInfo: (BusinessInfo) -> Unit,
    onUpdatePassword: (String) -> Unit,
    onSaveOverdueDays: (Int) -> Unit = {},
    onToggleAlerts: (Boolean) -> Unit = {},
    onCheckAlertsNow: () -> Unit = {},
    onSetOwnerPin: (String, Boolean) -> Unit = { _, _ -> },
    onSetPinLockOnLaunch: (Boolean) -> Unit = {},
    onClearOwnerPin: () -> Unit = {},
    onLockNow: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onPushCloudAll: () -> Unit = {},
    onPullCloudAll: () -> Unit = {},
    onToggleCloudAutoSync: (Boolean) -> Unit = {},
    onVerifyCloudTables: ((RemoteHealthResult) -> Unit) -> Unit = {},
    onGetMigrationSql: () -> String = { "" },
    onCreateBackupSnapshot: ((BackupSummary) -> Unit) -> Unit,
    onExportSafetySnapshot: ((BackupSummary) -> Unit) -> Unit,
    onInspectBackupJson: (String) -> BackupPreviewInfo,
    onRestoreBackup: (confirmation: String, jsonText: String, options: RestoreOptions, onDone: () -> Unit) -> Unit,
    onResetAll: (confirmation: String, mode: ResetMode, onDone: () -> Unit) -> Unit,
    onRollbackSafety: (onDone: () -> Unit) -> Unit,
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onCreateUser: (fullName: String, phone: String?, email: String, password: String, role: String, permissions: ActionPermissions) -> Unit = { _, _, _, _, _, _ -> },
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val bn = lang == AppLang.BN

    var newPassword by remember { mutableStateOf("") }
    var bizName by remember(businessInfo) { mutableStateOf(businessInfo.name) }
    var bizAddr by remember(businessInfo) { mutableStateOf(businessInfo.address) }
    var bizPhone by remember(businessInfo) { mutableStateOf(businessInfo.phone) }
    var overdueDaysText by remember(overdueDaysThreshold) { mutableStateOf(overdueDaysThreshold.toString()) }
    var showPinSetupDialog by remember { mutableStateOf(false) }

    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var loadedRestoreJson by remember { mutableStateOf("") }
    var loadedRestoreName by remember { mutableStateOf("") }
    var restorePhrase by remember { mutableStateOf("") }
    var restoreUsersOpt by remember { mutableStateOf(true) }
    var restoreSettingsOpt by remember { mutableStateOf(true) }
    var restoreRisksOpt by remember { mutableStateOf(true) }
    var restoreAuditOpt by remember { mutableStateOf(true) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

    var resetMode by remember { mutableStateOf(ResetMode.BUSINESS_ONLY) }
    var resetPhrase by remember { mutableStateOf("") }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showRollbackConfirmDialog by remember { mutableStateOf(false) }
    var showSqlMigrationDialog by remember { mutableStateOf(false) }
    var showCreateUserDialog by remember { mutableStateOf(false) }
    var remoteHealthNote by remember { mutableStateOf<String?>(null) }

    var activeCorrTab by remember { mutableStateOf("sales") }
    var corrQuery by remember { mutableStateOf("") }
    var corrVisibleCount by remember { mutableIntStateOf(20) }
    var auditQuery by remember { mutableStateOf("") }
    var auditVisibleCount by remember { mutableIntStateOf(25) }
    var deleteDialogTarget by remember { mutableStateOf<Pair<String, Pair<String, String>>?>(null) }
    var editAmountTarget by remember { mutableStateOf<Triple<String, String, Pair<Double, String?>>?>(null) }
    var editExpenseTarget by remember { mutableStateOf<ExpenseEntity?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleAlerts(true)
            AlertNotifier.schedulePeriodicChecks(context, true)
            onCheckAlertsNow()
        } else {
            onToggleAlerts(false)
            AlertNotifier.schedulePeriodicChecks(context, false)
            onShowToast(if (bn) "নোটিফিকেশন অনুমতি দেওয়া হয়নি" else "Notification permission denied")
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        if (uri != null && json != null) {
            PrintAndExport.writeBytesToUri(context, uri, json.toByteArray(Charsets.UTF_8))
            onShowToast(if (bn) "ব্যাকআপ ফাইল সংরক্ষিত হয়েছে" else "Backup file saved")
        }
        pendingBackupJson = null
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            loadedRestoreJson = PrintAndExport.readTextFromUri(context, uri)
            loadedRestoreName = uri.lastPathSegment?.substringAfterLast('/') ?: "backup.json"
        }
    }

    val sectionExpandedState = remember {
        mutableStateMapOf(
            "account" to true,
            "users" to true,
            "cloud" to true,
            "widgets" to false,
            "business" to false,
            "rules" to true,
            "backup" to false,
            "rollback" to true,
            "restore" to false,
            "reset" to false,
            "corr" to false,
            "audit" to false
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletGrid = maxWidth >= 720.dp
        val contentPadding = if (maxWidth >= 600.dp) 20.dp else 14.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Global Expand All / Collapse All bar for Settings sections
                Surface(
                    shape = FirozaCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    FirozaResponsivePair(
                        modifier = Modifier.padding(10.dp),
                        minTwoColumnWidth = 260.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            OutlinedButton(
                                onClick = {
                                    sectionExpandedState.keys.toList().forEach { k ->
                                        sectionExpandedState[k] = true
                                    }
                                },
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = mod.heightIn(min = 48.dp).testTag("settings_expand_all_btn")
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (bn) "সবগুলো খুলুন" else "Expand All",
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        second = { mod ->
                            OutlinedButton(
                                onClick = {
                                    sectionExpandedState.keys.toList().forEach { k ->
                                        sectionExpandedState[k] = false
                                    }
                                },
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = mod.heightIn(min = 48.dp).testTag("settings_collapse_all_btn")
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (bn) "সবগুলো সংকুচিত করুন" else "Collapse All",
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                }

                // Account & Language
                FirozaSectionCard(
                    title = str(StrKey.account),
                    subtitle = "${user.fullName} · ${userRoleDisplayLabel(user.role)}",
                    collapsible = true,
                    initialExpanded = true,
                    expandedOverride = sectionExpandedState["account"],
                    onExpandedChange = { sectionExpandedState["account"] = it },
                    toggleTestTag = "settings_section_account_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${user.fullName} (${user.email})", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${str(StrKey.role)}: ${userRoleDisplayLabel(user.role)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider()
                        Text(str(StrKey.language), fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetLang(AppLang.BN) }
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 10.dp)
                            ) {
                                RadioButton(selected = lang == AppLang.BN, onClick = { onSetLang(AppLang.BN) })
                                Text("বাংলা")
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetLang(AppLang.EN) }
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 10.dp)
                            ) {
                                RadioButton(selected = lang == AppLang.EN, onClick = { onSetLang(AppLang.EN) })
                                Text("English")
                            }
                        }

                        HorizontalDivider()
                        Text(str(StrKey.changePassword), fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text(str(StrKey.newPassword)) },
                            supportingText = { Text(str(StrKey.passwordGuidance)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_new_password_input")
                        )
                        Button(
                            onClick = {
                                onUpdatePassword(newPassword)
                                newPassword = ""
                            },
                            enabled = !busy && newPassword.length >= 12,
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_update_password_btn")
                        ) {
                            Text(str(StrKey.changePassword), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (user.isAdmin) {
                    FirozaSectionCard(
                        title = str(StrKey.allUsers),
                        subtitle = "$userCount ${if (bn) "জন ইউজার" else "users"}",
                        collapsible = true,
                        initialExpanded = true,
                        expandedOverride = sectionExpandedState["users"],
                        onExpandedChange = { sectionExpandedState["users"] = it },
                        toggleTestTag = "settings_section_users_toggle"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (bn) "সেটিংস থেকে নতুন ইউজার এবং রোল তৈরি করুন।" else "Create new users with specific roles and permissions from settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { showCreateUserDialog = true },
                                shape = FirozaButtonShape,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_open_create_user_btn")
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (bn) "নতুন ইউজার ও রোল তৈরি করুন" else "Create New User & Role",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 360° Supabase Cloud & Online Real-Time Sync
                val (cloudPillText, cloudPillBg, cloudPillFg) = when {
                    !cloudSyncStatus.configured -> Triple(
                        if (bn) "কী অনুপস্থিত" else "Key Missing",
                        semantic.warningContainer,
                        semantic.warning
                    )
                    cloudSyncStatus.syncing -> Triple(
                        str(StrKey.syncingNow),
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    cloudSyncStatus.realtimeConnected -> Triple(
                        str(StrKey.realtimeConnected),
                        semantic.successContainer,
                        semantic.success
                    )
                    cloudSyncStatus.online -> Triple(
                        str(StrKey.onlineStandby),
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    else -> Triple(
                        str(StrKey.offlineQueued),
                        semantic.warningContainer,
                        semantic.warning
                    )
                }
                FirozaSectionCard(
                    title = str(StrKey.cloudSync),
                    subtitle = "${str(StrKey.pendingSync)}: ${cloudSyncStatus.pendingCount}",
                    headerAction = {
                        StatusPill(text = cloudPillText, containerColor = cloudPillBg, contentColor = cloudPillFg)
                    },
                    collapsible = true,
                    initialExpanded = true,
                    expandedOverride = sectionExpandedState["cloud"],
                    onExpandedChange = { sectionExpandedState["cloud"] = it },
                    toggleTestTag = "settings_section_cloud_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val syncIcon = when {
                                !cloudSyncStatus.configured || !cloudSyncStatus.online -> Icons.Default.CloudOff
                                cloudSyncStatus.realtimeConnected -> Icons.Default.CloudDone
                                else -> Icons.Default.CloudSync
                            }
                            val syncTint = when {
                                !cloudSyncStatus.configured || !cloudSyncStatus.online -> semantic.warning
                                cloudSyncStatus.realtimeConnected -> semantic.success
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Icon(syncIcon, contentDescription = null, tint = syncTint)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = str(StrKey.cloudSyncDesc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (cloudSyncStatus.supabaseUrl.isNotBlank()) {
                                    Text(
                                        text = cloudSyncStatus.supabaseUrl.removePrefix("https://"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                    if (!cloudSyncStatus.configured) {
                        Surface(
                            shape = FirozaFieldShape,
                            color = semantic.warningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = str(StrKey.secretMissingHint),
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warning,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BackupCountBadge(str(StrKey.pendingSync), cloudSyncStatus.pendingCount)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "${str(StrKey.lastSynced)}: " +
                                    (cloudSyncStatus.lastSyncAt?.let { Formatters.formatDateTime(it) } ?: str(StrKey.neverSynced)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        if (cloudSyncStatus.remoteTablesReady == true) {
                            StatusPill(
                                text = str(StrKey.tablesReady),
                                containerColor = semantic.successContainer,
                                contentColor = semantic.success
                            )
                        }
                    }

                    val displayErr = remoteHealthNote ?: cloudSyncStatus.lastError
                    if (!displayErr.isNullOrBlank() && cloudSyncStatus.remoteTablesReady != true) {
                        Surface(
                            shape = FirozaFieldShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = displayErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = str(StrKey.autoSync),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = cloudSyncStatus.autoSyncEnabled,
                            onCheckedChange = onToggleCloudAutoSync,
                            modifier = Modifier.testTag("settings_cloud_auto_sync_switch")
                        )
                    }

                    Button(
                        onClick = {
                            remoteHealthNote = null
                            onSyncCloudNow()
                        },
                        enabled = !busy && cloudSyncStatus.configured,
                        shape = FirozaButtonShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_cloud_sync_now_btn")
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.syncNow))
                    }

                    if (user.isSuperOrOwner) {
                        FirozaResponsivePair(
                            spacing = 8.dp,
                            first = { mod ->
                                OutlinedButton(
                                    onClick = {
                                        remoteHealthNote = null
                                        onPushCloudAll()
                                    },
                                    enabled = !busy && cloudSyncStatus.configured,
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 48.dp).testTag("settings_cloud_push_all_btn")
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.pushToCloud), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            second = { mod ->
                                OutlinedButton(
                                    onClick = {
                                        remoteHealthNote = null
                                        onPullCloudAll()
                                    },
                                    enabled = !busy && cloudSyncStatus.configured,
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 48.dp).testTag("settings_cloud_pull_all_btn")
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.pullFromCloud), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        )

                        val readyToast = str(StrKey.tablesReady)
                        val missingPrefix = str(StrKey.tablesMissing)
                        FirozaResponsivePair(
                            spacing = 8.dp,
                            first = { mod ->
                                OutlinedButton(
                                    onClick = {
                                        onVerifyCloudTables { res ->
                                            if (res.ok) {
                                                remoteHealthNote = null
                                                onShowToast(readyToast)
                                            } else {
                                                val msg = buildString {
                                                    append(missingPrefix)
                                                    if (res.missingTables.isNotEmpty()) {
                                                        append(": ")
                                                        append(res.missingTables.joinToString(", "))
                                                    }
                                                    if (!res.error.isNullOrBlank()) {
                                                        append(" (")
                                                        append(res.error)
                                                        append(")")
                                                    }
                                                }
                                                remoteHealthNote = msg
                                                onShowToast(msg)
                                            }
                                        }
                                    },
                                    enabled = !busy && cloudSyncStatus.configured,
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 48.dp).testTag("settings_cloud_verify_btn")
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.verifyCloudSchema), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            second = { mod ->
                                OutlinedButton(
                                    onClick = { showSqlMigrationDialog = true },
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 48.dp).testTag("settings_cloud_sql_btn")
                                ) {
                                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.viewSqlSchema), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        )
                    }
                }
            }

            // Home Screen Widgets
            val widgetPinnedMsg = str(StrKey.widgetPinnedHint)
            FirozaSectionCard(
                title = str(StrKey.homeWidgets),
                subtitle = "10",
                collapsible = true,
                initialExpanded = false,
                expandedOverride = sectionExpandedState["widgets"],
                onExpandedChange = { sectionExpandedState["widgets"] = it },
                toggleTestTag = "settings_section_widgets_toggle"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = str(StrKey.homeWidgetsDesc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val widgetEntries = listOf(
                        Triple(
                            context.getString(R.string.widget_daily_label),
                            context.getString(R.string.widget_daily_desc),
                            DailySummaryWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_quick_label),
                            context.getString(R.string.widget_quick_desc),
                            QuickOpsWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_dues_label),
                            context.getString(R.string.widget_dues_desc),
                            RetailerDuesWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_stock_label),
                            context.getString(R.string.widget_stock_desc),
                            WarehouseStockWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_salesman_label),
                            context.getString(R.string.widget_salesman_desc),
                            SalesmanCashWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_collect_label),
                            context.getString(R.string.widget_collect_desc),
                            QuickCollectWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_supplier_label),
                            context.getString(R.string.widget_supplier_desc),
                            SupplierDuesWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_imei_label),
                            context.getString(R.string.widget_imei_desc),
                            ImeiLookupWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_profit_label),
                            context.getString(R.string.widget_profit_desc),
                            ProfitPulseWidgetReceiver::class.java
                        ),
                        Triple(
                            context.getString(R.string.widget_risk_label),
                            context.getString(R.string.widget_risk_desc),
                            DealerRiskWidgetReceiver::class.java
                        )
                    )
                    val renderWidgetCard: @Composable (Int, Triple<String, String, Class<out androidx.glance.appwidget.GlanceAppWidgetReceiver>>, Modifier) -> Unit = { idx, (label, desc, receiverClass), cardMod ->
                        Card(
                            modifier = cardMod,
                            shape = FirozaCardShape,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                if (maxWidth >= 420.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Widgets,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        OutlinedButton(
                                            onClick = {
                                                val ok = WidgetUpdater.requestPinWidget(context, receiverClass)
                                                onShowToast(
                                                    if (ok) widgetPinnedMsg
                                                    else if (lang == AppLang.BN) "হোম স্ক্রিনে লং-প্রেস করে Widgets থেকে যোগ করুন" else "Long-press home screen > Widgets to place"
                                                )
                                            },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("settings_pin_widget_$idx")
                                        ) {
                                            Icon(Icons.Default.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(str(StrKey.addToHomeScreen), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Widgets,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val ok = WidgetUpdater.requestPinWidget(context, receiverClass)
                                                onShowToast(
                                                    if (ok) widgetPinnedMsg
                                                    else if (lang == AppLang.BN) "হোম স্ক্রিনে লং-প্রেস করে Widgets থেকে যোগ করুন" else "Long-press home screen > Widgets to place"
                                                )
                                            },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_pin_widget_$idx")
                                        ) {
                                            Icon(Icons.Default.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(str(StrKey.addToHomeScreen), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isTabletGrid) {
                        widgetEntries.chunked(2).forEachIndexed { rowIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                pair.forEachIndexed { colIdx, entry ->
                                    renderWidgetCard(rowIdx * 2 + colIdx, entry, Modifier.weight(1f))
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        widgetEntries.forEachIndexed { idx, entry ->
                            renderWidgetCard(idx, entry, Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Business Letterhead Settings
            FirozaSectionCard(
                title = str(StrKey.businessInfo),
                subtitle = businessInfo.name,
                collapsible = true,
                initialExpanded = false,
                expandedOverride = sectionExpandedState["business"],
                onExpandedChange = { sectionExpandedState["business"] = it },
                toggleTestTag = "settings_section_business_toggle"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bizName,
                        onValueChange = { bizName = it },
                        label = { Text(str(StrKey.labelName)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("settings_biz_name_input")
                    )
                    FirozaResponsivePair(
                        minTwoColumnWidth = 300.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            OutlinedTextField(
                                value = bizAddr,
                                onValueChange = { bizAddr = it },
                                label = { Text(str(StrKey.address)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                modifier = mod
                            )
                        },
                        second = { mod ->
                            OutlinedTextField(
                                value = bizPhone,
                                onValueChange = { bizPhone = it },
                                label = { Text(str(StrKey.phone)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                modifier = mod
                            )
                        }
                    )
                    Button(
                        onClick = {
                            onSaveBusinessInfo(
                                BusinessInfo(
                                    name = bizName.trim().ifBlank { BusinessInfo.DEFAULT.name },
                                    address = bizAddr.trim().ifBlank { BusinessInfo.DEFAULT.address },
                                    phone = bizPhone.trim().ifBlank { BusinessInfo.DEFAULT.phone }
                                )
                            )
                        },
                        shape = FirozaButtonShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_save_biz_btn")
                    ) {
                        Text(str(StrKey.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Owner / Super Admin Business Rules, Alerts & Owner Security PIN
            if (user.isSuperOrOwner) {
                FirozaSectionCard(
                    title = str(StrKey.businessRules),
                    subtitle = "$overdueDaysThreshold ${str(StrKey.days)}",
                    collapsible = true,
                    initialExpanded = true,
                    expandedOverride = sectionExpandedState["rules"],
                    onExpandedChange = { sectionExpandedState["rules"] = it },
                    toggleTestTag = "settings_section_rules_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            if (maxWidth >= 340.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = overdueDaysText,
                                        onValueChange = { overdueDaysText = it.filter(Char::isDigit) },
                                        label = { Text(str(StrKey.overdueThresholdDays), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f).testTag("settings_overdue_days_input")
                                    )
                                    Button(
                                        onClick = {
                                            val days = overdueDaysText.toIntOrNull()?.coerceIn(1, 365) ?: 30
                                            overdueDaysText = days.toString()
                                            onSaveOverdueDays(days)
                                        },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier.heightIn(min = 52.dp).testTag("settings_save_overdue_days_btn")
                                    ) {
                                        Text(str(StrKey.save), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = overdueDaysText,
                                        onValueChange = { overdueDaysText = it.filter(Char::isDigit) },
                                        label = { Text(str(StrKey.overdueThresholdDays), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.fillMaxWidth().testTag("settings_overdue_days_input")
                                    )
                                    Button(
                                        onClick = {
                                            val days = overdueDaysText.toIntOrNull()?.coerceIn(1, 365) ?: 30
                                            overdueDaysText = days.toString()
                                            onSaveOverdueDays(days)
                                        },
                                        shape = FirozaButtonShape,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_save_overdue_days_btn")
                                    ) {
                                        Text(str(StrKey.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(str(StrKey.enableAlerts), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(str(StrKey.alertsAndNotifications), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(
                                checked = alertsEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasNotificationPermission(context)) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleAlerts(wantEnable)
                                        runCatching { AlertNotifier.schedulePeriodicChecks(context, wantEnable) }
                                    }
                                },
                                modifier = Modifier.testTag("settings_alerts_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasNotificationPermission(context)) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onCheckAlertsNow()
                                }
                            },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_check_alerts_btn")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.checkAlertsNow), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                        }

                        HorizontalDivider()

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val pinInfo: @Composable (Modifier) -> Unit = { pMod ->
                                Row(
                                    modifier = pMod,
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(str(StrKey.securityPin), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = if (securitySettings.hasPin) "PIN Active" else str(StrKey.pinLengthHint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (securitySettings.hasPin) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            val pinBtn: @Composable (Modifier) -> Unit = { bMod ->
                                OutlinedButton(
                                    onClick = { showPinSetupDialog = true },
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = bMod.heightIn(min = 48.dp).testTag("settings_setup_pin_btn")
                                ) {
                                    Text(str(StrKey.setOwnerPin), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (maxWidth >= 340.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    pinInfo(Modifier.weight(1f))
                                    pinBtn(Modifier)
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pinInfo(Modifier.fillMaxWidth())
                                    pinBtn(Modifier.fillMaxWidth())
                                }
                            }
                        }

                        if (securitySettings.hasPin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(str(StrKey.lockOnLaunch), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                Switch(
                                    checked = securitySettings.lockOnLaunch,
                                    onCheckedChange = onSetPinLockOnLaunch,
                                    modifier = Modifier.testTag("settings_lock_on_launch_switch")
                                )
                            }
                            FirozaResponsivePair(
                                spacing = 8.dp,
                                first = { mod ->
                                    Button(
                                        onClick = onLockNow,
                                        shape = FirozaButtonShape,
                                        modifier = mod.heightIn(min = 48.dp).testTag("settings_lock_now_btn")
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.securityPin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                second = { mod ->
                                    OutlinedButton(
                                        onClick = onClearOwnerPin,
                                        shape = FirozaButtonShape,
                                        modifier = mod.heightIn(min = 48.dp).testTag("settings_clear_pin_btn")
                                    ) {
                                        Text(str(StrKey.clearPin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Owner / Super Admin 360° Backup, Auto-Safety Rollback, Restore, Reset, Account Corrections & Audit Log
            if (user.isSuperOrOwner) {
                val restorePreview = remember(loadedRestoreJson) {
                    if (loadedRestoreJson.isBlank()) null else onInspectBackupJson(loadedRestoreJson)
                }

                // 1. 360° Full Backup Card
                val backupLastAt = lastBackupSummary?.exportedAt ?: lastBackupMeta?.exportedAt
                FirozaSectionCard(
                    title = str(StrKey.backup),
                    subtitle = backupLastAt?.let { "${str(StrKey.lastSavedBackup)}: ${Formatters.formatDateTime(it)}" }
                        ?: "${sales.size} ${str(StrKey.sales)} · $productCount ${str(StrKey.products)}",
                    collapsible = true,
                    initialExpanded = false,
                    expandedOverride = sectionExpandedState["backup"],
                    onExpandedChange = { sectionExpandedState["backup"] = it },
                    toggleTestTag = "settings_section_backup_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = str(StrKey.backupScope),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Live Database Summary Overview
                        Surface(
                            shape = FirozaCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = str(StrKey.liveDataOverview),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    BackupCountBadge(if (bn) "প্রোডাক্ট" else "Products", productCount)
                                    BackupCountBadge("IMEI", imeis.size)
                                    BackupCountBadge(if (bn) "ডিলার" else "Retailers", retailerCount)
                                    BackupCountBadge(str(StrKey.assignmentsLabel), assignmentCount)
                                    BackupCountBadge(str(StrKey.approvalsLabel), approvalCount)
                                    BackupCountBadge(if (bn) "রসিদ" else "Receipts", stockReceipts.size)
                                    BackupCountBadge(if (bn) "বিক্রি" else "Sales", sales.size)
                                    BackupCountBadge(if (bn) "খরচ" else "Expenses", expenses.size)
                                    BackupCountBadge(if (bn) "রিটার্ন" else "Returns", salesReturns.size + purchaseReturns.size)
                                    BackupCountBadge(if (bn) "মুভমেন্ট" else "Movements", movements.size)
                                    BackupCountBadge(
                                        if (bn) "আদায় ও জমা" else "Payments",
                                        retailerPayments.size + deposits.size + supplierPayments.size
                                    )
                                    BackupCountBadge(if (bn) "ইউজার" else "Users", userCount)
                                    BackupCountBadge(if (bn) "অডিট লগ" else "Audit Logs", auditLogs.size)
                                }
                            }
                        }

                        FirozaResponsivePair(
                            spacing = 8.dp,
                            first = { mod ->
                                Button(
                                    onClick = {
                                        onCreateBackupSnapshot { summary ->
                                            pendingBackupJson = summary.json
                                            saveBackupLauncher.launch("firoza-backup-${Formatters.todayIsoDhaka()}.json")
                                        }
                                    },
                                    enabled = !busy,
                                    shape = FirozaButtonShape,
                                    modifier = mod.height(48.dp).testTag("settings_export_backup_btn")
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.downloadBackup), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            second = { mod ->
                                OutlinedButton(
                                    onClick = {
                                        onCreateBackupSnapshot { summary ->
                                            PrintAndExport.shareBackupJson(
                                                context = context,
                                                fileName = "firoza-backup-${Formatters.todayIsoDhaka()}.json",
                                                jsonText = summary.json
                                            )
                                        }
                                    },
                                    enabled = !busy,
                                    shape = FirozaButtonShape,
                                    modifier = mod.height(48.dp).testTag("settings_share_backup_btn")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.shareBackup), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        )

                        val lastExportAt = lastBackupSummary?.exportedAt ?: lastBackupMeta?.exportedAt
                        val lastTotal = lastBackupSummary?.counts?.values?.sum() ?: lastBackupMeta?.totalRecords
                        if (lastExportAt != null) {
                            Surface(
                                shape = FirozaFieldShape,
                                color = semantic.successContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = semantic.success, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${str(StrKey.lastSavedBackup)}: ${Formatters.formatDateTime(lastExportAt)}" +
                                            (lastTotal?.let { " ($it ${if (bn) "রেকর্ড" else "records"})" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.success,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Auto-Safety Rollback Banner (when a pre-restore / pre-reset snapshot is stored)
                if (safetySnapshotMeta != null) {
                    FirozaSectionCard(
                        title = str(StrKey.safetyRollbackTitle),
                        subtitle = Formatters.formatDateTime(safetySnapshotMeta.createdAt),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                        collapsible = true,
                        initialExpanded = true,
                        expandedOverride = sectionExpandedState["rollback"],
                        onExpandedChange = { sectionExpandedState["rollback"] = it },
                        toggleTestTag = "settings_section_rollback_toggle"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = str(StrKey.safetyRollbackDesc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = Formatters.formatDateTime(safetySnapshotMeta.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            FirozaResponsivePair(
                                spacing = 8.dp,
                                first = { mod ->
                                    Button(
                                        onClick = { showRollbackConfirmDialog = true },
                                        enabled = !busy,
                                        shape = FirozaButtonShape,
                                        modifier = mod.heightIn(min = 48.dp).testTag("settings_rollback_safety_btn")
                                    ) {
                                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.rollbackNow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                second = { mod ->
                                    OutlinedButton(
                                        onClick = {
                                            onExportSafetySnapshot { summary ->
                                                pendingBackupJson = summary.json
                                                saveBackupLauncher.launch("firoza-safety-snapshot-${Formatters.todayIsoDhaka()}.json")
                                            }
                                        },
                                        enabled = !busy,
                                        shape = FirozaButtonShape,
                                        modifier = mod.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.saveSafetyFile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            )
                        }
                    }
                }

                // 3. 360° Restore Card
                FirozaSectionCard(
                    title = str(StrKey.restore),
                    subtitle = loadedRestoreName.ifBlank { null },
                    collapsible = true,
                    initialExpanded = false,
                    expandedOverride = sectionExpandedState["restore"],
                    onExpandedChange = { sectionExpandedState["restore"] = it },
                    toggleTestTag = "settings_section_restore_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(str(StrKey.restoreScope), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(str(StrKey.safetyBackup), style = MaterialTheme.typography.bodySmall, color = semantic.warning)
                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_choose_restore_btn")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (loadedRestoreName.isBlank()) str(StrKey.chooseFile) else loadedRestoreName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (restorePreview != null) {
                            Card(
                                shape = FirozaCardShape,
                                colors = CardDefaults.cardColors(
                                    containerColor = if (restorePreview.valid) MaterialTheme.colorScheme.surfaceContainerLow
                                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (restorePreview.valid) MaterialTheme.colorScheme.outlineVariant
                                    else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${str(StrKey.backupPreview)} (v${restorePreview.version})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        when (restorePreview.checksumStatus) {
                                            "verified" -> StatusPill(
                                                text = str(StrKey.integrityVerified),
                                                containerColor = semantic.successContainer,
                                                contentColor = semantic.success
                                            )
                                            "legacy" -> StatusPill(
                                                text = str(StrKey.legacyBackup),
                                                containerColor = semantic.warningContainer,
                                                contentColor = semantic.warning
                                            )
                                            else -> StatusPill(
                                                text = str(StrKey.integrityCorrupted),
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }

                                    if (!restorePreview.valid) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = restorePreview.errorMessage ?: "Invalid backup file",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    } else {
                                        if (!restorePreview.businessName.isNullOrBlank() || restorePreview.exportedAtIso.isNotBlank()) {
                                            Text(
                                                text = listOfNotNull(
                                                    restorePreview.businessName,
                                                    restorePreview.exportedAtIso.takeIf { it.isNotBlank() }?.take(19)?.replace('T', ' ')
                                                ).joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            BackupCountBadge(if (bn) "প্রোডাক্ট" else "Products", restorePreview.counts["products"] ?: 0)
                                            BackupCountBadge("IMEI", restorePreview.counts["imei_units"] ?: 0)
                                            BackupCountBadge(if (bn) "ডিলার" else "Retailers", restorePreview.counts["retailers"] ?: 0)
                                            val assignCnt = restorePreview.counts["retailer_salesman_assignments"] ?: 0
                                            if (assignCnt > 0) BackupCountBadge(str(StrKey.assignmentsLabel), assignCnt)
                                            val appCnt = restorePreview.counts["retailer_approval_requests"] ?: 0
                                            if (appCnt > 0) BackupCountBadge(str(StrKey.approvalsLabel), appCnt)
                                            BackupCountBadge(if (bn) "রসিদ" else "Receipts", restorePreview.counts["stock_receipts"] ?: 0)
                                            BackupCountBadge(if (bn) "বিক্রি" else "Sales", restorePreview.counts["sales"] ?: 0)
                                            BackupCountBadge(if (bn) "খরচ" else "Expenses", restorePreview.counts["expenses"] ?: 0)
                                            BackupCountBadge(
                                                if (bn) "রিটার্ন" else "Returns",
                                                (restorePreview.counts["sales_returns"] ?: 0) + (restorePreview.counts["purchase_returns"] ?: 0)
                                            )
                                            BackupCountBadge(
                                                if (bn) "আদায়/জমা" else "Payments",
                                                (restorePreview.counts["retailer_payments"] ?: 0) +
                                                    (restorePreview.counts["deposits"] ?: 0) +
                                                    (restorePreview.counts["supplier_payments"] ?: 0)
                                            )
                                            if (restorePreview.hasUsers) {
                                                BackupCountBadge(if (bn) "ইউজার" else "Users", restorePreview.counts["users"] ?: 0)
                                            }
                                            if (restorePreview.hasAuditLogs) {
                                                BackupCountBadge(if (bn) "অডিট" else "Audit", restorePreview.counts["business_audit"] ?: 0)
                                            }
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                        if (restorePreview.hasUsers) {
                                            RestoreOptionRow(
                                                label = str(StrKey.restoreUsersOption),
                                                checked = restoreUsersOpt,
                                                onToggle = { restoreUsersOpt = it }
                                            )
                                        }
                                        if (restorePreview.hasBusinessInfo) {
                                            RestoreOptionRow(
                                                label = str(StrKey.restoreSettingsOption),
                                                checked = restoreSettingsOpt,
                                                onToggle = { restoreSettingsOpt = it }
                                            )
                                        }
                                        if (restorePreview.hasRiskAndBlocks) {
                                            RestoreOptionRow(
                                                label = str(StrKey.restoreRiskOption),
                                                checked = restoreRisksOpt,
                                                onToggle = { restoreRisksOpt = it }
                                            )
                                        }
                                        if (restorePreview.hasAuditLogs) {
                                            RestoreOptionRow(
                                                label = str(StrKey.restoreAuditOption),
                                                checked = restoreAuditOpt,
                                                onToggle = { restoreAuditOpt = it }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = restorePhrase,
                            onValueChange = { restorePhrase = it },
                            label = { Text("${str(StrKey.confirmText)} (${FirozaRepository.RESTORE_PHRASE})") },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_restore_phrase_input")
                        )
                        Button(
                            onClick = { showRestoreConfirmDialog = true },
                            enabled = !busy && restorePreview?.valid == true && restorePhrase == FirozaRepository.RESTORE_PHRASE,
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_restore_confirm_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.restore))
                        }
                    }
                }

                // 4. 360° Reset Card (Business Reset vs Factory Full Reset)
                FirozaSectionCard(
                    title = str(StrKey.resetAll),
                    subtitle = if (resetMode == ResetMode.FACTORY_FULL) str(StrKey.resetModeFactory) else str(StrKey.resetModeBusiness),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f),
                    collapsible = true,
                    initialExpanded = false,
                    expandedOverride = sectionExpandedState["reset"],
                    onExpandedChange = { sectionExpandedState["reset"] = it },
                    toggleTestTag = "settings_section_reset_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FirozaResponsivePair(
                            spacing = 8.dp,
                            first = { mod ->
                                ResetModeOptionCard(
                                    selected = resetMode == ResetMode.BUSINESS_ONLY,
                                    title = str(StrKey.resetModeBusiness),
                                    description = str(StrKey.resetBusinessDesc),
                                    onClick = { resetMode = ResetMode.BUSINESS_ONLY },
                                    modifier = mod
                                )
                            },
                            second = { mod ->
                                ResetModeOptionCard(
                                    selected = resetMode == ResetMode.FACTORY_FULL,
                                    title = str(StrKey.resetModeFactory),
                                    description = str(StrKey.resetFactoryDesc),
                                    isDanger = true,
                                    onClick = { resetMode = ResetMode.FACTORY_FULL },
                                    modifier = mod
                                )
                            }
                        )

                        Text(str(StrKey.resetWarning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        OutlinedTextField(
                            value = resetPhrase,
                            onValueChange = { resetPhrase = it },
                            label = { Text("${str(StrKey.confirmText)} (${FirozaRepository.RESET_PHRASE})") },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_reset_phrase_input")
                        )
                        Button(
                            onClick = { showResetConfirmDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            enabled = !busy && resetPhrase == FirozaRepository.RESET_PHRASE,
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_reset_confirm_btn")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (resetMode == ResetMode.FACTORY_FULL) str(StrKey.resetModeFactory) else str(StrKey.resetModeBusiness),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Transaction Controls / Account Corrections
                FirozaSectionCard(
                    title = str(StrKey.transactionControls),
                    subtitle = "${sales.size} ${str(StrKey.sales)} · ${expenses.size} ${str(StrKey.expenses)}",
                    collapsible = true,
                    initialExpanded = false,
                    expandedOverride = sectionExpandedState["corr"],
                    onExpandedChange = { sectionExpandedState["corr"] = it },
                    toggleTestTag = "settings_section_corr_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(str(StrKey.transactionSafety), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val corrTabs = listOf(
                            "sales" to str(StrKey.sales),
                            "movements" to str(StrKey.stock),
                            "payments" to str(StrKey.collectPayment),
                            "receipts" to str(StrKey.receipts),
                            "imeis" to "IMEI",
                            "expenses" to str(StrKey.expenses)
                        )
                        val activeCorrIdx = corrTabs.indexOfFirst { it.first == activeCorrTab }.coerceAtLeast(0)
                        com.example.ui.components.FirozaResponsiveTabBar(
                            tabs = corrTabs.map { com.example.ui.components.FirozaTabItem(label = it.second) },
                            selectedIndex = activeCorrIdx,
                            onSelect = { idx ->
                                activeCorrTab = corrTabs[idx].first
                                corrVisibleCount = 20
                            },
                            minSingleRowWidthPerTab = 112.dp
                        )

                        OutlinedTextField(
                            value = corrQuery,
                            onValueChange = { corrQuery = it; corrVisibleCount = 20 },
                            placeholder = { Text(str(StrKey.searchAuditLogs)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_corr_search_input")
                        )

                        val cq = corrQuery.trim().lowercase()
                        when (activeCorrTab) {
                            "sales" -> {
                                val list = sales.filter { s ->
                                    cq.isEmpty() || s.id.lowercase().contains(cq) || s.total.toString().contains(cq) || Formatters.formatDateTime(s.createdAt).lowercase().contains(cq)
                                }
                                if (list.isEmpty()) EmptyStateBanner(str(StrKey.noData))
                                else {
                                    list.take(corrVisibleCount).forEach { s ->
                                        CorrectionRow(
                                            title = "${str(StrKey.saleInvoice)} · ${Formatters.money(s.total)}",
                                            subtitle = "${Formatters.formatDateTime(s.createdAt)} · ${str(StrKey.paid)}: ${Formatters.money(s.paid)}",
                                            canEdit = false,
                                            onEdit = {},
                                            onDelete = { deleteDialogTarget = "sales" to (s.id to Formatters.money(s.total)) }
                                        )
                                    }
                                    if (list.size > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${list.size - corrVisibleCount})") }
                                    }
                                }
                            }
                            "movements" -> {
                                val nonSale = movements.filter { m ->
                                    m.kind != "sale" && (cq.isEmpty() || m.kind.lowercase().contains(cq) || (m.imei?.lowercase()?.contains(cq) == true))
                                }
                                if (nonSale.isEmpty()) EmptyStateBanner(str(StrKey.noData))
                                else {
                                    nonSale.take(corrVisibleCount).forEach { m ->
                                        CorrectionRow(
                                            title = "${m.kind.uppercase()} x ${m.qty}${m.imei?.let { " ($it)" } ?: ""}",
                                            subtitle = Formatters.formatDateTime(m.createdAt),
                                            canEdit = false,
                                            onEdit = {},
                                            onDelete = { deleteDialogTarget = "stock_movements" to (m.id to "${m.kind} x ${m.qty}") }
                                        )
                                    }
                                    if (nonSale.size > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${nonSale.size - corrVisibleCount})") }
                                    }
                                }
                            }
                            "payments" -> {
                                val rpFiltered = retailerPayments.filter { cq.isEmpty() || it.amount.toString().contains(cq) || (it.note?.lowercase()?.contains(cq) == true) }
                                val depFiltered = deposits.filter { cq.isEmpty() || it.amount.toString().contains(cq) || (it.note?.lowercase()?.contains(cq) == true) }
                                val spFiltered = supplierPayments.filter { cq.isEmpty() || it.supplier.lowercase().contains(cq) || it.amount.toString().contains(cq) || (it.note?.lowercase()?.contains(cq) == true) }
                                val combinedCount = rpFiltered.size + depFiltered.size + spFiltered.size
                                if (combinedCount == 0) {
                                    EmptyStateBanner(str(StrKey.noData))
                                } else {
                                    var remaining = corrVisibleCount
                                    for (p in rpFiltered) {
                                        if (remaining-- <= 0) break
                                        CorrectionRow(
                                            title = "${str(StrKey.collectPayment)} · ${Formatters.money(p.amount)}",
                                            subtitle = Formatters.formatDateTime(p.createdAt) + (p.note?.let { " · $it" } ?: ""),
                                            canEdit = true,
                                            onEdit = { editAmountTarget = Triple("retailer_payments", p.id, p.amount to p.note) },
                                            onDelete = { deleteDialogTarget = "retailer_payments" to (p.id to Formatters.money(p.amount)) }
                                        )
                                    }
                                    for (d in depFiltered) {
                                        if (remaining-- <= 0) break
                                        CorrectionRow(
                                            title = "${str(StrKey.deposit)} · ${Formatters.money(d.amount)}",
                                            subtitle = Formatters.formatDateTime(d.createdAt) + (d.note?.let { " · $it" } ?: ""),
                                            canEdit = true,
                                            onEdit = { editAmountTarget = Triple("deposits", d.id, d.amount to d.note) },
                                            onDelete = { deleteDialogTarget = "deposits" to (d.id to Formatters.money(d.amount)) }
                                        )
                                    }
                                    for (sp in spFiltered) {
                                        if (remaining-- <= 0) break
                                        CorrectionRow(
                                            title = "${str(StrKey.paySupplier)} (${sp.supplier}) · ${Formatters.money(sp.amount)}",
                                            subtitle = Formatters.formatDateTime(sp.createdAt) + (sp.note?.let { " · $it" } ?: ""),
                                            canEdit = true,
                                            onEdit = { editAmountTarget = Triple("supplier_payments", sp.id, sp.amount to sp.note) },
                                            onDelete = { deleteDialogTarget = "supplier_payments" to (sp.id to "${sp.supplier} · ${Formatters.money(sp.amount)}") }
                                        )
                                    }
                                    if (combinedCount > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${combinedCount - corrVisibleCount})") }
                                    }
                                }
                            }
                            "receipts" -> {
                                val unusedReceipts = stockReceipts.filter {
                                    it.quantityRemaining == it.quantityReceived &&
                                        (cq.isEmpty() || it.supplier.lowercase().contains(cq) || (it.purchaseReference?.lowercase()?.contains(cq) == true))
                                }
                                if (unusedReceipts.isEmpty()) EmptyStateBanner(str(StrKey.noReceipts))
                                else {
                                    unusedReceipts.take(corrVisibleCount).forEach { r ->
                                        CorrectionRow(
                                            title = "${r.supplier} · ${r.receivedOn} (x${r.quantityReceived})",
                                            subtitle = "${str(StrKey.unitCost)}: ${Formatters.money(r.unitCost)}" + (r.purchaseReference?.let { " · $it" } ?: ""),
                                            canEdit = false,
                                            onEdit = {},
                                            onDelete = { deleteDialogTarget = "stock_receipts" to (r.id to "${r.supplier} · ${r.receivedOn}") }
                                        )
                                    }
                                    if (unusedReceipts.size > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${unusedReceipts.size - corrVisibleCount})") }
                                    }
                                }
                            }
                            "imeis" -> {
                                val inStockImeis = imeis.filter {
                                    it.status == "in_stock" && (cq.isEmpty() || it.imei.lowercase().contains(cq))
                                }
                                if (inStockImeis.isEmpty()) EmptyStateBanner(str(StrKey.noData))
                                else {
                                    inStockImeis.take(corrVisibleCount).forEach { u ->
                                        CorrectionRow(
                                            title = u.imei,
                                            subtitle = "${u.status} · ${Formatters.formatDate(u.createdAt)}",
                                            canEdit = false,
                                            onEdit = {},
                                            onDelete = { deleteDialogTarget = "imei_units" to (u.id to u.imei) }
                                        )
                                    }
                                    if (inStockImeis.size > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${inStockImeis.size - corrVisibleCount})") }
                                    }
                                }
                            }
                            "expenses" -> {
                                val filteredExp = expenses.filter {
                                    cq.isEmpty() || it.title.lowercase().contains(cq) || it.category.lowercase().contains(cq) || (it.note?.lowercase()?.contains(cq) == true)
                                }
                                if (filteredExp.isEmpty()) EmptyStateBanner(str(StrKey.noData))
                                else {
                                    filteredExp.take(corrVisibleCount).forEach { exp ->
                                        CorrectionRow(
                                            title = "${exp.title} (${exp.category}) · ${Formatters.money(exp.amount)}",
                                            subtitle = "${exp.spentOn}${exp.note?.let { " · $it" } ?: ""}",
                                            canEdit = true,
                                            onEdit = { editExpenseTarget = exp },
                                            onDelete = { deleteDialogTarget = "expenses" to (exp.id to "${exp.title} (${Formatters.money(exp.amount)})") }
                                        )
                                    }
                                    if (filteredExp.size > corrVisibleCount) {
                                        OutlinedButton(
                                            onClick = { corrVisibleCount += 20 },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("${str(StrKey.showMore)} (${filteredExp.size - corrVisibleCount})") }
                                    }
                                }
                            }
                        }
                    }
                }

                // Audit Log
                FirozaSectionCard(
                    title = str(StrKey.auditLog),
                    subtitle = "${auditLogs.size}",
                    collapsible = true,
                    initialExpanded = false,
                    expandedOverride = sectionExpandedState["audit"],
                    onExpandedChange = { sectionExpandedState["audit"] = it },
                    toggleTestTag = "settings_section_audit_toggle"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = auditQuery,
                            onValueChange = { auditQuery = it; auditVisibleCount = 25 },
                            placeholder = { Text(str(StrKey.searchAuditLogs)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("settings_audit_search_input")
                        )
                        val aq = auditQuery.trim().lowercase()
                        val filteredAudits = auditLogs.filter { a ->
                            aq.isEmpty() ||
                                a.action.lowercase().contains(aq) ||
                                (a.entity?.lowercase()?.contains(aq) == true) ||
                                (a.reason?.lowercase()?.contains(aq) == true) ||
                                (a.afterData?.lowercase()?.contains(aq) == true)
                        }
                        if (filteredAudits.isEmpty()) {
                            EmptyStateBanner(str(StrKey.noData))
                        } else {
                            filteredAudits.take(auditVisibleCount).forEachIndexed { idx, a ->
                                if (idx > 0) HorizontalDivider()
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text("${a.action.uppercase()} ${a.entity ?: ""}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                    if (!a.reason.isNullOrBlank()) {
                                        Text(a.reason, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        Formatters.formatDateTime(a.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (filteredAudits.size > auditVisibleCount) {
                                OutlinedButton(
                                    onClick = { auditVisibleCount += 25 },
                                    shape = FirozaButtonShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_audit_show_more")
                                ) {
                                    Text("${str(StrKey.showMore)} (${filteredAudits.size - auditVisibleCount})")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
        }
    }

    if (showPinSetupDialog) {
        OwnerPinSetupDialog(
            hasExistingPin = securitySettings.hasPin,
            initialLockOnLaunch = securitySettings.lockOnLaunch,
            onDismiss = { showPinSetupDialog = false },
            onSavePin = { pin, lockLaunch ->
                onSetOwnerPin(pin, lockLaunch)
                showPinSetupDialog = false
            },
            onClearPin = {
                onClearOwnerPin()
                showPinSetupDialog = false
            }
        )
    }

    editExpenseTarget?.let { exp ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.EXPENSE,
            initialTitle = exp.title,
            initialField1 = exp.title,
            initialField2 = Formatters.moneyInput(exp.amount),
            initialField3 = exp.note ?: "",
            initialExtra1 = exp.category,
            initialExtra2 = exp.spentOn,
            initialSalesmanId = exp.salesmanId ?: "",
            onDismiss = { editExpenseTarget = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("expenses", exp.id, "update", values, reason)
                editExpenseTarget = null
            },
            onConfirmDelete = {}
        )
    }

    deleteDialogTarget?.let { (table, idTitle) ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = idTitle.second,
            onDismiss = { deleteDialogTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord(table, idTitle.first, "delete", null, reason)
                deleteDialogTarget = null
            }
        )
    }

    editAmountTarget?.let { (table, id, amtNote) ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.AMOUNT_NOTE,
            initialTitle = Formatters.money(amtNote.first),
            initialField1 = amtNote.first.toString(),
            initialField2 = amtNote.second ?: "",
            onDismiss = { editAmountTarget = null },
            onConfirmEdit = { values, reason ->
                onManageRecord(table, id, "update", values, reason)
                editAmountTarget = null
            },
            onConfirmDelete = {}
        )
    }

    if (showRestoreConfirmDialog) {
        FirozaFormDialog(
            title = str(StrKey.confirmRestoreTitle),
            onDismissRequest = { showRestoreConfirmDialog = false },
            actions = {
                TextButton(
                    onClick = { showRestoreConfirmDialog = false },
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.cancel))
                }
                Button(
                    onClick = {
                        showRestoreConfirmDialog = false
                        onRestoreBackup(
                            restorePhrase,
                            loadedRestoreJson,
                            RestoreOptions(
                                restoreUsersAndAccess = restoreUsersOpt,
                                restoreBusinessInfoAndLang = restoreSettingsOpt,
                                restoreRiskAndBlocks = restoreRisksOpt,
                                restoreAuditLogs = restoreAuditOpt
                            )
                        ) {
                            restorePhrase = ""
                            loadedRestoreJson = ""
                            loadedRestoreName = ""
                        }
                    },
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        ) {
            Text(
                text = if (bn) "নির্বাচিত ব্যাকআপ ফাইল ($loadedRestoreName) থেকে ডাটা রিস্টোর করা হবে। রিস্টোর শুরুর আগে বর্তমান অবস্থার অটো-সেফটি ব্যাকআপ রাখা হবে।"
                else "Data will be restored from ($loadedRestoreName). An auto-safety snapshot of current data will be captured first.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showResetConfirmDialog) {
        FirozaFormDialog(
            title = str(StrKey.confirmResetTitle),
            onDismissRequest = { showResetConfirmDialog = false },
            actions = {
                TextButton(
                    onClick = { showResetConfirmDialog = false },
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.cancel))
                }
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onResetAll(resetPhrase, resetMode) {
                            resetPhrase = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        ) {
            Text(
                text = if (resetMode == ResetMode.FACTORY_FULL) str(StrKey.resetFactoryDesc) else str(StrKey.resetBusinessDesc),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = str(StrKey.resetWarning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (showRollbackConfirmDialog) {
        FirozaFormDialog(
            title = str(StrKey.safetyRollbackTitle),
            onDismissRequest = { showRollbackConfirmDialog = false },
            actions = {
                TextButton(
                    onClick = { showRollbackConfirmDialog = false },
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.cancel))
                }
                Button(
                    onClick = {
                        showRollbackConfirmDialog = false
                        onRollbackSafety {}
                    },
                    shape = FirozaButtonShape
                ) {
                    Text(str(StrKey.rollbackNow))
                }
            }
        ) {
            Text(
                text = str(StrKey.safetyRollbackDesc),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (showSqlMigrationDialog) {
        val sqlText = remember { onGetMigrationSql() }
        val copiedMsg = str(StrKey.sqlCopied)
        FirozaFormDialog(
            title = str(StrKey.schemaSqlTitle),
            onDismissRequest = { showSqlMigrationDialog = false },
            actions = {
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Firoza Enterprise 360 Supabase Migration SQL")
                            putExtra(Intent.EXTRA_TEXT, sqlText)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, null))
                    },
                    shape = FirozaButtonShape,
                    modifier = Modifier.testTag("settings_share_sql_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(str(StrKey.shareSql))
                }
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Firoza Supabase SQL", sqlText))
                        onShowToast(copiedMsg)
                    },
                    shape = FirozaButtonShape,
                    modifier = Modifier.testTag("settings_copy_sql_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(str(StrKey.copySql))
                }
            }
        ) {
            Text(
                text = str(StrKey.sqlMigrationGuide),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = FirozaCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = sqlText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }
        }
    }

    if (showCreateUserDialog) {
        var uName by remember { mutableStateOf("") }
        var uEmail by remember { mutableStateOf("") }
        var uPhone by remember { mutableStateOf("") }
        var uPwd by remember { mutableStateOf("") }
        var uRole by remember { mutableStateOf("salesman") }
        var pSales by remember { mutableStateOf(true) }
        var pReturns by remember { mutableStateOf(true) }
        var pRet by remember { mutableStateOf(true) }
        var pPay by remember { mutableStateOf(true) }
        var err by remember { mutableStateOf<String?>(null) }

        FirozaFormDialog(
            title = if (bn) "নতুন ইউজার তৈরি করুন" else "Create New User",
            subtitle = if (bn) "রোল এবং অনুমতি নির্ধারণ করুন" else "Assign role and permissions",
            onDismissRequest = { showCreateUserDialog = false },
            actions = {
                TextButton(onClick = { showCreateUserDialog = false }, shape = FirozaButtonShape) {
                    Text(str(StrKey.cancel))
                }
                Button(
                    onClick = {
                        val cleanName = uName.trim()
                        val cleanEmail = uEmail.trim().lowercase()
                        if (cleanName.isEmpty() || cleanEmail.isEmpty()) {
                            err = "Name and email required"
                            return@Button
                        }
                        if (uPwd.length < 12) {
                            err = "Password must be at least 12 characters"
                            return@Button
                        }
                        onCreateUser(cleanName, uPhone.trim().ifBlank { null }, cleanEmail, uPwd, uRole, ActionPermissions(pSales, pReturns, pRet, pPay))
                        showCreateUserDialog = false
                        onShowToast(if (bn) "ইউজার সফলভাবে তৈরি হয়েছে" else "User created successfully")
                    },
                    shape = FirozaButtonShape,
                    modifier = Modifier.testTag("settings_confirm_create_user_btn")
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        ) {
            OutlinedTextField(
                value = uName,
                onValueChange = { uName = it; err = null },
                label = { Text(if (bn) "পূর্ণ নাম" else "Full Name") },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("create_user_name_input")
            )
            OutlinedTextField(
                value = uEmail,
                onValueChange = { uEmail = it; err = null },
                label = { Text(if (bn) "ইমেইল" else "Email") },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("create_user_email_input")
            )
            OutlinedTextField(
                value = uPhone,
                onValueChange = { uPhone = it; err = null },
                label = { Text(if (bn) "ফোন নম্বর" else "Phone") },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("create_user_phone_input")
            )
            OutlinedTextField(
                value = uPwd,
                onValueChange = { uPwd = it; err = null },
                label = { Text(str(StrKey.newPassword)) },
                supportingText = { Text(str(StrKey.passwordGuidance)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("create_user_pwd_input")
            )

            Text(str(StrKey.role), fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CurrentUser.ALL_ROLES.forEach { roleCode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { uRole = roleCode }
                            .padding(end = 8.dp)
                            .testTag("create_role_$roleCode")
                    ) {
                        RadioButton(selected = uRole == roleCode, onClick = { uRole = roleCode })
                        Text(userRoleDisplayLabel(roleCode), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (uRole == "salesman") {
                HorizontalDivider()
                Text(str(StrKey.permissions), fontWeight = FontWeight.SemiBold)
                PermissionToggleRow(str(StrKey.sales), pSales) { pSales = it }
                PermissionToggleRow(str(StrKey.returnGoods), pReturns) { pReturns = it }
                PermissionToggleRow(str(StrKey.retailers), pRet) { pRet = it }
                PermissionToggleRow(str(StrKey.collectPayment), pPay) { pPay = it }
            }

            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}



@Composable
private fun BackupCountBadge(label: String, count: Int) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun RestoreOptionRow(
    label: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onToggle(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ResetModeOptionCard(
    selected: Boolean,
    title: String,
    description: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        selected && isDanger -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        selected && isDanger -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.surface
    }
    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(FirozaCardShape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RadioButton(selected = selected, onClick = onClick)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isDanger && selected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CorrectionRow(
    title: String,
    subtitle: String,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            RecordActionsInline(
                canEdit = canEdit,
                canDelete = true,
                onEditClick = onEdit,
                onDeleteClick = onDelete,
                tagPrefix = "corr"
            )
        }
    }
}
