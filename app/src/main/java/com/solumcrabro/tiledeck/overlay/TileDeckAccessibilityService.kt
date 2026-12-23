package com.solumcrabro.tiledeck.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.system.AutomationEngine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class TileDeckAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val automationEngine = AutomationEngine(mainHandler)
    private var overlayController: DeckOverlayController? = null
    private var secondSwipeTriggerView: View? = null
    private var secondSwipeWm: WindowManager? = null
    private var edgeTriggerView: View? = null
    private var edgeTriggerWm: WindowManager? = null
    private var lastSystemUiActiveAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        refreshTriggers()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        val appState = TileDeckApp.instance.repository.state.value

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            (appState.automationRules.isNotEmpty() || automationEngine.hasActiveRules())
        ) {
            automationEngine.onForegroundPackageChanged(this, pkg, appState.automationRules)
        }

        val settings = appState.coverSettings
        if (!settings.enabled) {
            removeSecondSwipeTrigger()
            removeEdgeTrigger()
            return
        }

        val activeDisplay = resolveActiveDisplay()
        val isCover = isLikelyCoverDisplay(activeDisplay)

        if (!isCover) {
            removeSecondSwipeTrigger()
            removeEdgeTrigger()
            return
        }

        val wantsDoubleSwipe = settings.triggerMode == CoverTriggerMode.DOUBLE_SWIPE_DOWN ||
            settings.triggerMode == CoverTriggerMode.BOTH

        if (pkg == "com.android.systemui" && isNotificationShadeEvent(event)) {
            lastSystemUiActiveAt = System.currentTimeMillis()
            if (wantsDoubleSwipe) {
                attachSecondSwipeTrigger(activeDisplay, isCover = true)
            }
        } else if (pkg != packageName && System.currentTimeMillis() - lastSystemUiActiveAt > 400L) {
            removeSecondSwipeTrigger()
        }

        val wantsEdge = settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_RIGHT ||
            settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_LEFT ||
            settings.triggerMode == CoverTriggerMode.BOTH

        if (wantsEdge) {
            attachEdgeTrigger(
                activeDisplay,
                leftSide = settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_LEFT
            )
        } else {
            removeEdgeTrigger()
        }
    }

    override fun onInterrupt() {
        dismissDeckOverlay()
    }

    override fun onDestroy() {
        automationEngine.restoreAndClear(this)
        dismissDeckOverlay()
        removeSecondSwipeTrigger()
        removeEdgeTrigger()
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun refreshTriggers() {
        val settings = TileDeckApp.instance.repository.state.value.coverSettings
        if (!settings.enabled) {
            removeSecondSwipeTrigger()
            removeEdgeTrigger()
            return
        }
        val activeDisplay = resolveActiveDisplay()
        val isCover = isLikelyCoverDisplay(activeDisplay)
        val wantsEdge = settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_RIGHT ||
            settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_LEFT ||
            settings.triggerMode == CoverTriggerMode.BOTH
        if (wantsEdge && isCover) {
            attachEdgeTrigger(
                activeDisplay,
                leftSide = settings.triggerMode == CoverTriggerMode.EDGE_SWIPE_LEFT
            )
        } else {
            removeEdgeTrigger()
        }
    }

    fun showDeckOverlay(isCover: Boolean? = null) {
        mainHandler.post {
            val activeDisplay = resolveActiveDisplay()
            val coverMode = isCover ?: isLikelyCoverDisplay(activeDisplay)
            val displayContext = createSafeDisplayContext(activeDisplay)
            val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) }
            }

            overlayController?.dismiss()
            overlayController = DeckOverlayController(
                displayContext = displayContext,
                windowManager = wm,
                displayId = activeDisplay.displayId,
                isCoverScreen = coverMode,
                onDismissed = { overlayController = null }
            ).also { it.show() }
        }
    }

    fun dismissDeckOverlay() {
        mainHandler.post {
            overlayController?.dismiss()
            overlayController = null
        }
    }

    fun takeScreenshotAction() {
        dismissDeckOverlay()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            mainHandler.postDelayed({
                runCatching { performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }
            }, 180L)
        }
    }

    private fun attachSecondSwipeTrigger(display: Display, isCover: Boolean) {
        if (secondSwipeTriggerView != null) return
        val displayContext = createSafeDisplayContext(display)
        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = displayContext.resources.displayMetrics.density

        val handle = View(displayContext).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(95, 255, 255, 255))
                cornerRadius = 8f * density
            }
            var startY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val dy = event.rawY - startY
                        if (dy > 36f * density) {
                            removeSecondSwipeTrigger()
                            showDeckOverlay(isCover = isCover)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            (32 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 0
        }

        runCatching {
            wm.addView(handle, params)
            secondSwipeTriggerView = handle
            secondSwipeWm = wm
        }
    }

    private fun removeSecondSwipeTrigger() {
        val view = secondSwipeTriggerView ?: return
        runCatching { secondSwipeWm?.removeViewImmediate(view) }
        secondSwipeTriggerView = null
        secondSwipeWm = null
    }

    private fun attachEdgeTrigger(display: Display, leftSide: Boolean) {
        if (edgeTriggerView != null) return
        val displayContext = createSafeDisplayContext(display)
        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = displayContext.resources.displayMetrics.density

        val strip = View(displayContext).apply {
            setBackgroundColor(Color.TRANSPARENT)
            var startX = 0f
            var startY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = event.rawX
                        startY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val dx = event.rawX - startX
                        val dy = abs(event.rawY - startY)
                        val swipedInward = if (leftSide) dx > 36f * density else dx < -36f * density
                        if (swipedInward && dy < 90f * density) {
                            showDeckOverlay(isCover = true)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        val params = WindowManager.LayoutParams(
            (16 * density).toInt(),
            (160 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (leftSide) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        }

        runCatching {
            wm.addView(strip, params)
            edgeTriggerView = strip
            edgeTriggerWm = wm
        }
    }

    private fun removeEdgeTrigger() {
        val view = edgeTriggerView ?: return
        runCatching { edgeTriggerWm?.removeViewImmediate(view) }
        edgeTriggerView = null
        edgeTriggerWm = null
    }

    private fun resolveActiveDisplay(): Display {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val displays = dm.displays
        val activeSecondary = displays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY && it.state == Display.STATE_ON
        }
        return activeSecondary ?: displays.firstOrNull { it.displayId == Display.DEFAULT_DISPLAY } ?: displays.first()
    }

    private fun isLikelyCoverDisplay(display: Display): Boolean {
        if (display.displayId != Display.DEFAULT_DISPLAY) return true
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)
        val longSide = max(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        val shortSide = min(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
        val ratio = longSide.toFloat() / shortSide.toFloat()
        return ratio < 1.35f
    }

    private fun isNotificationShadeEvent(event: AccessibilityEvent): Boolean {
        val cls = event.className?.toString().orEmpty().lowercase()
        val desc = event.contentDescription?.toString().orEmpty().lowercase()
        val text = event.text.joinToString(" ").lowercase()
        val joined = "$cls $desc $text"
        if (joined.contains("volume") ||
            joined.contains("громкост") ||
            cls.contains("dialog") ||
            cls.contains("toast") ||
            cls.contains("globalactions") ||
            cls.contains("power") ||
            cls.contains("screenshot")
        ) {
            return false
        }
        return joined.contains("shade") ||
            joined.contains("panel") ||
            joined.contains("control") ||
            joined.contains("quick") ||
            joined.contains("notification") ||
            joined.contains("statusbar") ||
            joined.contains("уведомлен") ||
            joined.contains("управлен") ||
            joined.contains("шторк")
    }

    private fun createSafeDisplayContext(display: Display): Context {
        if (display.displayId == Display.DEFAULT_DISPLAY || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return this
        }
        return runCatching {
            createDisplayContext(display)
        }.getOrDefault(this)
    }

    companion object {
        @Volatile
        var instance: TileDeckAccessibilityService? = null
            private set
    }
}
