package com.fieldpunch.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.projectAvatarColor
import com.fieldpunch.app.data.projectAvatarLetter
import com.fieldpunch.app.ui.theme.JetBrainsMonoFontFamily
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.PatrickHandFontFamily
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun FieldPunchLogo(modifier: Modifier = Modifier, size: Dp = 34.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(9.dp))
            .background(SafetyOrange),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = this.size.width / 108f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(30f * s, 28f * s),
                size = Size(48f * s, 56f * s),
                cornerRadius = CornerRadius(4f * s, 4f * s),
            )
            val terracotta = Color(0xFFC45C26)
            drawRoundRect(
                color = terracotta,
                topLeft = Offset(38f * s, 24f * s),
                size = Size(32f * s, 8f * s),
                cornerRadius = CornerRadius(2f * s, 2f * s),
            )
            drawRect(terracotta, Offset(40f * s, 44f * s), Size(28f * s, 4f * s))
            drawRect(terracotta, Offset(40f * s, 54f * s), Size(28f * s, 4f * s))
            drawRect(terracotta, Offset(40f * s, 64f * s), Size(18f * s, 4f * s))
            val checkPath = Path().apply {
                moveTo(60f * s, 70f * s)
                lineTo(66f * s, 76f * s)
                lineTo(78f * s, 62f * s)
            }
            drawPath(
                path = checkPath,
                color = Color(0xFF2F6B4F),
                style = Stroke(width = 5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun ProjectCoverThumb(
    coverPath: String,
    projectId: Long,
    projectName: String,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val colors = LocalJobsiteColors.current
    val file = if (coverPath.isNotBlank()) File(coverPath) else null
    if (file != null && file.exists()) {
        AsyncImage(
            model = file,
            contentDescription = projectName,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                .background(colors.input),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(14.dp))
                .background(projectAvatarColor(projectId, projectName)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = projectAvatarLetter(projectName),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsiteTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    dividerColor: Color? = null,
) {
    val colors = LocalJobsiteColors.current
    val resolvedContainer = containerColor ?: colors.canvas
    val resolvedContent = contentColor ?: colors.onCanvas
    val resolvedDivider = dividerColor ?: colors.hairline.copy(alpha = 0.7f)
    Column {
        TopAppBar(
            title = title,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = resolvedContainer,
                scrolledContainerColor = containerColor ?: colors.card,
                titleContentColor = resolvedContent,
                navigationIconContentColor = resolvedContent,
                actionIconContentColor = resolvedContent,
            ),
        )
        HorizontalDivider(color = resolvedDivider, thickness = 0.5.dp)
    }
}

@Composable
fun JobsitePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafetyOrangeFilled,
            contentColor = Color.White,
            disabledContainerColor = SafetyOrangeFilled.copy(alpha = 0.4f),
            disabledContentColor = Color.White.copy(alpha = 0.7f),
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun JobsiteOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    contentColor: Color? = null,
    borderColor: Color? = null,
    containerColor: Color = Color.Transparent,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val colors = LocalJobsiteColors.current
    val fg = contentColor ?: if (danger) colors.danger else colors.onCanvas
    val resolvedBorderColor = borderColor ?: if (danger) colors.danger.copy(alpha = 0.55f) else colors.hairline
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, resolvedBorderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = fg,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun JobsiteInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
) {
    val colors = LocalJobsiteColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = if (label.isNotBlank()) {
            { Text(label) }
        } else null,
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, color = colors.muted.copy(alpha = 0.7f)) }
        } else null,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.input,
            unfocusedContainerColor = colors.input,
            focusedBorderColor = SafetyOrange,
            unfocusedBorderColor = colors.hairline,
            focusedLabelColor = SafetyOrange,
            unfocusedLabelColor = colors.muted,
            focusedTextColor = colors.onCanvas,
            unfocusedTextColor = colors.onCanvas,
            cursorColor = SafetyOrange,
        ),
    )
}

@Composable
fun JobsiteFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCheckmark: Boolean = false,
) {
    val colors = LocalJobsiteColors.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = if (selected && showCheckmark) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else null,
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.input,
            labelColor = colors.muted,
            selectedContainerColor = SafetyOrange.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
            selectedLabelColor = if (colors.isDark) Color.White else Color(0xFFC2410C),
            selectedLeadingIconColor = SafetyOrange,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.hairline,
            selectedBorderColor = SafetyOrange,
        ),
        modifier = modifier,
    )
}

@Composable
fun JobsiteDateField(
    label: String,
    isoDate: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    val colors = LocalJobsiteColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.input,
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = SafetyOrange,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.muted)
                Text(
                    text = isoDate?.takeIf { it.isNotBlank() } ?: "Tap to pick a due date",
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = if (!isoDate.isNullOrBlank()) JetBrainsMonoFontFamily else null,
                    color = if (!isoDate.isNullOrBlank()) colors.onCanvas else colors.muted.copy(alpha = 0.7f),
                )
            }
            if (!isoDate.isNullOrBlank() && onClear != null) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear due date", tint = colors.muted)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsiteDatePickerDialog(
    initialIsoDate: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val initialMillis = parseIsoDateUtcMillis(initialIsoDate)
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onConfirm(formatIsoDateUtc(millis))
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text("Set date", color = SafetyOrange, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        },
        colors = DatePickerDefaults.colors(containerColor = colors.card),
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = colors.card,
                titleContentColor = colors.onCanvas,
                headlineContentColor = colors.onCanvas,
                weekdayContentColor = colors.muted,
                dayContentColor = colors.onCanvas,
                selectedDayContainerColor = SafetyOrangeFilled,
                selectedDayContentColor = Color.White,
                todayContentColor = SafetyOrange,
                todayDateBorderColor = SafetyOrange,
            ),
        )
    }
}

private fun parseIsoDateUtcMillis(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(iso)?.time
    }.getOrNull()
}

private fun formatIsoDateUtc(millis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
}

@Composable
fun StatusPill(
    status: PunchStatus,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val col = status.color()
    val colors = LocalJobsiteColors.current
    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick)
                } else Modifier
            ),
        shape = RoundedCornerShape(8.dp),
        color = col.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
        border = BorderStroke(1.dp, col.copy(alpha = 0.5f)),
    ) {
        Text(
            text = status.label,
            color = if (colors.isDark) col.copy(alpha = 1f) else col,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun PriorityPill(
    priority: PunchPriority,
    modifier: Modifier = Modifier,
) {
    val col = priority.color()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Flag,
            contentDescription = "${priority.label} priority",
            tint = col,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = priority.label,
            color = col,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun EmptyStateHintText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontFamily = PatrickHandFontFamily,
        fontSize = 20.sp,
        color = SafetyOrange,
        modifier = modifier,
    )
}

@Composable
fun RecoveredPhotosBanner(
    photoCount: Int,
    projectName: String?,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalJobsiteColors.current
    val countLabel = if (photoCount == 1) "1 unsaved photo" else "$photoCount unsaved photos"
    val subtitle = if (!projectName.isNullOrBlank()) {
        "$countLabel recovered for $projectName."
    } else {
        "$countLabel recovered from an interrupted capture."
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SafetyOrange.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, SafetyOrange.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Unsaved photos recovered",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onCanvas,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                JobsitePrimaryButton(
                    text = "Resume",
                    onClick = onResume,
                    modifier = Modifier.weight(1f),
                )
                JobsiteOutlinedButton(
                    text = "Discard",
                    onClick = onDiscard,
                    danger = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
