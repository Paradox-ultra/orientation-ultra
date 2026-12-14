package com.paradox.orientationultra.ui.diagnostics

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paradox.orientationultra.AppContainer
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.ui.ModeCopy
import com.paradox.orientationultra.ui.common.SectionTitle
import com.paradox.orientationultra.ui.common.SwitchRow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun DiagnosticsScreen(container: AppContainer, settings: UserSettings, onBack: () -> Unit) {
    val status by container.orientationManager.status.collectAsStateWithLifecycle()
    val perms by container.permissions.state.collectAsStateWithLifecycle()
    val serviceRunning by container.diagnostics.serviceRunning.collectAsStateWithLifecycle()
    val lastForeground by container.diagnostics.lastForeground.collectAsStateWithLifecycle()
    val events by container.diagnostics.events.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val timeFormat = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }

    fun yesNo(b: Boolean) = if (b) "Yes" else "No"

    val rows = listOf(
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Device" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Display over other apps" to yesNo(perms.overlay),
        "Usage Access" to yesNo(perms.usageAccess),
        "Notifications" to yesNo(perms.notifications),
        "Battery unrestricted" to yesNo(perms.batteryUnrestricted),
        "Background service" to if (serviceRunning) "Running" else "Stopped",
        "Manual lock" to (settings.manualMode?.let { ModeCopy.label(it) + if (settings.manualFlipped) " (flipped)" else "" } ?: "None"),
        "Per-app rules" to if (settings.automationEnabled) "On · ${settings.enabledRuleCount} active" else "Off",
        "Requested now" to "${ModeCopy.label(status.decision.mode)} (${status.decision.source.name.lowercase()})",
        "Last result" to ModeCopy.resultShort(status.result) +
            if (status.updatedAt > 0) " at ${timeFormat.format(Date(status.updatedAt))}" else "",
        "Reason" to (status.detail ?: "—"),
    )

    LazyColumn(contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("Diagnostics", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                "Kept in memory on this phone only. Nothing is uploaded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        item { SectionTitle("State", Modifier.padding(horizontal = 16.dp)) }
        items(rows) { (k, v) -> KeyValue(k, v) }
        item {
            SwitchRow(
                title = "Show last foreground app",
                subtitle = if (settings.showForegroundInDiagnostics) (lastForeground ?: "None detected yet") else "Hidden for privacy",
                checked = settings.showForegroundInDiagnostics,
            ) { on -> scope.launch { container.settings.setShowForegroundInDiagnostics(on) } }
        }
        item { SectionTitle("Recent events", Modifier.padding(horizontal = 16.dp)) }
        if (events.isEmpty()) {
            item { KeyValue("—", "No events yet") }
        }
        items(events) { e -> KeyValue(timeFormat.format(Date(e.time)), e.message) }
    }
}

@Composable
private fun KeyValue(key: String, value: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(key, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
