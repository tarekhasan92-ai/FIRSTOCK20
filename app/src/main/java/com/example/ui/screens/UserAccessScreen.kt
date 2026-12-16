package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessAuditEntity
import com.example.data.local.UserEntity
import com.example.domain.ActionPermissions
import com.example.domain.CurrentUser
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaFormDialog
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.components.userRoleDisplayLabel
import com.example.ui.components.PermissionToggleRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserAccessScreen(
    currentUser: CurrentUser,
    users: List<UserEntity>,
    accessHistory: List<BusinessAuditEntity>,
    busy: Boolean,
    onManageUserAccess: (
        targetUserId: String,
        role: String,
        active: Boolean,
        permissions: ActionPermissions,
        reason: String
    ) -> Unit,
    onResetUserPassword: (
        targetUserId: String,
        newPassword: String,
        reason: String
    ) -> Unit = { _, _, _ -> }
) {
    val semantic = LocalSemanticColors.current
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("all") } // "all" | "admin" | "salesman" | "inactive"
    var editTarget by remember { mutableStateOf<UserEntity?>(null) }
    var resetTarget by remember { mutableStateOf<UserEntity?>(null) }
    var historyQuery by remember { mutableStateOf("") }
    var historyVisibleCount by remember(accessHistory.size, historyQuery) { mutableIntStateOf(15) }

    val filtered = remember(users, search, filterMode) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val matchQ = q.isEmpty() || u.fullName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                (u.phone?.lowercase()?.contains(q) == true)
            val matchFilter = when (filterMode) {
                "admin" -> u.role in CurrentUser.APPROVER_ROLES
                "salesman" -> u.role == "salesman"
                "inactive" -> !u.active
                else -> true
            }
            matchQ && matchFilter
        }
    }

    val ownerCount = remember(users) { users.count { it.role in CurrentUser.APPROVER_ROLES && it.active } }
    val activeCount = remember(users) { users.count { it.active } }
    val userById = remember(users) { users.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 420.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(label = str(StrKey.totalUsers), value = "${users.size}", modifier = Modifier.weight(1f).fillMaxHeight())
                        StatCard(label = str(StrKey.ownerRole), value = "$ownerCount", modifier = Modifier.weight(1f).fillMaxHeight())
                        StatCard(label = str(StrKey.active), value = "$activeCount", highlightColor = semantic.success, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatCard(label = str(StrKey.totalUsers), value = "${users.size}", modifier = Modifier.weight(1f).fillMaxHeight())
                            StatCard(label = str(StrKey.ownerRole), value = "$ownerCount", modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                        StatCard(
                            label = str(StrKey.active),
                            value = "$activeCount",
                            highlightColor = semantic.success,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(str(StrKey.accessSearch)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("access_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = filterMode == "all", onClick = { filterMode = "all" }, label = { Text(str(StrKey.allUsers)) })
                FilterChip(selected = filterMode == "admin", onClick = { filterMode = "admin" }, label = { Text(str(StrKey.ownerRole)) })
                FilterChip(selected = filterMode == "salesman", onClick = { filterMode = "salesman" }, label = { Text(str(StrKey.salesmanRole)) })
                FilterChip(selected = filterMode == "inactive", onClick = { filterMode = "inactive" }, label = { Text(str(StrKey.inactive)) })
            }

            if (filtered.isEmpty()) {
                EmptyStateBanner(message = str(StrKey.noData))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filtered.forEach { u ->
                        val isSelf = u.id == currentUser.id
                        Card(
                            shape = FirozaCardShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = u.fullName + if (isSelf) " (${str(StrKey.currentUser)})" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = listOfNotNull(u.email, u.phone).joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusPill(
                                            text = userRoleDisplayLabel(u.role),
                                            containerColor = if (u.role in CurrentUser.SUPER_OR_OWNER_ROLES) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else if (u.role in CurrentUser.APPROVER_ROLES) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            contentColor = if (u.role in CurrentUser.SUPER_OR_OWNER_ROLES) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else if (u.role in CurrentUser.APPROVER_ROLES) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        StatusPill(
                                            text = if (u.active) str(StrKey.active) else str(StrKey.inactive),
                                            containerColor = if (u.active) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                            contentColor = if (u.active) semantic.success else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                val permSummary = if (u.role in CurrentUser.APPROVER_ROLES) {
                                    "${str(StrKey.allData)} (${userRoleDisplayLabel(u.role)})"
                                } else {
                                    listOfNotNull(
                                        if (u.permSales) str(StrKey.sales) else null,
                                        if (u.permReturns) str(StrKey.returnGoods) else null,
                                        if (u.permRetailerManage) str(StrKey.retailers) else null,
                                        if (u.permCollectPayment) str(StrKey.collectPayment) else null
                                    ).joinToString(" • ").ifBlank { str(StrKey.inactive) }
                                }
                                Text(
                                    text = "${str(StrKey.permissions)}: $permSummary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FirozaResponsivePair(
                                    minTwoColumnWidth = 280.dp,
                                    spacing = 8.dp,
                                    first = { mod ->
                                        OutlinedButton(
                                            onClick = { editTarget = u },
                                            enabled = !busy,
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = mod.heightIn(min = 48.dp).testTag("manage_access_btn_${u.id}")
                                        ) {
                                            Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = str(StrKey.manageAccess),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    second = { mod ->
                                        OutlinedButton(
                                            onClick = { resetTarget = u },
                                            enabled = !busy,
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = mod.heightIn(min = 48.dp).testTag("reset_pwd_btn_${u.id}")
                                        ) {
                                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = str(StrKey.resetPassword),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            FirozaSectionCard(title = str(StrKey.accessHistory)) {
                if (accessHistory.isEmpty()) {
                    EmptyStateBanner(message = str(StrKey.noData))
                } else {
                    val filteredHistory = remember(accessHistory, historyQuery, userById) {
                        val q = historyQuery.trim().lowercase()
                        if (q.isEmpty()) accessHistory
                        else accessHistory.filter { h ->
                            val targetName = userById[h.entityId]?.fullName?.lowercase() ?: ""
                            val actorName = userById[h.actor]?.fullName?.lowercase() ?: ""
                            targetName.contains(q) || actorName.contains(q) || (h.reason?.lowercase()?.contains(q) == true)
                        }
                    }
                    if (accessHistory.size > 6) {
                        OutlinedTextField(
                            value = historyQuery,
                            onValueChange = { historyQuery = it },
                            placeholder = { Text(str(StrKey.searchAuditLogs)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                    }
                    if (filteredHistory.isEmpty()) {
                        EmptyStateBanner(message = str(StrKey.noData))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            filteredHistory.take(historyVisibleCount).forEachIndexed { idx, h ->
                                if (idx > 0) HorizontalDivider()
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(
                                        text = "${userById[h.entityId]?.fullName ?: h.entityId ?: "-"} · ${h.reason ?: ""}",
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${Formatters.formatDateTime(h.createdAt)} • ${userById[h.actor]?.fullName ?: h.actor}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (historyVisibleCount < filteredHistory.size) {
                                OutlinedButton(
                                    onClick = { historyVisibleCount += 20 },
                                    shape = FirozaButtonShape,
                                    modifier = Modifier.fillMaxWidth().testTag("access_history_show_more_btn")
                                ) {
                                    Text("${str(StrKey.showMore)} (${filteredHistory.size - historyVisibleCount})")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    editTarget?.let { target ->
        val isSelf = target.id == currentUser.id
        var role by remember(target.id) { mutableStateOf(target.role) }
        var active by remember(target.id) { mutableStateOf(target.active) }
        var pSales by remember(target.id) { mutableStateOf(target.permSales) }
        var pReturns by remember(target.id) { mutableStateOf(target.permReturns) }
        var pRet by remember(target.id) { mutableStateOf(target.permRetailerManage) }
        var pPay by remember(target.id) { mutableStateOf(target.permCollectPayment) }
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        FirozaFormDialog(
            title = str(StrKey.manageAccess),
            subtitle = target.fullName,
            onDismissRequest = { editTarget = null },
            actions = {
                TextButton(onClick = { editTarget = null }, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
                Button(
                    shape = FirozaButtonShape,
                    onClick = {
                        if (reason.trim().length < 3) {
                            err = "Reason must be at least 3 characters"
                            return@Button
                        }
                        onManageUserAccess(
                            target.id,
                            role,
                            active,
                            ActionPermissions(pSales, pReturns, pRet, pPay),
                            reason.trim()
                        )
                        editTarget = null
                    },
                    modifier = Modifier.testTag("access_confirm_btn")
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        ) {
            Text(str(StrKey.accessConfirm), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isSelf) {
                Text(str(StrKey.selfProtected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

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
                            .clickable(enabled = !isSelf) { role = roleCode }
                            .padding(end = 8.dp)
                            .testTag("access_role_$roleCode")
                    ) {
                        RadioButton(selected = role == roleCode, onClick = { role = roleCode }, enabled = !isSelf)
                        Text(userRoleDisplayLabel(roleCode), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !isSelf) { active = !active }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(str(StrKey.active), fontWeight = FontWeight.Medium)
                Switch(checked = active, onCheckedChange = { active = it }, enabled = !isSelf)
            }

            if (role == "salesman") {
                HorizontalDivider()
                Text(str(StrKey.permissions), fontWeight = FontWeight.SemiBold)
                PermissionToggleRow(str(StrKey.sales), pSales) { pSales = it }
                PermissionToggleRow(str(StrKey.returnGoods), pReturns) { pReturns = it }
                PermissionToggleRow(str(StrKey.retailers), pRet) { pRet = it }
                PermissionToggleRow(str(StrKey.collectPayment), pPay) { pPay = it }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; err = null },
                label = { Text(str(StrKey.reason)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("access_reason_input")
            )

            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    resetTarget?.let { target ->
        var newPwd by remember(target.id) { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        FirozaFormDialog(
            title = str(StrKey.resetPassword),
            subtitle = "${target.fullName} (${target.email})",
            onDismissRequest = { resetTarget = null },
            actions = {
                TextButton(onClick = { resetTarget = null }, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
                Button(
                    shape = FirozaButtonShape,
                    onClick = {
                        if (newPwd.length < 12) {
                            err = "Password must be at least 12 characters"
                            return@Button
                        }
                        if (reason.trim().length < 3) {
                            err = "Reason must be at least 3 characters"
                            return@Button
                        }
                        onResetUserPassword(target.id, newPwd, reason.trim())
                        resetTarget = null
                    },
                    modifier = Modifier.testTag("confirm_user_pwd_reset_btn")
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        ) {
            OutlinedTextField(
                value = newPwd,
                onValueChange = { newPwd = it; err = null },
                label = { Text(str(StrKey.newPassword)) },
                supportingText = { Text(str(StrKey.passwordGuidance)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("user_pwd_reset_input")
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; err = null },
                label = { Text(str(StrKey.reason)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("user_pwd_reset_reason_input")
            )
            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}


