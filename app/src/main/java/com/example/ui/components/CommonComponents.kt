package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.UserEntity
import com.example.domain.BusinessInfo
import com.example.domain.RecordUpdateValues
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.theme.LocalSemanticColors

val FirozaFieldShape = RoundedCornerShape(12.dp)
val FirozaButtonShape = RoundedCornerShape(12.dp)
val FirozaCardShape = RoundedCornerShape(16.dp)

@Composable
fun firozaFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.78f),
    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
)

@Composable
fun FirozaResponsivePair(
    modifier: Modifier = Modifier,
    minTwoColumnWidth: Dp = 320.dp,
    spacing: Dp = 10.dp,
    firstWeight: Float = 1f,
    secondWeight: Float = 1f,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= minTwoColumnWidth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.Top
            ) {
                first(Modifier.weight(firstWeight))
                second(Modifier.weight(secondWeight))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun FirozaFormDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    maxWidth: Dp = 540.dp,
    scrollableBody: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = maxWidth)
                .heightIn(max = 680.dp)
                .imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    headerTrailing?.invoke()
                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = str(StrKey.cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                val bodyMod = if (scrollableBody) {
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                } else {
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                }

                Column(
                    modifier = bodyMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtext: String? = null,
    highlightColor: Color? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val accent = highlightColor ?: MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    var measuredWidthPx by remember { mutableIntStateOf(0) }
    val compact = measuredWidthPx in 1 until with(density) { 165.dp.roundToPx() }

    Card(
        modifier = modifier
            .onSizeChanged { measuredWidthPx = it.width }
            .let { m -> if (onClick != null) m.clip(FirozaCardShape).clickable(onClick = onClick) else m },
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = accent.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.padding(6.dp).size(16.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = highlightColor ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtext.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

data class FirozaTabItem(
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

@Composable
fun FirozaResponsiveTabBar(
    tabs: List<FirozaTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minSingleRowWidthPerTab: Dp = 152.dp
) {
    if (tabs.isEmpty()) return
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val innerWidth = (maxWidth - 10.dp).coerceAtLeast(180.dp)
        val maxLabelLen = tabs.maxOfOrNull { it.label.length } ?: 8
        val minTileWidthForTwoCols = when {
            maxLabelLen >= 22 -> 158.dp
            maxLabelLen >= 16 -> 140.dp
            else -> 124.dp
        } * fontScale
        val scaledSingleRowPerTab = minSingleRowWidthPerTab * fontScale
        val columns = when {
            tabs.size == 1 -> 1
            innerWidth >= (scaledSingleRowPerTab * tabs.size) -> tabs.size
            innerWidth >= (minTileWidthForTwoCols * 2 + 6.dp) -> 2
            else -> 1
        }
        val tileWidth = (innerWidth - (6.dp * (columns - 1))) / columns
        val stackIconOnTop = tileWidth < (165.dp * fontScale)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val indexedTabs = tabs.mapIndexed { idx, item -> idx to item }
                indexedTabs.chunked(columns).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { (idx, item) ->
                            val selected = idx == selectedIndex
                            val containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                            val contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            val border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            }

                            Surface(
                                onClick = { onSelect(idx) },
                                shape = RoundedCornerShape(12.dp),
                                color = containerColor,
                                contentColor = contentColor,
                                border = border,
                                tonalElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .let { m -> if (item.testTag != null) m.testTag(item.testTag) else m }
                            ) {
                                if (stackIconOnTop && item.icon != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 12.5.sp,
                                                lineHeight = 17.sp
                                            ),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = contentColor,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (item.icon != null) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            ),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = contentColor,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.24f)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 18.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirozaSectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    collapsible: Boolean = false,
    initialExpanded: Boolean = true,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    toggleTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var internalExpanded by rememberSaveable(title ?: "section") { mutableStateOf(initialExpanded) }
    val isExpanded = if (!collapsible) true else (expandedOverride ?: internalExpanded)
    val toggleExpanded: () -> Unit = {
        val next = !isExpanded
        internalExpanded = next
        onExpandedChange?.invoke(next)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || headerAction != null || collapsible) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val wideHeader = maxWidth >= 460.dp
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val headerRowModifier = if (collapsible) {
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { toggleExpanded() }
                                .minimumInteractiveComponentSize()
                        } else {
                            Modifier.fillMaxWidth()
                        }
                        Row(
                            modifier = headerRowModifier,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                if (title != null) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (!subtitle.isNullOrBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (wideHeader && headerAction != null) {
                                    headerAction()
                                }
                                if (collapsible) {
                                    val chevronMod = Modifier
                                        .size(48.dp)
                                        .let { m -> if (toggleTestTag != null) m.testTag(toggleTestTag) else m }
                                    IconButton(
                                        onClick = toggleExpanded,
                                        modifier = chevronMod
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                        if (!wideHeader && headerAction != null && isExpanded) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                headerAction()
                            }
                        }
                    }
                }
            }

            if (collapsible) {
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (title != null || headerAction != null) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Spacer(Modifier.height(10.dp))
                        }
                        content()
                    }
                }
            } else {
                if (title != null || headerAction != null) {
                    Spacer(Modifier.height(12.dp))
                }
                content()
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun EmptyStateBanner(
    message: String,
    icon: ImageVector = Icons.Default.Inventory2,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun RecordActionsInline(
    canEdit: Boolean,
    canDelete: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    tagPrefix: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (canEdit) {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.testTag("${tagPrefix}_edit_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = str(StrKey.edit),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (canDelete) {
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("${tagPrefix}_delete_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = str(StrKey.remove),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

enum class RecordEditKind {
    PRODUCT, RETAILER, PROFILE, AMOUNT_NOTE, EXPENSE
}

@Composable
fun RecordActionDialog(
    isDelete: Boolean,
    editKind: RecordEditKind?,
    initialTitle: String,
    initialField1: String = "",
    initialField2: String = "",
    initialField3: String = "",
    initialExtra1: String = "",
    initialExtra2: String = "",
    initialExtra3: String = "",
    initialSalesmanId: String = "",
    salesmen: List<UserEntity> = emptyList(),
    canEditTerms: Boolean = true,
    onDismiss: () -> Unit,
    onConfirmEdit: (RecordUpdateValues, String) -> Unit,
    onConfirmDelete: (String) -> Unit
) {
    var field1 by remember { mutableStateOf(initialField1) }
    var field2 by remember { mutableStateOf(initialField2) }
    var field3 by remember { mutableStateOf(initialField3) }
    var extra1 by remember { mutableStateOf(initialExtra1) }
    var extra2 by remember { mutableStateOf(initialExtra2) }
    var extra3 by remember { mutableStateOf(initialExtra3) }
    var selectedSalesmanId by remember { mutableStateOf(initialSalesmanId) }

    var prodBrand by remember {
        mutableStateOf(
            if (editKind == RecordEditKind.PRODUCT) CatalogPresets.extractBrandFromName(initialField1) ?: ""
            else ""
        )
    }
    var prodModelName by remember {
        mutableStateOf(
            if (editKind == RecordEditKind.PRODUCT) CatalogPresets.stripBrandPrefix(initialField1)
            else initialField1
        )
    }
    val parsedSpec = remember(initialField2, editKind) {
        if (editKind == RecordEditKind.PRODUCT) CatalogPresets.parseVariantSpec(initialField2)
        else Triple("", "", "")
    }
    var prodRamRom by remember { mutableStateOf(parsedSpec.first) }
    var prodColor by remember { mutableStateOf(parsedSpec.second) }
    var prodExtraSpec by remember { mutableStateOf(parsedSpec.third) }

    var reason by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    FirozaFormDialog(
        title = if (isDelete) "${str(StrKey.remove)}: $initialTitle" else "${str(StrKey.edit)}: $initialTitle",
        onDismissRequest = onDismiss,
        headerTrailing = if (isDelete) {
            {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else null,
        actions = {
            TextButton(onClick = onDismiss) {
                Text(str(StrKey.cancel))
            }
            Spacer(Modifier.width(8.dp))
            Button(
                colors = if (isDelete) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else ButtonDefaults.buttonColors(),
                shape = FirozaButtonShape,
                modifier = Modifier.testTag("record_action_confirm_btn"),
                onClick = {
                    val cleanReason = reason.trim()
                    if (cleanReason.length < 3) {
                        localError = "Reason must be at least 3 characters"
                        return@Button
                    }
                    if (isDelete) {
                        onConfirmDelete(cleanReason)
                    } else {
                        val values: RecordUpdateValues? = when (editKind) {
                            RecordEditKind.PRODUCT -> {
                                val price = field3.toDoubleOrNull()
                                val composedName = CatalogPresets.composeProductName(prodBrand, prodModelName)
                                val composedModel = CatalogPresets.buildVariantSpec(prodRamRom, prodColor, prodExtraSpec)
                                if (composedName.isBlank() || price == null || price < 0) {
                                    localError = "Valid name & price required"
                                    null
                                } else RecordUpdateValues.ProductValues(composedName, composedModel, price)
                            }
                            RecordEditKind.RETAILER -> {
                                val creditLim = extra1.trim().toDoubleOrNull()?.coerceAtLeast(0.0)
                                val discPct = extra2.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0)
                                val dueDays = extra3.trim().toIntOrNull()?.coerceIn(1, 365)
                                if (field1.isBlank()) {
                                    localError = "Name required"
                                    null
                                } else RecordUpdateValues.RetailerValues(
                                    name = field1,
                                    phone = field2.ifBlank { null },
                                    address = field3.ifBlank { null },
                                    salesmanId = selectedSalesmanId.ifBlank { null },
                                    creditLimit = creditLim,
                                    defaultDiscountPercent = discPct,
                                    paymentDueDays = dueDays
                                )
                            }
                            RecordEditKind.PROFILE -> {
                                val targetAmt = extra1.trim().toDoubleOrNull()?.coerceAtLeast(0.0)
                                val commPct = extra2.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0)
                                if (field1.isBlank()) {
                                    localError = "Full name required"
                                    null
                                } else RecordUpdateValues.ProfileValues(
                                    fullName = field1,
                                    phone = field2.ifBlank { null },
                                    monthlyTarget = targetAmt,
                                    commissionRate = commPct
                                )
                            }
                            RecordEditKind.AMOUNT_NOTE -> {
                                val amt = field1.toDoubleOrNull()
                                if (amt == null || amt <= 0) {
                                    localError = "Positive amount required"
                                    null
                                } else RecordUpdateValues.AmountNoteValues(amt, field2.ifBlank { null })
                            }
                            RecordEditKind.EXPENSE -> {
                                val amt = field2.toDoubleOrNull()
                                if (field1.isBlank() || amt == null || amt <= 0) {
                                    localError = "Title and positive amount required"
                                    null
                                } else RecordUpdateValues.ExpenseValues(
                                    category = extra1.ifBlank { "other" },
                                    title = field1.trim(),
                                    amount = amt,
                                    salesmanId = selectedSalesmanId.ifBlank { null },
                                    spentOn = extra2.trim(),
                                    note = field3.ifBlank { null }
                                )
                            }
                            null -> null
                        }
                        if (values != null) {
                            onConfirmEdit(values, cleanReason)
                        }
                    }
                }
            ) {
                Text(if (isDelete) str(StrKey.remove) else str(StrKey.save))
            }
        }
    ) {
        if (isDelete) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                shape = FirozaFieldShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Text(
                    text = str(StrKey.deleteWarning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            when (editKind) {
                RecordEditKind.PRODUCT -> {
                    FirozaComboDropdown(
                        value = prodBrand,
                        onValueChange = { prodBrand = it },
                        label = str(StrKey.brand),
                        options = CatalogPresets.DEFAULT_MOBILE_BRANDS,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = prodModelName,
                        onValueChange = { prodModelName = it },
                        label = { Text(str(StrKey.modelName)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FirozaResponsivePair(
                        minTwoColumnWidth = 340.dp,
                        first = { mod ->
                            FirozaComboDropdown(
                                value = prodRamRom,
                                onValueChange = { prodRamRom = it },
                                label = str(StrKey.ramStorage),
                                options = CatalogPresets.RAM_ROM_OPTIONS,
                                modifier = mod
                            )
                        },
                        second = { mod ->
                            ColorVariationDropdown(
                                value = prodColor,
                                onValueChange = { prodColor = it },
                                modifier = mod
                            )
                        }
                    )
                    if (prodExtraSpec.isNotBlank()) {
                        OutlinedTextField(
                            value = prodExtraSpec,
                            onValueChange = { prodExtraSpec = it },
                            label = { Text(str(StrKey.model)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = field3,
                        onValueChange = { field3 = it },
                        label = { Text(str(StrKey.sellingPrice)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                RecordEditKind.RETAILER -> {
                    OutlinedTextField(
                        value = field1,
                        onValueChange = { field1 = it },
                        label = { Text(str(StrKey.labelName)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = field2,
                        onValueChange = { field2 = it },
                        label = { Text(str(StrKey.phone)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = field3,
                        onValueChange = { field3 = it },
                        label = { Text(str(StrKey.address)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (salesmen.isNotEmpty()) {
                        val selectedSm = salesmen.find { it.id == selectedSalesmanId }
                        FirozaEntityDropdown(
                            label = str(StrKey.reassignSalesman),
                            selectedText = selectedSm?.fullName ?: "",
                            items = salesmen,
                            itemLabel = { it.fullName },
                            itemSubLabel = { it.phone },
                            isSelected = { it.id == selectedSalesmanId },
                            leadingIcon = Icons.Default.Person,
                            onSelect = { selectedSalesmanId = it.id },
                            modifier = Modifier.fillMaxWidth().testTag("retailer_edit_salesman_dropdown")
                        )
                    }
                    if (canEditTerms) {
                        OutlinedTextField(
                            value = extra1,
                            onValueChange = { extra1 = it },
                            label = { Text(str(StrKey.creditLimit)) },
                            supportingText = { Text(str(StrKey.creditLimitHint)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("retailer_edit_credit_limit_input")
                        )
                        FirozaResponsivePair(
                            minTwoColumnWidth = 260.dp,
                            spacing = 8.dp,
                            first = { mod ->
                                OutlinedTextField(
                                    value = extra2,
                                    onValueChange = { extra2 = it },
                                    label = { Text(str(StrKey.discountPercent)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = mod.testTag("retailer_edit_discount_input")
                                )
                            },
                            second = { mod ->
                                OutlinedTextField(
                                    value = extra3,
                                    onValueChange = { extra3 = it.filter(Char::isDigit) },
                                    label = { Text(str(StrKey.paymentDueDays)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = mod.testTag("retailer_edit_due_days_input")
                                )
                            }
                        )
                    }
                }
                RecordEditKind.PROFILE -> {
                    OutlinedTextField(
                        value = field1,
                        onValueChange = { field1 = it },
                        label = { Text(str(StrKey.fullName)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = field2,
                        onValueChange = { field2 = it },
                        label = { Text(str(StrKey.phone)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FirozaResponsivePair(
                        minTwoColumnWidth = 280.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            OutlinedTextField(
                                value = extra1,
                                onValueChange = { extra1 = it },
                                label = { Text(str(StrKey.monthlyTarget)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = mod.testTag("profile_edit_target_input")
                            )
                        },
                        second = { mod ->
                            OutlinedTextField(
                                value = extra2,
                                onValueChange = { extra2 = it },
                                label = { Text(str(StrKey.commissionRate)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = mod.testTag("profile_edit_commission_input")
                            )
                        }
                    )
                }
                RecordEditKind.AMOUNT_NOTE -> {
                    OutlinedTextField(
                        value = field1,
                        onValueChange = { field1 = it },
                        label = { Text(str(StrKey.amount)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = field2,
                        onValueChange = { field2 = it },
                        label = { Text(str(StrKey.note)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                RecordEditKind.EXPENSE -> {
                    val cats = listOf("rent", "salary", "transport", "utility", "marketing", "other")
                    FirozaComboDropdown(
                        value = extra1,
                        onValueChange = { extra1 = it },
                        label = str(StrKey.expenseCategory),
                        options = cats,
                        leadingIcon = Icons.Default.Category,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = field1,
                        onValueChange = { field1 = it },
                        label = { Text(str(StrKey.expenseTitle)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FirozaResponsivePair(
                        minTwoColumnWidth = 280.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            OutlinedTextField(
                                value = field2,
                                onValueChange = { field2 = it },
                                label = { Text(str(StrKey.amount)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = mod
                            )
                        },
                        second = { mod ->
                            DateInputField(
                                value = extra2,
                                onValueChange = { extra2 = it },
                                label = str(StrKey.date),
                                allowClear = false,
                                modifier = mod
                            )
                        }
                    )
                    OutlinedTextField(
                        value = field3,
                        onValueChange = { field3 = it },
                        label = { Text(str(StrKey.note)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                null -> {}
            }
        }
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it; localError = null },
            label = { Text(str(StrKey.reason)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("record_action_reason_input")
        )
        if (localError != null) {
            Text(
                text = localError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
fun BusinessInfoDialog(
    initial: BusinessInfo,
    onDismiss: () -> Unit,
    onSave: (BusinessInfo) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var address by remember { mutableStateOf(initial.address) }
    var phone by remember { mutableStateOf(initial.phone) }

    FirozaFormDialog(
        title = str(StrKey.businessInfo),
        onDismissRequest = onDismiss,
        actions = {
            OutlinedButton(onClick = onDismiss, shape = FirozaButtonShape) {
                Text(str(StrKey.cancel))
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    onSave(
                        BusinessInfo(
                            name = name.trim().ifBlank { BusinessInfo.DEFAULT.name },
                            address = address.trim().ifBlank { BusinessInfo.DEFAULT.address },
                            phone = phone.trim().ifBlank { BusinessInfo.DEFAULT.phone }
                        )
                    )
                },
                shape = FirozaButtonShape,
                modifier = Modifier.testTag("business_info_save_btn")
            ) {
                Text(str(StrKey.save))
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(str(StrKey.labelName)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(str(StrKey.address)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(str(StrKey.phone)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun PermissionDisabledBanner(
    message: String = str(StrKey.permissionDisabledBanner),
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    Surface(
        color = semantic.warningContainer,
        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.7f)),
        shape = FirozaFieldShape,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = null,
                tint = semantic.warning
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    allowClear: Boolean = true
) {
    var openPicker by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = { Text("YYYY-MM-DD", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        shape = FirozaFieldShape,
        colors = firozaFieldColors(),
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                if (allowClear && value.isNotEmpty()) {
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = str(StrKey.clear),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { openPicker = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = str(StrKey.date),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        modifier = modifier
    )

    if (openPicker) {
        val initialMillis = remember(value) {
            runCatching {
                if (value.isBlank()) null
                else java.time.LocalDate.parse(value.trim())
                    .atStartOfDay(java.time.ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { openPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = state.selectedDateMillis
                        if (ms != null) {
                            val localDate = java.time.Instant.ofEpochMilli(ms)
                                .atZone(java.time.ZoneOffset.UTC)
                                .toLocalDate()
                            onValueChange(localDate.toString())
                        }
                        openPicker = false
                    }
                ) { Text(str(StrKey.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { openPicker = false }) { Text(str(StrKey.cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}



@Composable
fun userRoleDisplayLabel(role: String): String = when (role) {
    "admin" -> str(StrKey.ownerRole)
    "super_admin" -> str(StrKey.superAdminRole)
    "dealer_admin" -> str(StrKey.dealerAdminRole)
    "dealer_manager" -> str(StrKey.dealerManagerRole)
    else -> str(StrKey.salesmanRole)
}

@Composable
fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun FirozaCollapsibleSection(
    title: String,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = true,
    subtitle: String? = null,
    badge: (@Composable () -> Unit)? = null,
    toggleTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initialExpanded) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .minimumInteractiveComponentSize()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        badge?.invoke()
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .size(48.dp)
                        .let { m -> if (toggleTestTag != null) m.testTag(toggleTestTag) else m }
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Spacer(Modifier.height(10.dp))
                    content()
                }
            }
        }
    }
}

