package com.paradox.orientationultra.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paradox.orientationultra.AppContainer
import com.paradox.orientationultra.BuildConfig
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.ThemeMode
import com.paradox.orientationultra.domain.model.TileBehavior
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.ui.ModeCopy
import com.paradox.orientationultra.ui.common.ChoiceDialog
import com.paradox.orientationultra.ui.common.InfoDialog
import com.paradox.orientationultra.ui.common.SectionTitle
import com.paradox.orientationultra.ui.common.SettingRow
import com.paradox.orientationultra.ui.common.SwitchRow
import com.paradox.orientationultra.ui.usage.UsageAccessDialog
import kotlinx.coroutines.launch

private enum class SettingsDialog { DEFAULT_MODE, TILE, THEME, PRIVACY, TROUBLESHOOTING, LICENSES, DELETE, USAGE }

@Composable
fun SettingsScreen(container: AppContainer, settings: UserSettings, onOpenDiagnostics: () -> Unit) {
    val perms by container.permissions.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val repo = container.settings
    val pm = container.permissions
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }

    LazyColumn(contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp)) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 20.dp))
        }

        item { SectionTitle("Behaviour", Modifier.padding(horizontal = 16.dp)) }
        item {
            SettingRow(
                title = "Default orientation",
                subtitle = "${ModeCopy.label(settings.defaultMode)} · used when nothing is locked and no rule applies",
                icon = Icons.Rounded.ScreenRotation,
                onClick = { dialog = SettingsDialog.DEFAULT_MODE },
            )
        }
        item {
            SwitchRow(
                title = "Automatic per-app rules",
                subtitle = if (perms.usageAccess) "${settings.enabledRuleCount} active" else "Needs Usage Access",
                checked = settings.automationEnabled,
                icon = Icons.Rounded.Tune,
            ) { on ->
                scope.launch { repo.setAutomation(on) }
                if (on && !perms.usageAccess) dialog = SettingsDialog.USAGE
            }
        }
        item {
            SettingRow(
                title = "Quick Settings tile tap",
                subtitle = ModeCopy.tileBehavior(settings.tileBehavior),
                icon = Icons.Rounded.ScreenRotation,
                onClick = { dialog = SettingsDialog.TILE },
            )
        }
        item {
            SwitchRow(
                title = "Restore after restart",
                subtitle = "Bring back your lock and rules after a reboot. Off: a reboot switches them off.",
                checked = settings.restoreAfterRestart,
                icon = Icons.Rounded.Refresh,
            ) { on -> scope.launch { repo.setRestoreAfterRestart(on) } }
        }

        item { SectionTitle("Permissions", Modifier.padding(horizontal = 16.dp)) }
        item {
            SettingRow(
                title = "Display over other apps",
                subtitle = if (perms.overlay) "Allowed · required for control" else "Not allowed · required for control",
                icon = Icons.Rounded.Layers,
                onClick = { pm.open(pm.overlaySettingsIntent()) },
            )
        }
        item {
            SettingRow(
                title = "Usage Access",
                subtitle = if (perms.usageAccess) "Allowed · used only for per-app rules" else "Not allowed · only needed for per-app rules",
                icon = Icons.Rounded.DataUsage,
                onClick = { dialog = SettingsDialog.USAGE },
            )
        }
        item {
            SettingRow(
                title = "Notifications",
                subtitle = if (perms.notifications) "Allowed · status and quick actions" else "Off · control still works, just without the status notification",
                icon = Icons.Rounded.Notifications,
                onClick = { pm.open(pm.notificationSettingsIntent()) },
            )
        }
        item {
            SettingRow(
                title = "Battery optimisation",
                subtitle = if (perms.batteryUnrestricted) {
                    "Unrestricted"
                } else {
                    "Optimised · if the lock or rules stop after a while (common on Samsung / Xiaomi), set this app to Unrestricted"
                },
                icon = Icons.Rounded.Bolt,
                onClick = { pm.open(pm.batterySettingsIntent()) },
            )
        }

        item { SectionTitle("Appearance", Modifier.padding(horizontal = 16.dp)) }
        item {
            SettingRow(
                title = "Theme",
                subtitle = ModeCopy.theme(settings.themeMode),
                icon = Icons.Rounded.Palette,
                onClick = { dialog = SettingsDialog.THEME },
            )
        }

        item { SectionTitle("Privacy & help", Modifier.padding(horizontal = 16.dp)) }
        item { SettingRow("Privacy policy", "Everything stays on this phone", Icons.Rounded.PrivacyTip, onClick = { dialog = SettingsDialog.PRIVACY }) }
        item { SettingRow("Troubleshooting", "When rotation doesn't change", Icons.Rounded.Help, onClick = { dialog = SettingsDialog.TROUBLESHOOTING }) }
        item { SettingRow("Diagnostics", "Device, permission and service state", Icons.Rounded.BugReport, onClick = onOpenDiagnostics) }
        item {
            SettingRow(
                "Delete all data",
                "Removes every rule and setting and turns control off",
                Icons.Rounded.Delete,
                onClick = { dialog = SettingsDialog.DELETE },
            )
        }

        item { SectionTitle("About", Modifier.padding(horizontal = 16.dp)) }
        item { SettingRow("Orientation Ultra", "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", Icons.Rounded.Info) }
        item { SettingRow("Open-source licences", null, Icons.Rounded.Description, onClick = { dialog = SettingsDialog.LICENSES }) }
    }

    when (dialog) {
        SettingsDialog.DEFAULT_MODE -> ChoiceDialog(
            title = "Default orientation",
            options = OrientationMode.entries,
            selected = settings.defaultMode,
            label = { ModeCopy.label(it) },
            description = { ModeCopy.description(it) },
            onSelect = {
                scope.launch { repo.setDefaultMode(it) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.TILE -> ChoiceDialog(
            title = "Rotate 180° tile",
            options = TileBehavior.entries,
            selected = settings.tileBehavior,
            label = { ModeCopy.tileBehavior(it) },
            description = {
                when (it) {
                    TileBehavior.FLIP_TOGGLE -> "One tap turns the screen upside down (or to the other landscape side) and holds it. Next tap releases."
                    TileBehavior.CYCLE -> "First tap holds the current orientation, second tap flips it 180°, third tap releases."
                }
            },
            onSelect = {
                scope.launch { repo.setTileBehavior(it) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.THEME -> ChoiceDialog(
            title = "Theme",
            options = ThemeMode.entries,
            selected = settings.themeMode,
            label = { ModeCopy.theme(it) },
            onSelect = {
                scope.launch { repo.setTheme(it) }
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.PRIVACY -> InfoDialog("Privacy policy", PRIVACY_TEXT) { dialog = null }
        SettingsDialog.TROUBLESHOOTING -> InfoDialog("Troubleshooting", TROUBLESHOOTING_TEXT) { dialog = null }
        SettingsDialog.LICENSES -> InfoDialog("Open-source licences", LICENSES_TEXT) { dialog = null }
        SettingsDialog.USAGE -> UsageAccessDialog(
            onOpen = {
                dialog = null
                pm.open(pm.usageAccessSettingsIntent())
            },
            onDismiss = { dialog = null },
        )
        SettingsDialog.DELETE -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete all data?") },
            text = { Text("All app rules and settings are removed and orientation control is switched off. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    scope.launch { container.orientationManager.resetAll() }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

private const val PRIVACY_TEXT = """Orientation Ultra works entirely on your phone.

What it stores (on this device only, in app storage): your orientation settings, your per-app rules (app package names and the orientation you chose), and the theme and tile preferences.

What it reads: if you switch on per-app rules and allow Usage Access, it checks about once a second, while the screen is on, which app is in front. Only the newest app name is kept in memory to pick a rule. No usage history is saved.

What it sends: nothing. The app has no internet permission, no analytics, no ads and no crash reporting.

Diagnostics are kept in memory only and disappear when the app is closed. The last foreground app is only shown there if you turn that on.

Delete everything: Settings → Delete all data, or uninstall the app."""

private const val TROUBLESHOOTING_TEXT = """Nothing happens: make sure “Display over other apps” is allowed. Without it Android gives the app no way to request an orientation.

“Ignored by the system or app”: the app on screen (often games, video players, camera, some launchers) or the device itself overrode the request. That app's own setting wins and there is nothing a normal app can do about it.

Upside down (180° portrait) doesn't work: many phones disable that rotation entirely. The app tries both ways and tells you if the phone refused.

Lock screen and some system screens keep their own orientation.

Per-app rules don't switch: allow Usage Access, keep “Automatic per-app rules” on, and make sure no manual lock is active (a lock pauses rules).

Stops after a while: set battery usage to Unrestricted for this app. Samsung: Settings → Apps → Orientation Ultra → Battery → Unrestricted, and remove it from “Sleeping apps”.

Tablets and foldables: on large screens with Android 16+, Android may ignore orientation requests for apps by design."""

private const val LICENSES_TEXT = """Orientation Ultra uses these open-source libraries, all under the Apache License 2.0:

• Android Jetpack: Core KTX, Activity, Lifecycle, Navigation, DataStore
• Jetpack Compose: UI, Material 3, Material Icons
• Kotlin standard library and kotlinx.coroutines (JetBrains)

Material Icons are © Google, Apache License 2.0.

Full text: https://www.apache.org/licenses/LICENSE-2.0"""
