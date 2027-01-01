package com.fieldpunch.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.data.ThemeMode
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.JetBrainsMonoFontFamily
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import kotlinx.coroutines.launch
import java.io.File

const val PRIVACY_POLICY_ASSET = "PRIVACY.md"
const val PRIVACY_POLICY_ONLINE_URL = "https://github.com/MudassarMemon/fieldpunch/blob/main/PRIVACY.md"

data class BundledFontLicense(
    val fontName: String,
    val attribution: String,
    val licenseName: String,
    val assetPath: String,
)

val BUNDLED_FONT_LICENSES: List<BundledFontLicense> = listOf(
    BundledFontLicense(
        fontName = "Patrick Hand",
        attribution = "Patrick Wagesreiter",
        licenseName = "SIL Open Font License 1.1",
        assetPath = "licenses/PatrickHand-OFL.txt",
    ),
    BundledFontLicense(
        fontName = "Plus Jakarta Sans",
        attribution = "Tokotype",
        licenseName = "SIL Open Font License 1.1",
        assetPath = "licenses/PlusJakartaSans-OFL.txt",
    ),
    BundledFontLicense(
        fontName = "JetBrains Mono",
        attribution = "JetBrains s.r.o.",
        licenseName = "SIL Open Font License 1.1",
        assetPath = "licenses/JetBrainsMono-OFL.txt",
    ),
)

fun loadAssetText(context: Context, assetPath: String): String? = runCatching {
    context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
}.getOrNull()

fun loadPrivacyPolicyText(context: Context): String =
    loadAssetText(context, PRIVACY_POLICY_ASSET)
        ?: "Privacy policy could not be loaded from offline app assets."

fun openPrivacyPolicyOnline(context: Context): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_ONLINE_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onImportLogo: suspend (Uri) -> String?,
    onSaveSettings: (companyName: String?, inspectorName: String?, logoPath: String?, theme: ThemeMode?) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalJobsiteColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    var companyName by remember(settings.companyName) { mutableStateOf(settings.companyName) }
    var inspectorName by remember(settings.inspectorName) { mutableStateOf(settings.inspectorName) }
    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = onImportLogo(uri)
                if (path != null) {
                    onSaveSettings(null, null, path, null)
                    snackbarHostState.showSnackbar("Company logo updated")
                }
            }
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = { Text(stringResource(R.string.title_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Appearance Card
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    Text(
                        "Switch between dark mode and light mode for indoor or outdoor jobsite visibility.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = settings.theme == ThemeMode.LIGHT,
                            onClick = { onSaveSettings(null, null, null, ThemeMode.LIGHT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = SafetyOrange.copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else Color(0xFFC2410C),
                                activeBorderColor = SafetyOrange,
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                            modifier = Modifier.testTag("theme_light_button"),
                        ) {
                            Text("Light")
                        }
                        SegmentedButton(
                            selected = settings.theme == ThemeMode.DARK,
                            onClick = { onSaveSettings(null, null, null, ThemeMode.DARK) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = SafetyOrange.copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else Color(0xFFC2410C),
                                activeBorderColor = SafetyOrange,
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                            modifier = Modifier.testTag("theme_dark_button"),
                        ) {
                            Text("Dark")
                        }
                    }
                }
            }

            // Branding Card
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Branding & Reports", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    Text(
                        "These defaults appear on exported PDF headers and history entries. Everything stays on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    JobsiteInput(
                        label = "Company name",
                        value = companyName,
                        onValueChange = { companyName = it },
                        placeholder = "e.g. Northline General Contractors",
                    )
                    JobsiteInput(
                        label = "Inspector / PM name",
                        value = inspectorName,
                        onValueChange = { inspectorName = it },
                        placeholder = "e.g. Alex Rivera",
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("Company logo", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    val logoFile = if (settings.logoPath.isNotBlank()) File(settings.logoPath) else null
                    if (logoFile != null && logoFile.exists()) {
                        AsyncImage(
                            model = logoFile,
                            contentDescription = "Company logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.input)
                                .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                                .padding(6.dp),
                        )
                    } else {
                        Text("No logo selected", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JobsiteOutlinedButton(
                            text = "Choose logo",
                            enabled = !isSaving,
                            onClick = {
                                logoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                        if (settings.logoPath.isNotBlank()) {
                            JobsiteOutlinedButton(
                                text = "Remove",
                                enabled = !isSaving,
                                onClick = {
                                    onSaveSettings(null, null, "", null)
                                    scope.launch { snackbarHostState.showSnackbar("Logo removed") }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    JobsitePrimaryButton(
                        text = if (isSaving) "Saving…" else "Save branding",
                        enabled = !isSaving,
                        leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            onSaveSettings(companyName.trim(), inspectorName.trim(), null, null)
                            scope.launch { snackbarHostState.showSnackbar("Branding settings saved") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_branding_button"),
                    )
                }
            }

            // Data, Privacy & Legal Card
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Data & Privacy", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)

                    // Uninstall data warning
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SafetyOrange.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                        border = BorderStroke(1.dp, SafetyOrange.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("uninstall_warning_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = SafetyOrange,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Uninstalling deletes all your data",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onCanvas,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Everything is stored only on this device. Uninstalling FieldPunch permanently deletes all projects, photos, and settings — export any PDF or CSV reports you want to keep first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.7f))

                    // Privacy Policy row
                    SettingsActionRow(
                        icon = Icons.Default.Policy,
                        title = "Privacy policy",
                        subtitle = "Read offline privacy policy or view online",
                        onClick = { showPrivacyPolicy = true },
                        modifier = Modifier.testTag("privacy_policy_button"),
                    )

                    HorizontalDivider(color = colors.hairline.copy(alpha = 0.7f))

                    // Open-source Licenses row
                    SettingsActionRow(
                        icon = Icons.Default.Description,
                        title = "Open-source licenses",
                        subtitle = "Bundled font licenses (Patrick Hand, Plus Jakarta Sans, JetBrains Mono)",
                        onClick = { showLicenses = true },
                        modifier = Modifier.testTag("open_source_licenses_button"),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicy = false },
            onOpenOnlineFailed = {
                scope.launch {
                    snackbarHostState.showSnackbar("No browser app found to open the privacy policy link.")
                }
            },
        )
    }

    if (showLicenses) {
        OpenSourceLicensesDialog(
            onDismiss = { showLicenses = false },
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalJobsiteColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SafetyOrange,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.onCanvas)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = colors.muted,
        )
    }
}

@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
    onOpenOnlineFailed: () -> Unit = {},
) {
    val context = LocalContext.current
    val colors = LocalJobsiteColors.current
    val policyText = remember(context) { loadPrivacyPolicyText(context) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.card,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onCanvas,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onCanvas)
                    }
                }
                HorizontalDivider(color = colors.hairline)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = policyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onCanvas,
                        modifier = Modifier.testTag("privacy_policy_text"),
                    )
                }
                HorizontalDivider(color = colors.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JobsiteOutlinedButton(
                        text = "Open online",
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onClick = {
                            if (!openPrivacyPolicyOnline(context)) {
                                onOpenOnlineFailed()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("privacy_open_online_button"),
                    )
                    JobsitePrimaryButton(
                        text = "Close",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun OpenSourceLicensesDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalJobsiteColors.current
    var selectedLicense by remember { mutableStateOf<BundledFontLicense?>(null) }

    Dialog(
        onDismissRequest = {
            if (selectedLicense != null) selectedLicense = null else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.card,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                val active = selectedLicense
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (active != null) {
                        IconButton(onClick = { selectedLicense = null }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.nav_back),
                                tint = colors.onCanvas,
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    } else {
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = active?.fontName ?: "Open-source licenses",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onCanvas,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onCanvas)
                    }
                }
                HorizontalDivider(color = colors.hairline)

                if (active == null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "FieldPunch bundles the following open-source font families locally inside the app:",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                        BUNDLED_FONT_LICENSES.forEach { license ->
                            Surface(
                                onClick = { selectedLicense = license },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.input,
                                border = BorderStroke(1.dp, colors.hairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("license_row_${license.fontName.lowercase().replace(" ", "_")}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = license.fontName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.onCanvas,
                                        )
                                        Text(
                                            text = "${license.attribution} · ${license.licenseName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.muted,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.muted,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val licenseText = remember(active.assetPath) {
                        loadAssetText(context, active.assetPath)
                            ?: "License text could not be loaded."
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    ) {
                        Text(
                            text = licenseText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = colors.onCanvas,
                            modifier = Modifier.testTag("license_detail_text"),
                        )
                    }
                }

                HorizontalDivider(color = colors.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (active != null) {
                        TextButton(onClick = { selectedLicense = null }) {
                            Text("All licenses", color = SafetyOrange)
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = colors.onCanvas)
                    }
                }
            }
        }
    }
}
