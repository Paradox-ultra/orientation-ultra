package com.paradox.orientationultra

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.ThemeMode
import com.paradox.orientationultra.ui.home.ModeGrid
import com.paradox.orientationultra.ui.theme.OrientationUltraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModeGridTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun selectingAModeReportsItAndMarksItSelected() {
        var picked: OrientationMode? = null
        compose.setContent {
            OrientationUltraTheme(ThemeMode.DARK) {
                var selected by remember { mutableStateOf(OrientationMode.SYSTEM) }
                ModeGrid(selected = selected, enabled = true) {
                    picked = it
                    selected = it
                }
            }
        }
        compose.onNodeWithText("Reverse landscape").performClick()
        assertEquals(OrientationMode.REVERSE_LANDSCAPE, picked)
        compose.onNodeWithText("Reverse landscape", useUnmergedTree = false).assertIsSelected()
    }

    @Test
    fun gridIsDisabledWithoutPermission() {
        compose.setContent {
            OrientationUltraTheme(ThemeMode.DARK) {
                ModeGrid(selected = OrientationMode.SYSTEM, enabled = false) {}
            }
        }
        compose.onNodeWithText("Portrait").assertIsNotEnabled()
    }
}
