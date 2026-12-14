package com.paradox.orientationultra.ui.apps

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paradox.orientationultra.AppContainer
import com.paradox.orientationultra.domain.model.AppOrientationRule
import com.paradox.orientationultra.domain.model.UserSettings
import com.paradox.orientationultra.platform.apps.InstalledApp
import com.paradox.orientationultra.ui.ModeCopy
import com.paradox.orientationultra.ui.common.NoticeCard
import com.paradox.orientationultra.ui.common.Tone
import com.paradox.orientationultra.ui.rules.RuleEditorSheet
import com.paradox.orientationultra.ui.usage.UsageAccessDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(container: AppContainer, settings: UserSettings) {
    val perms by container.permissions.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var onlyWithRules by rememberSaveable { mutableStateOf(false) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var editing by remember { mutableStateOf<List<String>?>(null) }
    var showUsageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { apps = container.installedApps.launchableApps() }

    val list = apps
    val filtered = remember(list, query, onlyWithRules, settings.rules) {
        list.orEmpty().filter { app ->
            (query.isBlank() || app.label.contains(query, ignoreCase = true) || app.packageName.contains(query, ignoreCase = true)) &&
                (!onlyWithRules || settings.rules.containsKey(app.packageName))
        }
    }
    val labels = remember(list) { list.orEmpty().associate { it.packageName to it.label } }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
            Text("App rules", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Pick an orientation per app. Long-press to select several.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = "Clear search") }
                    }
                },
                placeholder = { Text("Search apps") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = onlyWithRules,
                    onClick = { onlyWithRules = !onlyWithRules },
                    label = { Text("With rules (${settings.rules.size})") },
                )
                Spacer(Modifier.weight(1f))
                if (selection.isNotEmpty()) {
                    TextButton(onClick = { selection = emptySet() }) { Text("Clear") }
                    TextButton(onClick = { editing = selection.toList() }) { Text("Set rule (${selection.size})") }
                }
            }
        }

        if (!perms.usageAccess) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                NoticeCard(
                    icon = Icons.Rounded.DataUsage,
                    title = "Usage Access is off",
                    body = "You can create rules now, but they only run once Usage Access is allowed.",
                    actionLabel = "Learn more & allow",
                    tone = Tone.Warning,
                    onAction = { showUsageDialog = true },
                )
            }
        }

        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            filtered.isEmpty() -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when {
                        list.isEmpty() -> "No launchable apps found."
                        onlyWithRules && query.isBlank() -> "No rules yet. Tap any app to add one."
                        else -> "No apps match “$query”."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(filtered, key = { it.packageName }) { app ->
                    val rule = settings.rules[app.packageName]
                    val selecting = selection.isNotEmpty()
                    AppRow(
                        container = container,
                        app = app,
                        rule = rule,
                        selecting = selecting,
                        selected = app.packageName in selection,
                        onClick = {
                            if (selecting) selection = selection.toggle(app.packageName) else editing = listOf(app.packageName)
                        },
                        onLongClick = { selection = selection.toggle(app.packageName) },
                        onEnabledChange = { enabled ->
                            if (rule != null) scope.launch { container.settings.upsertRules(listOf(rule.copy(enabled = enabled))) }
                        },
                    )
                }
            }
        }
    }

    editing?.let { packages ->
        val single = packages.singleOrNull()
        RuleEditorSheet(
            title = single?.let { labels[it] ?: it } ?: "${packages.size} apps",
            packageName = single,
            existing = single?.let { settings.rules[it] },
            defaultModeLabel = ModeCopy.label(settings.defaultMode),
            onDismiss = { editing = null },
            onSave = { mode, enabled, restore ->
                scope.launch { container.settings.upsertRules(packages.map { AppOrientationRule(it, mode, enabled, restore) }) }
                editing = null
                selection = emptySet()
            },
            onDelete = if (packages.any { settings.rules.containsKey(it) }) {
                {
                    scope.launch { container.settings.deleteRules(packages) }
                    editing = null
                    selection = emptySet()
                }
            } else {
                null
            },
        )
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

private fun Set<String>.toggle(item: String): Set<String> = if (item in this) this - item else this + item

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    container: AppContainer,
    app: InstalledApp,
    rule: AppOrientationRule?,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    val description = app.label + (rule?.let { ", rule: ${ModeCopy.label(it.mode)}${if (it.enabled) "" else ", off"}" } ?: ", no rule")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = "Select")
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
        }
        AppIcon(container, app.packageName)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (rule != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(
                        ModeCopy.label(rule.mode) + if (rule.enabled) "" else " · off",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (rule != null && !selecting) {
            Switch(checked = rule.enabled, onCheckedChange = onEnabledChange)
        }
    }
}

@Composable
private fun AppIcon(container: AppContainer, packageName: String) {
    val icon by produceState<ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            try {
                container.installedApps.loadIcon(packageName)?.toBitmap(96, 96)?.asImageBitmap()
            } catch (_: Exception) {
                null
            }
        }
    }
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
    }
}
