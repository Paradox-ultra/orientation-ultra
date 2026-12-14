package com.paradox.orientationultra.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.paradox.orientationultra.AppContainer
import kotlinx.coroutines.launch

private data class Page(val icon: ImageVector, val title: String, val body: String)

private val pages = listOf(
    Page(
        Icons.Rounded.ScreenRotation,
        "Rotation, your way",
        "• Lock any orientation, including upside down where the phone allows it.\n" +
            "• One Quick Settings button, “Rotate 180°”: tap to flip and lock, tap again to unlock.\n" +
            "• Optional per-app rules, e.g. always landscape in a video app.\n" +
            "• A notification with quick actions while control is on.",
    ),
    Page(
        Icons.Rounded.Warning,
        "What it can't do",
        "Android lets apps request an orientation, not force one.\n\n" +
            "• Some games, video and camera apps, the lock screen and some system screens keep their own orientation.\n" +
            "• Many phones block upside-down portrait.\n" +
            "• On large screens Android 16+ may ignore requests.\n\n" +
            "After every change the app checks the real screen rotation and tells you plainly if it was ignored.",
    ),
    Page(
        Icons.Rounded.PrivacyTip,
        "Permissions, only when needed",
        "• Display over other apps: needed for any control. It adds one invisible 1×1-pixel window that carries the request. Touches pass through.\n" +
            "• Usage Access: only for per-app rules, to see which app is open. Checked on-device and never stored or sent.\n" +
            "• Notifications: optional, for the status and quick actions.\n\n" +
            "Nothing is asked for now. You'll be asked when you turn on a feature that needs it.\n\n" +
            "To turn everything off: tap Unlock and switch off rules, or tap Stop in the notification.",
    ),
)

@Composable
fun OnboardingScreen(container: AppContainer) {
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val finish: () -> Unit = { scope.launch { container.settings.setOnboardingDone(true) } }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Orientation Ultra", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = finish) { Text("Skip") }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            val page = pages[index]
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 32.dp),
            ) {
                Icon(page.icon, contentDescription = null, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(24.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                Text(page.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                repeat(pages.size) { i ->
                    Box(
                        Modifier
                            .size(if (i == pagerState.currentPage) 10.dp else 8.dp)
                            .background(
                                if (i == pagerState.currentPage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            ),
                    )
                }
            }
            val last = pagerState.currentPage == pages.lastIndex
            Button(onClick = {
                if (last) finish() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            }) { Text(if (last) "Get started" else "Next") }
        }
    }
}
