package com.paradox.orientationultra.platform.orientation

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.annotation.MainThread
import com.paradox.orientationultra.domain.RotationMath
import com.paradox.orientationultra.domain.model.OrientationMode

interface DisplayInfo {
    fun rotation(): Int
    fun isNaturalPortrait(): Boolean
}

class AndroidDisplayInfo(context: Context) : DisplayInfo {
    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private fun display(): Display? = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)

    override fun rotation(): Int = display()?.rotation ?: 0

    override fun isNaturalPortrait(): Boolean {
        val d = display() ?: return true
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        d.getRealMetrics(metrics)
        return RotationMath.isNaturalPortrait(d.rotation, metrics.widthPixels, metrics.heightPixels)
    }
}

enum class RequestOutcome { APPLIED, RELEASED, NO_PERMISSION, FAILED }

interface OrientationRequester {
    val isActive: Boolean
    val lastError: String?
    fun request(mode: OrientationMode): RequestOutcome
    fun release()
}

/**
 * Requests an orientation for the whole screen through a 1x1, transparent, non-touchable,
 * non-focusable TYPE_APPLICATION_OVERLAY window whose LayoutParams.screenOrientation is set.
 * The window manager takes the orientation of visible windows into account, so the request
 * usually applies to whatever app is underneath. It is a request, not a guarantee: the result is
 * always verified against the real display rotation by [OrientationManager].
 */
class OverlayOrientationRequester(private val context: Context) : OrientationRequester {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var view: View? = null

    override val isActive: Boolean get() = view != null
    override var lastError: String? = null
        private set

    @MainThread
    override fun request(mode: OrientationMode): RequestOutcome {
        if (mode == OrientationMode.SYSTEM) {
            release()
            return RequestOutcome.RELEASED
        }
        if (!Settings.canDrawOverlays(context)) {
            release()
            return RequestOutcome.NO_PERMISSION
        }
        return try {
            val params = layoutParams(mode)
            val current = view
            if (current == null) {
                val v = View(context)
                windowManager.addView(v, params)
                view = v
            } else {
                windowManager.updateViewLayout(current, params)
            }
            lastError = null
            RequestOutcome.APPLIED
        } catch (e: Exception) {
            lastError = "${e.javaClass.simpleName}: ${e.message}"
            view = null
            RequestOutcome.FAILED
        }
    }

    @MainThread
    override fun release() {
        val v = view ?: return
        view = null
        try {
            windowManager.removeViewImmediate(v)
        } catch (_: Exception) {
            // Already gone (e.g. permission revoked).
        }
    }

    private fun layoutParams(mode: OrientationMode) = WindowManager.LayoutParams(
        1,
        1,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        screenOrientation = mode.requestValue
        title = "OrientationUltra"
    }
}
