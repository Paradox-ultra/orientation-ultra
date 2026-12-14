package com.paradox.orientationultra.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.paradox.orientationultra.domain.model.AppOrientationRule
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.RestoreBehavior
import com.paradox.orientationultra.ui.ModeCopy
import com.paradox.orientationultra.ui.common.ModeIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorSheet(
    title: String,
    packageName: String?,
    existing: AppOrientationRule?,
    defaultModeLabel: String,
    onDismiss: () -> Unit,
    onSave: (OrientationMode, Boolean, RestoreBehavior) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(existing?.mode ?: OrientationMode.LANDSCAPE) }
    var enabled by remember { mutableStateOf(existing?.enabled ?: true) }
    var restore by remember { mutableStateOf(existing?.restore ?: RestoreBehavior.RESTORE_DEFAULT) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (packageName != null) {
                Text(packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Rule enabled", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = enabled, onCheckedChange = { enabled = it })
            }

            Text("Orientation", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            OrientationMode.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = option == mode, role = Role.RadioButton, onClick = { mode = option })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == mode, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    ModeIcon(option, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            if (option == OrientationMode.SYSTEM) "Follow system (no request)" else ModeCopy.label(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(ModeCopy.description(option), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text("When you leave the app", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 4.dp))
            RestoreBehavior.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = option == restore, role = Role.RadioButton, onClick = { restore = option })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = option == restore, onClick = null)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        ModeCopy.restore(option) + if (option == RestoreBehavior.RESTORE_DEFAULT) " ($defaultModeLabel)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Text(
                "Compatibility: games, video players and camera apps often force their own orientation and may win. " +
                    "Upside-down is blocked on some phones. A manual lock always pauses rules. If a rule is not honoured, the home screen says so.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete rule", color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onDismiss) { Text("Cancel") }
                Button(onClick = { onSave(mode, enabled, restore) }) { Text("Save") }
            }
        }
    }
}
