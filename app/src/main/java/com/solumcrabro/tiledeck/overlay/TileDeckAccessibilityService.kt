package com.solumcrabro.tiledeck.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.system.AutomationEngine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class TileDeckAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val automationEngine = AutomationEngine(mainHandler)
    private var overlayController: DeckOverlayController? = null

    private var secondSwipeTriggerView: View? = null
    private var secondSwipeWm: WindowManager? = null
    private var secondSwipeDisplayId: Int? = null

    private var edgeTriggerView: View? = null
    private var edgeTriggerWm: WindowManager? = null
    private var edgeTriggerDisplayId: Int? = null
    private var edgeTriggerLeftSide: Boolean? = null

    private var lastSystemUiActiveAt = 0L
    private var displayManager: DisplayManager? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            mainHandler.post { refreshTriggers() }
        }

        override fun onDisplayRemoved(displayId: Int) {
            mainHandler.post { refreshTriggers() }
        }

        override fun onDisplayChanged(displayId: Int) {
            mainHandler.post { refreshTriggers() }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        runCatching {
            displayManager = (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager)?.also {
                it.registerDisplayListener(displayListener, mainHandler)
            }
            refreshTriggers()
        }.onFailure { err ->
            lastOverlayStatus = "Ошибка запуска: ${err.javaClass.simpleName}"
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        runCatching {
            handleAccessibilityEvent(event)
        }.onFailure { err ->
            lastOverlayStatus = "Сбой события: ${err.javaClass.simpleName}"
        }
    }

    private fun handleAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString().orEmpty()
        val cls = event.className?.toString().orEmpty()
        val appState = TileDeckApp.instance.repository.state.value

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            (appState.automationRules.isNotEmpty() || automationEngine.hasActiveRules())
        ) {
            automationEngine.onForegroundPackageChanged(this, pkg, appState.automationRules, cls)
        }

        val settings = appState.coverSettings
        if (!settings.enabled) {
            removeSecondSwipeTrigger()
            removeEdgeTrigger()
            return
        }

        val activeDisplay = resolveActiveDisplay() ?: return
        val isCover = isLikelyCoverDisplay(activeDisplay)
        updateDiagnostics(activeDisplay, isCover)

        if (!isCover) {
            removeSecondSwipeTrigger()
            removeEdgeTrigger()
            return
        }

        val wantsDoubleSwipe = settings.triggerMode == CoverTriggerMode.DOUBLE_SWIPE_DOWN ||
            settings.triggerMode == CoverTriggerMode.BOTH

        if (pkg == "com.android.systemui" && isCoverShadeEvent(event)) {
            lastSystemUiActiveAt = System.currentTimeMillis()
            if (wantsDoubleSwipe) {
                attachSecondSwipeTrigger(activeDisplay, isCover = true)
            }
        } else if (pkg != packageName && System.currentTimeMillis() - lastSystemUiActiveAt > 600L) {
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
        runCatching { dismissDeckOverlay() }
    }

    override fun onDestroy() {
        runCatching { displayManager?.unregisterDisplayListener(displayListener) }
        displayManager = null
        runCatching { automationEngine.restoreAndClear(this) }
        runCatching { dismissDeckOverlay() }
        runCatching { removeSecondSwipeTrigger() }
        runCatching { removeEdgeTrigger() }
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun refreshTriggers() {
        runCatching {
            val settings = TileDeckApp.instance.repository.state.value.coverSettings
            if (!settings.enabled) {
                removeSecondSwipeTrigger()
                removeEdgeTrigger()
                return
            }
            val activeDisplay = resolveActiveDisplay() ?: return
            val isCover = isLikelyCoverDisplay(activeDisplay)
            updateDiagnostics(activeDisplay, isCover)

            if (!isCover) {
                removeSecondSwipeTrigger()
                removeEdgeTrigger()
                return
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
        }.onFailure { err ->
            lastOverlayStatus = "Ошибка обновления: ${err.javaClass.simpleName}"
        }
    }

    fun showDeckOverlay(isCover: Boolean? = null) {
        mainHandler.post {
            runCatching {
                val activeDisplay = resolveActiveDisplay() ?: return@runCatching
                val coverMode = isCover ?: isLikelyCoverDisplay(activeDisplay)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) }
                }

                overlayController?.dismiss()

                val candidates = buildWindowTypeCandidates()
                var lastFailure: Throwable? = null
                for (winType in candidates) {
                    val res = runCatching {
                        val displayContext = createOverlayContext(activeDisplay, winType)
                        val wm = displayContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                            ?: error("WindowManager unavailable")
                        val controller = DeckOverlayController(
                            displayContext = displayContext,
                            windowManager = wm,
                            displayId = activeDisplay.displayId,
                            isCoverScreen = coverMode,
                            windowType = winType,
                            onDismissed = { overlayController = null }
                        )
                        controller.show().getOrThrow()
                        controller
                    }
                    if (res.isSuccess) {
                        overlayController = res.getOrNull()
                        lastOverlayStatus = "OK (display #${activeDisplay.displayId}, type=$winType)"
                        return@runCatching
                    } else {
                        lastFailure = res.exceptionOrNull()
                    }
                }
                lastOverlayStatus = "Ошибка: ${lastFailure?.javaClass?.simpleName ?: "unknown"}"
            }.onFailure { err ->
                lastOverlayStatus = "Сбой оверлея: ${err.javaClass.simpleName}"
            }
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

    @SuppressLint("ClickableViewAccessibility")
    private fun attachSecondSwipeTrigger(display: Display, isCover: Boolean) {
        if (secondSwipeTriggerView != null && secondSwipeDisplayId == display.displayId) return
        removeSecondSwipeTrigger()

        val attached = attachViewWithFallback(
            display = display,
            buildView = { ctx ->
                val density = ctx.resources.displayMetrics.density
                FrameLayout(ctx).apply {
                    val pill = View(ctx).apply {
                        background = GradientDrawable().apply {
                            setColor(Color.argb(175, 255, 255, 255))
                            cornerRadius = 4f * density
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            (54 * density).roundToInt(),
                            (5 * density).roundToInt(),
                            Gravity.CENTER
                        )
                    }
                    addView(pill)

                    var startY = 0f
                    var triggered = false
                    setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                startY = event.rawY
                                triggered = false
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (!triggered && event.rawY - startY > 24f * density) {
                                    triggered = true
                                    removeSecondSwipeTrigger()
                                    showDeckOverlay(isCover = isCover)
                                }
                                true
                            }
                            MotionEvent.ACTION_UP -> {
                                if (!triggered) {
                                    // Tap or short downward pull on the cover pill opens TileDeck
                                    removeSecondSwipeTrigger()
                                    showDeckOverlay(isCover = isCover)
                                }
                                true
                            }
                            MotionEvent.ACTION_CANCEL -> {
                                if (!triggered && event.rawY - startY > 18f * density) {
                                    triggered = true
                                    removeSecondSwipeTrigger()
                                    showDeckOverlay(isCover = isCover)
                                }
                                true
                            }
                            else -> false
                        }
                    }
                }
            },
            buildParams = { ctx, winType ->
                val density = ctx.resources.displayMetrics.density
                WindowManager.LayoutParams(
                    (160 * density).roundToInt(),
                    (28 * density).roundToInt(),
                    winType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = (10 * density).roundToInt()
                }
            }
        )

        if (attached != null) {
            secondSwipeTriggerView = attached.first
            secondSwipeWm = attached.second
            secondSwipeDisplayId = display.displayId
        }
    }

    private fun removeSecondSwipeTrigger() {
        val view = secondSwipeTriggerView ?: return
        runCatching { secondSwipeWm?.removeViewImmediate(view) }
        secondSwipeTriggerView = null
        secondSwipeWm = null
        secondSwipeDisplayId = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachEdgeTrigger(display: Display, leftSide: Boolean) {
        if (edgeTriggerView != null &&
            edgeTriggerDisplayId == display.displayId &&
            edgeTriggerLeftSide == leftSide
        ) {
            return
        }
        removeEdgeTrigger()

        val attached = attachViewWithFallback(
            display = display,
            buildView = { ctx ->
                val density = ctx.resources.displayMetrics.density
                val wPx = (22 * density).roundToInt()
                val hPx = (104 * density).roundToInt()
                FrameLayout(ctx).apply {
                    val indicator = View(ctx).apply {
                        background = GradientDrawable().apply {
                            setColor(Color.argb(130, 255, 255, 255))
                            cornerRadius = 3f * density
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            (4 * density).roundToInt(),
                            (48 * density).roundToInt(),
                            (if (leftSide) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
                        ).apply {
                            if (leftSide) leftMargin = (3 * density).roundToInt()
                            else rightMargin = (3 * density).roundToInt()
                        }
                    }
                    addView(indicator)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                            val rect = Rect(0, 0, v.width.coerceAtLeast(wPx), v.height.coerceAtLeast(hPx))
                            v.systemGestureExclusionRects = listOf(rect)
                        }
                    }

                    var startX = 0f
                    var startY = 0f
                    var triggered = false
                    setOnTouchListener { _, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                startX = event.rawX
                                startY = event.rawY
                                triggered = false
                                true
                            }
                            MotionEvent.ACTION_MOVE -> {
                                if (!triggered) {
                                    val dx = event.rawX - startX
                                    val dy = event.rawY - startY
                                    val swipedInward = if (leftSide) dx > 22f * density else dx < -22f * density
                                    val swipedDown = dy > 26f * density && abs(dx) < 60f * density
                                    if ((swipedInward && abs(dy) < 90f * density) || swipedDown) {
                                        triggered = true
                                        showDeckOverlay(isCover = true)
                                    }
                                }
                                true
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                if (!triggered) {
                                    val dx = event.rawX - startX
                                    val dy = event.rawY - startY
                                    val swipedInward = if (leftSide) dx > 18f * density else dx < -18f * density
                                    val swipedDown = dy > 22f * density
                                    if (swipedInward || swipedDown) {
                                        triggered = true
                                        showDeckOverlay(isCover = true)
                                    }
                                }
                                true
                            }
                            else -> false
                        }
                    }
                }
            },
            buildParams = { ctx, winType ->
                val density = ctx.resources.displayMetrics.density
                WindowManager.LayoutParams(
                    (22 * density).roundToInt(),
                    (104 * density).roundToInt(),
                    winType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = (if (leftSide) Gravity.START else Gravity.END) or Gravity.TOP
                    y = (56 * density).roundToInt()
                }
            }
        )

        if (attached != null) {
            edgeTriggerView = attached.first
            edgeTriggerWm = attached.second
            edgeTriggerDisplayId = display.displayId
            edgeTriggerLeftSide = leftSide
        }
    }

    private fun removeEdgeTrigger() {
        val view = edgeTriggerView ?: return
        runCatching { edgeTriggerWm?.removeViewImmediate(view) }
        edgeTriggerView = null
        edgeTriggerWm = null
        edgeTriggerDisplayId = null
        edgeTriggerLeftSide = null
    }

    private fun attachViewWithFallback(
        display: Display,
        buildView: (Context) -> View,
        buildParams: (Context, Int) -> WindowManager.LayoutParams
    ): Pair<View, WindowManager>? {
        var lastErr: Throwable? = null
        for (winType in buildWindowTypeCandidates()) {
            val ok = runCatching {
                val ctx = createOverlayContext(display, winType)
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: error("WindowManager unavailable")
                val view = buildView(ctx)
                val params = buildParams(ctx, winType)
                wm.addView(view, params)
                view to wm
            }
            if (ok.isSuccess) {
                lastOverlayStatus = "Триггер ОК (display #${display.displayId}, type=$winType)"
                return ok.getOrNull()
            } else {
                lastErr = ok.exceptionOrNull()
            }
        }
        lastOverlayStatus = "Ошибка триггера: ${lastErr?.javaClass?.simpleName ?: "unknown"}"
        return null
    }

    private fun buildWindowTypeCandidates(): List<Int> {
        val list = mutableListOf(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        if (Settings.canDrawOverlays(this)) {
            list.add(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        }
        return list
    }

    private fun createOverlayContext(display: Display, windowType: Int): Context {
        if (display.displayId == Display.DEFAULT_DISPLAY &&
            windowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        ) {
            return this
        }
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    createWindowContext(display, windowType, null)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    createDisplayContext(display).createWindowContext(windowType, null)
                }
                else -> {
                    createDisplayContext(display)
                }
            }
        }.getOrDefault(this)
    }

    private fun resolveActiveDisplay(): Display? {
        val dm = displayManager ?: (getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager) ?: return null
        val displays = runCatching { dm.displays }.getOrNull() ?: return null
        if (displays.isEmpty()) return null
        val defaultDisplay = displays.firstOrNull { it.displayId == Display.DEFAULT_DISPLAY }
        val onSecondary = displays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY && it.state == Display.STATE_ON
        }
        if (onSecondary != null) return onSecondary
        if (defaultDisplay != null && defaultDisplay.state == Display.STATE_ON) {
            return defaultDisplay
        }
        val dozingSecondary = displays.firstOrNull {
            it.displayId != Display.DEFAULT_DISPLAY &&
                (it.state == Display.STATE_DOZE || it.state == Display.STATE_DOZE_SUSPEND)
        }
        return dozingSecondary ?: defaultDisplay ?: displays.firstOrNull()
    }

    private fun isLikelyCoverDisplay(display: Display): Boolean {
        if (display.displayId != Display.DEFAULT_DISPLAY) return true
        return runCatching {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            val longSide = max(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
            val shortSide = min(metrics.widthPixels, metrics.heightPixels).coerceAtLeast(1)
            val ratio = longSide.toFloat() / shortSide.toFloat()
            val density = metrics.density.coerceAtLeast(1f)
            val longSideDp = longSide / density
            ratio < 1.50f && longSideDp < 580f
        }.getOrDefault(false)
    }

    private fun updateDiagnostics(display: Display, isCover: Boolean) {
        runCatching {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(metrics)
            lastDisplaySummary =
                "Дисплей #${display.displayId} (${metrics.widthPixels}×${metrics.heightPixels}, ${if (isCover) "внешний" else "внутренний"})"
        }
    }

    private fun isCoverShadeEvent(event: AccessibilityEvent): Boolean {
        val cls = event.className?.toString().orEmpty().lowercase()
        val desc = event.contentDescription?.toString().orEmpty().lowercase()
        val text = event.text.joinToString(" ").lowercase()
        val joined = "$cls $desc $text"
        if (joined.contains("volume") ||
            joined.contains("громкост") ||
            cls.contains("toast") ||
            cls.contains("globalactions") ||
            cls.contains("power") ||
            cls.contains("screenshot")
        ) {
            return false
        }
        return event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            joined.contains("shade") ||
            joined.contains("panel") ||
            joined.contains("control") ||
            joined.contains("quick") ||
            joined.contains("notification") ||
            joined.contains("statusbar") ||
            joined.contains("subscreen") ||
            joined.contains("cover") ||
            joined.contains("уведомлен") ||
            joined.contains("управлен") ||
            joined.contains("шторк")
    }

    companion object {
        @Volatile
        var instance: TileDeckAccessibilityService? = null
            private set

        @Volatile
        var lastDisplaySummary: String = "Дисплей ещё не определён"
            private set

        @Volatile
        var lastOverlayStatus: String = "Ожидание внешнего экрана"
            private set
    }
}
