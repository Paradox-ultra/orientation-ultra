package com.paradox.orientationultra.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paradox.orientationultra.AppContainer
import com.paradox.orientationultra.domain.RulesBlock
import com.paradox.orientationultra.domain.ServicePolicy
import com.paradox.orientationultra.domain.model.ApplyResult
import com.paradox.orientationultra.domain.model.ControlStatus
import com.paradox.orientationultra.domain.model.DecisionSource
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.platform.quicksettings.FlipLockTileService
import com.paradox.orientationultra.ui.ModeCopy
import com.paradox.orientationultra.ui.common.ModeIcon
import com.paradox.orientationultra.ui.common.NoticeCard
import com.paradox.orientationultra.ui.common.SectionTitle
import com.paradox.orientationultra.ui.common.StatusPill
import com.paradox.orientationultra.ui.common.SurfaceCard
import com.paradox.orientationultra.ui.common.Tone
import com.paradox.orientationultra.ui.common.resultColor
import com.paradox.orientationultra.ui.usage.UsageAccessDialog
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(container: AppContainer, settings: UserSettings, onOpenApps: () -> Unit) {
    val status by container.orientationManager.status.collectAsStateWithLifecycle()
    val perms by container.permissions.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = container.orientationManager
    var showUsageDialog by remember { mutableStateOf(false) }
    var tileMessage by remember { mutableStateOf<String?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        container.permissions.refresh()
    }
    val askNotificationsOnce = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !perms.notifications) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val ruleLabel = remember(status.decision.packageName) {
        status.decision.packageName?.let { container.installedApps.labelFor(it) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text("Orientation Ultra", style = MaterialTheme.typography.headlineMedium)
                Text("Rotation control", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (!perms.overlay) {
            item {
                NoticeCard(
                    icon = Icons.Rounded.Layers,
                    title = "Allow “Display over other apps”",
                    body = "Required for any control. Orientation Ultra places one invisible 1×1-pixel window that carries the orientation request. " +
                        "Nothing is drawn and touches pass straight through.",
                    actionLabel = "Open settings",
                    tone = Tone.Warning,
                    onAction = { container.permissions.open(container.permissions.overlaySettingsIntent()) },
                )
            }
        }

        item { StatusCard(status, settings, ruleLabel) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        askNotificationsOnce()
                        manager.flip180()
                    },
                    enabled = perms.overlay,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Rounded.ScreenRotation, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Flip 180°")
                }
                OutlinedButton(
                    onClick = {
                        if (settings.isLocked) {
                            manager.unlock()
                        } else {
                            askNotificationsOnce()
                            manager.lockCurrent()
                        }
                    },
                    enabled = perms.overlay,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                ) {
                    Icon(if (settings.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.isLocked) "Unlock" else "Lock as-is")
                }
            }
        }

        item { SectionTitle("Orientation") }
        item {
            ModeGrid(
                selected = settings.manualMode ?: OrientationMode.SYSTEM,
                enabled = perms.overlay,
                onSelect = { mode ->
                    if (mode != OrientationMode.SYSTEM) askNotificationsOnce()
                    manager.lockTo(mode)
                },
            )
        }

        item { SectionTitle("Per-app rules") }
        item {
            RulesCard(
                settings = settings,
                block = ServicePolicy.rulesBlock(settings, perms),
                onToggle = { on ->
                    scope.launch { container.settings.setAutomation(on) }
                    if (on) {
                        askNotificationsOnce()
                        if (!perms.usageAccess) showUsageDialog = true
                    }
                },
                onGrantUsage = { showUsageDialog = true },
                onOpenApps = onOpenApps,
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item { SectionTitle("Quick Settings") }
            item {
                NoticeCard(
                    icon = Icons.Rounded.ScreenRotation,
                    title = "“Rotate 180°” tile",
                    body = (tileMessage?.let { "$it\n\n" } ?: "") +
                        "Tap: ${ModeCopy.tileBehavior(settings.tileBehavior)}. Long-press opens this app.",
                    actionLabel = "Add tile to Quick Settings",
                    onAction = { FlipLockTileService.requestAdd(context) { tileMessage = it } },
                )
            }
        } else {
            item {
                NoticeCard(
                    icon = Icons.Rounded.ScreenRotation,
                    title = "“Rotate 180°” tile",
                    body = "Pull down Quick Settings, tap the edit (pencil) button and drag in “Rotate 180°”. " +
                        "Tap: ${ModeCopy.tileBehavior(settings.tileBehavior)}.",
                    actionLabel = null,
                )
            }
        }
    }

    if (showUsageDialog) {
        UsageAccessDialog(
            onOpen = {
                showUsageDialog = false
                container.permissions.open(container.permissions.usageAccessSettingsIntent())
            },
            onDismiss = { showUsageDialog = false },
        )
    }
}

@Composable
private fun StatusCard(status: ControlStatus, settings: UserSettings, ruleLabel: String?) {
    val mode = status.decision.mode
    val color = resultColor(status.result)
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModeIcon(mode, Modifier.size(44.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(ModeCopy.label(mode), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        ModeCopy.sourceLine(status, ruleLabel) + if (settings.manualFlipped && status.decision.source == DecisionSource.MANUAL) " · flipped" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            StatusPill(ModeCopy.resultShort(status.result), color)
            status.detail?.let {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    if (status.result == ApplyResult.IGNORED) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ModeGrid(selected: OrientationMode, enabled: Boolean, onSelect: (OrientationMode) -> Unit) {
    val modes = OrientationMode.entries
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        modes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { mode ->
                    ModeTile(mode, mode == selected, enabled, Modifier.weight(1f)) { onSelect(mode) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ModeTile(mode: OrientationMode, isSelected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) scheme.primary else scheme.surfaceContainerHigh,
            contentColor = if (isSelected) scheme.onPrimary else scheme.onSurface,
            disabledContainerColor = scheme.surfaceContainer,
            disabledContentColor = scheme.onSurfaceVariant,
        ),
        border = if (isSelected) null else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier
            .heightIn(min = 72.dp)
            .semantics {
                role = Role.RadioButton
                this.selected = isSelected
            },
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ModeIcon(mode, Modifier.size(24.dp), tint = if (isSelected) scheme.onPrimary else scheme.onSurface)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(ModeCopy.label(mode), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    ModeCopy.shortDescription(mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSelected) scheme.onPrimary.copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RulesCard(
    settings: UserSettings,
    block: RulesBlock?,
    onToggle: (Boolean) -> Unit,
    onGrantUsage: () -> Unit,
    onOpenApps: () -> Unit,
) {
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Automatic per-app rules", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${settings.enabledRuleCount} active rule${if (settings.enabledRuleCount == 1) "" else "s"}" +
                        if (settings.isLocked) " · paused while locked" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = settings.automationEnabled, onCheckedChange = onToggle)
        }
        when (block) {
            RulesBlock.NO_USAGE_ACCESS -> {
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DataUsage, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Rules need Usage Access to see which app is open.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
                TextButton(onClick = onGrantUsage) { Text("Grant Usage Access") }
            }
            RulesBlock.NO_RULES -> {
                Text(
                    "No rules yet. Add one from App rules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            else -> Unit
        }
        TextButton(onClick = onOpenApps) { Text("Manage app rules") }
    }
}
