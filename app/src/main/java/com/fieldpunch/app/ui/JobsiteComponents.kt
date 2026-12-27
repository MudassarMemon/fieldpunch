package com.fieldpunch.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.ui.theme.JobsiteColors

@Composable
fun JobsiteScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = JobsiteColors.Canvas,
        contentColor = JobsiteColors.OnCanvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = topBar,
        bottomBar = bottomBar,
        floatingActionButton = floatingActionButton,
        snackbarHost = snackbarHost,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsiteTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = JobsiteColors.Canvas,
            scrolledContainerColor = JobsiteColors.Canvas,
            titleContentColor = JobsiteColors.OnCanvas,
            navigationIconContentColor = JobsiteColors.OnCanvas,
            actionIconContentColor = JobsiteColors.OnCanvas,
        ),
    )
}

@Composable
fun JobsiteFab(
    onClick: () -> Unit,
    contentDescription: String,
    icon: ImageVector,
) {
    FloatingActionButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        containerColor = JobsiteColors.SafetyOrange,
        contentColor = JobsiteColors.OnAccent,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

@Composable
fun JobsiteFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = JobsiteColors.Input,
            labelColor = JobsiteColors.OnCanvas,
            selectedContainerColor = JobsiteColors.SafetyOrange,
            selectedLabelColor = JobsiteColors.OnAccent,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = JobsiteColors.Hairline,
            selectedBorderColor = JobsiteColors.SafetyOrange,
        ),
    )
}

@Composable
fun JobsiteOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        singleLine = singleLine,
        minLines = minLines,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = JobsiteColors.OnCanvas,
            unfocusedTextColor = JobsiteColors.OnCanvas,
            focusedContainerColor = JobsiteColors.Input,
            unfocusedContainerColor = JobsiteColors.Input,
            disabledContainerColor = JobsiteColors.Input,
            cursorColor = JobsiteColors.SafetyOrange,
            focusedBorderColor = JobsiteColors.SafetyOrange,
            unfocusedBorderColor = JobsiteColors.Hairline,
            focusedLabelColor = JobsiteColors.SafetyOrange,
            unfocusedLabelColor = JobsiteColors.Muted,
            focusedPlaceholderColor = JobsiteColors.Muted,
            unfocusedPlaceholderColor = JobsiteColors.Muted,
        ),
    )
}

@Composable
fun JobsiteOutlinedIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, JobsiteColors.Hairline),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = JobsiteColors.OnCanvas)
    }
}

@Composable
fun JobsiteStatusPill(
    status: PunchStatus,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val color = JobsiteColors.status(status)
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.18f),
        border = BorderStroke(1.dp, color),
        contentColor = color,
    ) {
        Text(
            text = status.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
fun JobsitePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = JobsiteColors.SafetyOrange,
            contentColor = JobsiteColors.OnAccent,
            disabledContainerColor = JobsiteColors.SafetyOrange.copy(alpha = 0.38f),
            disabledContentColor = JobsiteColors.OnAccent.copy(alpha = 0.7f),
        ),
        content = content,
    )
}

@Composable
fun JobsiteOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        border = BorderStroke(1.dp, JobsiteColors.Hairline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = JobsiteColors.OnCanvas),
        content = content,
    )
}

@Composable
fun jobsiteCheckboxColors() = CheckboxDefaults.colors(
    checkedColor = JobsiteColors.SafetyOrange,
    uncheckedColor = JobsiteColors.Muted,
    checkmarkColor = JobsiteColors.OnAccent,
)

fun jobsiteCardBorder() = BorderStroke(1.dp, JobsiteColors.Hairline)

val JobsiteCardShape = RoundedCornerShape(16.dp)
val JobsiteThumbShape = RoundedCornerShape(10.dp)
