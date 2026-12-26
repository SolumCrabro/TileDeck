package com.solumcrabro.tiledeck.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import com.solumcrabro.tiledeck.R
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.DnsConfig
import com.solumcrabro.tiledeck.data.ScreenProfile
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.data.TileCategory
import com.solumcrabro.tiledeck.data.TileItem
import com.solumcrabro.tiledeck.data.TileShape
import com.solumcrabro.tiledeck.system.LiveSystemStates
import com.solumcrabro.tiledeck.system.SystemActionExecutor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class DeckOverlayController(
    private val displayContext: Context,
    private val windowManager: WindowManager,
    private val displayId: Int,
    private val isCoverScreen: Boolean,
    private val windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
    private val onDismissed: () -> Unit
) {

    private var rootView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private val density = displayContext.resources.displayMetrics.density

    private fun dp(value: Int): Int = (value * density).roundToInt()
    private fun dpf(value: Float): Float = value * density

    @SuppressLint("ClickableViewAccessibility")
    fun show(): Result<Unit> {
        val state = TileDeckApp.instance.repository.state.value
        val profile = if (isCoverScreen) ScreenProfile.COVER else ScreenProfile.INNER
        val layoutConfig = state.configFor(profile)
        val appearance = state.appearance
        val liveStates = SystemActionExecutor.readLiveStates(displayContext)

        val backdropAlpha = (appearance.glassOpacity.coerceIn(0.62f, 0.96f) * 238).toInt()
        val accentColor = appearance.accentPalette.primaryHex.toInt()
        val compact = isCoverScreen && layoutConfig.compactMode

        val root = FrameLayout(displayContext).apply {
            setBackgroundColor(Color.argb(backdropAlpha, 18, 20, 26))
            alpha = 0f
            setOnClickListener { dismiss() }
        }

        val panel = LinearLayout(displayContext).apply {
            orientation = LinearLayout.VERTICAL
            val padH = if (isCoverScreen) dp(10) else dp(20)
            val padTop = if (isCoverScreen) dp(12) else dp(46)
            val padBottom = if (isCoverScreen) dp(12) else dp(22)
            setPadding(padH, padTop, padH, padBottom)
            isClickable = true
        }

        // HyperOS-style header (date/time on left, subtle close button on right)
        val header = LinearLayout(displayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(12))
        }
        val dateText = runCatching {
            SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("ru")).format(Date())
                .replaceFirstChar { it.uppercase() }
        }.getOrDefault("TileDeck")

        val titleView = TextView(displayContext).apply {
            text = dateText
            setTextColor(Color.argb(235, 244, 247, 252))
            textSize = if (isCoverScreen) 15f else 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(displayContext).apply {
            text = "✕"
            setTextColor(Color.argb(220, 240, 244, 250))
            textSize = 14f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.argb(42, 255, 255, 255))
                shape = GradientDrawable.OVAL
            }
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setOnClickListener { dismiss() }
        }
        header.addView(titleView)
        header.addView(closeBtn)
        panel.addView(header)

        // HyperOS thick pill sliders (side-by-side on wide/compact or stacked cleanly)
        if (layoutConfig.showSliders) {
            val slidersRow = LinearLayout(displayContext).apply {
                orientation = if (isCoverScreen) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            val brightSlider = HyperOsPillSlider(
                context = displayContext,
                label = "Яркость",
                iconRes = R.drawable.ic_tile_brightness,
                initialValue = liveStates.brightnessFraction,
                minValue = 0.05f,
                onValueChange = { SystemActionExecutor.setBrightness(displayContext, it) }
            )
            val volSlider = HyperOsPillSlider(
                context = displayContext,
                label = "Громкость",
                iconRes = R.drawable.ic_tile_sound,
                initialValue = liveStates.volumeFraction,
                minValue = 0f,
                onValueChange = { SystemActionExecutor.setMediaVolume(displayContext, it) }
            )
            if (isCoverScreen) {
                slidersRow.addView(
                    brightSlider,
                    LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(8) }
                )
                slidersRow.addView(
                    volSlider,
                    LinearLayout.LayoutParams(0, dp(42), 1f)
                )
            } else {
                slidersRow.addView(
                    brightSlider,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)).apply {
                        bottomMargin = dp(8)
                    }
                )
                slidersRow.addView(
                    volSlider,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44))
                )
            }
            panel.addView(slidersRow)
        }

        // Scrollable categorized HyperOS tile grid
        val scroll = ScrollView(displayContext).apply {
            isVerticalScrollBarEnabled = false
        }
        val contentColumn = LinearLayout(displayContext).apply {
            orientation = LinearLayout.VERTICAL
        }

        val activeTiles = layoutConfig.activeTileIds.mapNotNull { state.tileById(it) }
        val columns = if (compact) 4 else layoutConfig.gridColumns.coerceIn(3, 4)
        val groupedSections = buildGroupedSections(activeTiles, state.categories)
        val showSectionHeaders = groupedSections.size > 1

        groupedSections.forEachIndexed { sectionIndex, (categoryTitle, sectionTiles) ->
            if (showSectionHeaders) {
                val sectionHeader = TextView(displayContext).apply {
                    text = categoryTitle
                    setTextColor(Color.argb(165, 200, 210, 226))
                    textSize = if (compact) 11f else 12f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setPadding(dp(6), if (sectionIndex == 0) dp(2) else dp(10), dp(6), dp(6))
                }
                contentColumn.addView(sectionHeader)
            }

            val grid = GridLayout(displayContext).apply {
                columnCount = columns
                useDefaultMargins = false
            }

            sectionTiles.forEach { tile ->
                val tileView = buildHyperOsTile(
                    tile = tile,
                    liveStates = liveStates,
                    accentColor = accentColor,
                    tileShape = appearance.tileShape,
                    compact = compact,
                    dnsConfig = state.dnsConfig,
                    longPressEnabled = state.coverSettings.longPressOpensSettings
                )
                val lp = GridLayout.LayoutParams().apply {
                    width = 0
                    height = GridLayout.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(3), dp(4), dp(3), dp(8))
                }
                grid.addView(tileView, lp)
            }

            // Fill remaining cells in the last row so GridLayout columns stay evenly aligned
            val remainder = sectionTiles.size % columns
            if (remainder != 0) {
                repeat(columns - remainder) {
                    val spacer = View(displayContext)
                    val lp = GridLayout.LayoutParams().apply {
                        width = 0
                        height = dp(1)
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    }
                    grid.addView(spacer, lp)
                }
            }

            contentColumn.addView(
                grid,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        scroll.addView(contentColumn)
        panel.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        // Subtle HyperOS bottom pill handle to dismiss
        val handleWrap = FrameLayout(displayContext).apply {
            setPadding(0, dp(8), 0, dp(2))
            setOnClickListener { dismiss() }
        }
        val handlePill = View(displayContext).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(95, 255, 255, 255))
                cornerRadius = dpf(3f)
            }
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(5), Gravity.CENTER)
        }
        handleWrap.addView(handlePill)
        panel.addView(handleWrap)

        root.addView(
            panel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.TOP
            )
        )

        var windowFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_DIM_BEHIND
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            windowFlags = windowFlags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            windowFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.25f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = dp(48)
            }
        }

        return runCatching {
            windowManager.addView(root, params)
            rootView = root
            root.animate().alpha(1f).setDuration(150L).start()
        }
    }

    private fun buildGroupedSections(
        activeTiles: List<TileItem>,
        categories: List<TileCategory>
    ): List<Pair<String, List<TileItem>>> {
        val result = mutableListOf<Pair<String, List<TileItem>>>()
        val placedIds = mutableSetOf<String>()

        categories.forEach { cat ->
            val tilesInCat = activeTiles.filter {
                it.id !in placedIds && (it.categoryId == cat.id || it.id in cat.tileIds)
            }
            if (tilesInCat.isNotEmpty()) {
                result.add(cat.name to tilesInCat)
                placedIds.addAll(tilesInCat.map { it.id })
            }
        }

        val remaining = activeTiles.filter { it.id !in placedIds }
        if (remaining.isNotEmpty()) {
            result.add("Прочее" to remaining)
        }
        return result
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildHyperOsTile(
        tile: TileItem,
        liveStates: LiveSystemStates,
        accentColor: Int,
        tileShape: TileShape,
        compact: Boolean,
        dnsConfig: DnsConfig,
        longPressEnabled: Boolean
    ): View {
        val isActive = liveStates.isActive(tile.actionType)
        val isApp = tile.actionType == TileActionType.APP_LAUNCH && !tile.packageName.isNullOrBlank()
        val desiredSize = when {
            isCoverScreen && compact -> dp(46)
            isCoverScreen -> dp(50)
            else -> dp(58)
        }
        val fixedCornerRadius = when (tileShape) {
            TileShape.CIRCLE -> desiredSize / 2f
            TileShape.PILL -> dp(20).toFloat()
            TileShape.ROUNDED -> dp(14).toFloat()
        }

        val wrapper = LinearLayout(displayContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }

        val iconHolder = object : FrameLayout(displayContext) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val maxWidth = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
                    desiredSize
                } else {
                    MeasureSpec.getSize(widthMeasureSpec)
                }
                val size = minOf(desiredSize, maxWidth).coerceAtLeast(dp(36))
                val exact = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
                super.onMeasure(exact, exact)
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                desiredSize
            )
            background = GradientDrawable().apply {
                setColor(
                    when {
                        isApp -> Color.argb(60, 255, 255, 255)
                        isActive -> Color.rgb(242, 244, 248) // Crisp HyperOS white active circle
                        else -> Color.argb(215, 44, 47, 55) // Deep HyperOS charcoal inactive circle
                    }
                )
                if (tileShape == TileShape.CIRCLE) {
                    shape = GradientDrawable.OVAL
                } else {
                    this.cornerRadius = fixedCornerRadius
                }
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    if (tileShape == TileShape.CIRCLE) {
                        outline.setOval(0, 0, view.width, view.height)
                    } else {
                        outline.setRoundRect(0, 0, view.width, view.height, fixedCornerRadius)
                    }
                }
            }
        }

        val iconView = ImageView(displayContext).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        val appDrawable = if (isApp) {
            runCatching {
                displayContext.packageManager.getApplicationIcon(tile.packageName!!)
            }.getOrNull()
        } else {
            null
        }

        if (appDrawable != null) {
            iconView.setImageDrawable(appDrawable)
            iconView.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        } else {
            val drawable = ContextCompat.getDrawable(displayContext, iconResFor(tile.actionType))?.mutate()
            drawable?.setTint(if (isActive) accentColor else Color.rgb(242, 245, 250))
            iconView.setImageDrawable(drawable)
            val iconPx = if (compact) dp(24) else dp(26)
            iconView.layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
        }

        iconHolder.addView(iconView)

        val label = TextView(displayContext).apply {
            text = if (tile.actionType == TileActionType.PRIVATE_DNS) {
                "DNS · ${liveStates.dnsStatus.shortLabel}"
            } else {
                tile.title
            }
            setTextColor(Color.argb(235, 238, 242, 248))
            textSize = if (compact) 10.5f else 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(5), dp(2), 0)
        }

        wrapper.addView(iconHolder)
        wrapper.addView(label)

        wrapper.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.alpha = 0.72f
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.alpha = 1f
            }
            false
        }

        wrapper.setOnClickListener {
            val closesPanel = tile.actionType == TileActionType.WIFI_DIRECT ||
                tile.actionType == TileActionType.HOTSPOT ||
                tile.actionType == TileActionType.APP_LAUNCH ||
                tile.actionType == TileActionType.SCREENSHOT ||
                tile.actionType == TileActionType.SCREEN_RECORD
            SystemActionExecutor.executePrimary(displayContext, tile, dnsConfig, displayId)
            if (closesPanel) {
                dismiss()
            } else {
                handler.postDelayed({ refreshInPlace() }, 240L)
            }
        }

        if (longPressEnabled) {
            wrapper.setOnLongClickListener {
                val handled = SystemActionExecutor.executeLongPress(displayContext, tile, displayId)
                if (handled) dismiss()
                handled
            }
        }

        return wrapper
    }

    private fun refreshInPlace() {
        if (rootView == null) return
        dismiss(notifyCallback = false)
        show()
    }

    fun dismiss(notifyCallback: Boolean = true) {
        val view = rootView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
        rootView = null
        if (notifyCallback) onDismissed()
    }

    @DrawableRes
    private fun iconResFor(type: TileActionType): Int = when (type) {
        TileActionType.WIFI -> R.drawable.ic_tile_wifi
        TileActionType.MOBILE_DATA -> R.drawable.ic_tile_mobile_data
        TileActionType.BLUETOOTH -> R.drawable.ic_tile_bluetooth
        TileActionType.HOTSPOT -> R.drawable.ic_tile_hotspot
        TileActionType.PRIVATE_DNS -> R.drawable.ic_tile_dns
        TileActionType.WIFI_DIRECT -> R.drawable.ic_tile_wifi_direct
        TileActionType.FLASHLIGHT -> R.drawable.ic_tile_flashlight
        TileActionType.AIRPLANE -> R.drawable.ic_tile_airplane
        TileActionType.NFC -> R.drawable.ic_tile_nfc
        TileActionType.AUTO_BRIGHTNESS, TileActionType.BRIGHTNESS_CYCLE -> R.drawable.ic_tile_brightness
        TileActionType.SOUND_MODE -> R.drawable.ic_tile_sound
        TileActionType.VIBRATE -> R.drawable.ic_tile_vibrate
        TileActionType.MEDIA_PLAYER -> R.drawable.ic_tile_media
        TileActionType.SCREENSHOT -> R.drawable.ic_tile_screenshot
        TileActionType.SCREEN_RECORD -> R.drawable.ic_tile_record
        TileActionType.READING_MODE -> R.drawable.ic_tile_reading
        TileActionType.BATTERY_SAVER -> R.drawable.ic_tile_battery
        TileActionType.AUTO_ROTATE -> R.drawable.ic_tile_rotate
        TileActionType.APP_LAUNCH -> R.drawable.ic_tile_app
    }
}

private class HyperOsPillSlider(
    context: Context,
    label: String,
    @DrawableRes iconRes: Int,
    initialValue: Float,
    private val minValue: Float = 0f,
    private val onValueChange: (Float) -> Unit
) : View(context) {

    private var value: Float = initialValue.coerceIn(minValue, 1f)

    init {
        contentDescription = label
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = SeekBar::class.java.name
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_PERCENT,
            minValue * 100f,
            100f,
            value * 100f
        )
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val next = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> (value + 0.1f).coerceIn(minValue, 1f)
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> (value - 0.1f).coerceIn(minValue, 1f)
            AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id -> {
                val pct = arguments?.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value * 100f)
                    ?: (value * 100f)
                (pct / 100f).coerceIn(minValue, 1f)
            }
            else -> return super.performAccessibilityAction(action, arguments)
        }
        if (next != value) {
            value = next
            onValueChange(value)
            invalidate()
            sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
        }
        return true
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(205, 44, 48, 56)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 243, 248)
    }
    private val rect = RectF()
    private val iconDrawable = ContextCompat.getDrawable(context, iconRes)?.mutate()
    private val density = context.resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = h / 2f

        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, radius, radius, trackPaint)

        val fillWidth = (w * value).coerceAtLeast(h)
        rect.set(0f, 0f, fillWidth, h)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        iconDrawable?.let { drawable ->
            val iconSize = (20 * density).roundToInt()
            val left = ((h - iconSize) / 2f).roundToInt()
            val top = ((h - iconSize) / 2f).roundToInt()
            drawable.setTint(Color.rgb(28, 32, 40))
            drawable.setBounds(left, top, left + iconSize, top + iconSize)
            drawable.draw(canvas)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val next = (event.x / width.coerceAtLeast(1)).coerceIn(minValue, 1f)
                if (next != value) {
                    value = next
                    onValueChange(value)
                    invalidate()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
