package com.solumcrabro.tiledeck.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.solumcrabro.tiledeck.TileDeckApp
import com.solumcrabro.tiledeck.data.ScreenProfile
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.data.TileItem
import com.solumcrabro.tiledeck.data.TileShape
import com.solumcrabro.tiledeck.system.LiveSystemStates
import com.solumcrabro.tiledeck.system.SystemActionExecutor
import kotlin.math.roundToInt

class DeckOverlayController(
    private val displayContext: Context,
    private val windowManager: WindowManager,
    private val displayId: Int,
    private val isCoverScreen: Boolean,
    private val onDismissed: () -> Unit
) {

    private var rootView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private val density = displayContext.resources.displayMetrics.density

    private fun dp(value: Int): Int = (value * density).roundToInt()

    fun show() {
        val state = TileDeckApp.instance.repository.state.value
        val profile = if (isCoverScreen) ScreenProfile.COVER else ScreenProfile.INNER
        val layoutConfig = state.configFor(profile)
        val appearance = state.appearance
        val liveStates = SystemActionExecutor.readLiveStates(displayContext)

        val backdropAlpha = (appearance.glassOpacity.coerceIn(0.45f, 0.96f) * 235).toInt()
        val accentColor = appearance.accentPalette.primaryHex.toInt()
        val cardRadius = when (appearance.tileShape) {
            TileShape.CIRCLE -> dp(28).toFloat()
            TileShape.PILL -> dp(24).toFloat()
            TileShape.ROUNDED -> dp(18).toFloat()
        }

        val root = FrameLayout(displayContext).apply {
            setBackgroundColor(Color.argb(backdropAlpha, 12, 16, 24))
            setOnClickListener { dismiss() }
        }

        val panel = LinearLayout(displayContext).apply {
            orientation = LinearLayout.VERTICAL
            val padH = if (isCoverScreen) dp(12) else dp(18)
            val padTop = if (isCoverScreen) dp(14) else dp(44)
            val padBottom = if (isCoverScreen && state.coverSettings.avoidCameraCutout) dp(42) else dp(24)
            setPadding(padH, padTop, padH, padBottom)
            isClickable = true
        }

        // Header row
        val header = LinearLayout(displayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), dp(10))
        }
        val titleView = TextView(displayContext).apply {
            text = if (isCoverScreen) "TileDeck · Внешний" else "TileDeck"
            setTextColor(Color.WHITE)
            textSize = if (isCoverScreen) 15f else 18f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hintView = TextView(displayContext).apply {
            text = "Удержание → настройки"
            setTextColor(Color.argb(170, 210, 224, 245))
            textSize = 11f
            setPadding(0, 0, dp(10), 0)
        }
        val closeBtn = TextView(displayContext).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.argb(46, 255, 255, 255))
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            setOnClickListener { dismiss() }
        }
        header.addView(titleView)
        if (!isCoverScreen) header.addView(hintView)
        header.addView(closeBtn)
        panel.addView(header)

        // Optional Brightness & Volume Sliders
        if (layoutConfig.showSliders) {
            panel.addView(
                buildSliderCard(
                    label = "Яркость",
                    initial = liveStates.brightnessFraction,
                    accentColor = accentColor,
                    onChange = { SystemActionExecutor.setBrightness(displayContext, it) }
                )
            )
            panel.addView(
                buildSliderCard(
                    label = "Громкость",
                    initial = liveStates.volumeFraction,
                    accentColor = accentColor,
                    onChange = { SystemActionExecutor.setMediaVolume(displayContext, it) }
                )
            )
        }

        // Scrollable tile grid
        val scroll = ScrollView(displayContext).apply {
            isVerticalScrollBarEnabled = false
        }
        val activeTiles = layoutConfig.activeTileIds.mapNotNull { state.tileById(it) }
        val columns = if (isCoverScreen && layoutConfig.compactMode) 4 else layoutConfig.gridColumns.coerceIn(3, 4)

        val grid = GridLayout(displayContext).apply {
            columnCount = columns
            useDefaultMargins = false
        }

        activeTiles.forEach { tile ->
            val tileView = buildTileButton(
                tile = tile,
                liveStates = liveStates,
                accentColor = accentColor,
                cardRadius = cardRadius,
                compact = isCoverScreen && layoutConfig.compactMode,
                dnsConfig = state.dnsConfig,
                longPressEnabled = state.coverSettings.longPressOpensSettings
            )
            val lp = GridLayout.LayoutParams().apply {
                width = 0
                height = if (isCoverScreen && layoutConfig.compactMode) dp(64) else dp(78)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(tileView, lp)
        }

        scroll.addView(grid)
        panel.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            panel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            dimAmount = 0.35f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = dp(24)
            }
        }

        runCatching {
            windowManager.addView(root, params)
            rootView = root
        }
    }

    private fun buildSliderCard(
        label: String,
        initial: Float,
        accentColor: Int,
        onChange: (Float) -> Unit
    ): View {
        val container = LinearLayout(displayContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.argb(38, 255, 255, 255))
                cornerRadius = dp(16).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val title = TextView(displayContext).apply {
            text = label
            setTextColor(Color.argb(220, 240, 246, 255))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val seekBar = SeekBar(displayContext).apply {
            max = 100
            progress = (initial * 100).roundToInt().coerceIn(0, 100)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) onChange(value / 100f)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) = Unit
                override fun onStopTrackingTouch(sb: SeekBar?) = Unit
            })
        }
        seekBar.thumb?.setTint(accentColor)
        seekBar.progressDrawable?.setTint(accentColor)

        container.addView(title)
        container.addView(seekBar)
        return container
    }

    private fun buildTileButton(
        tile: TileItem,
        liveStates: LiveSystemStates,
        accentColor: Int,
        cardRadius: Float,
        compact: Boolean,
        dnsConfig: com.solumcrabro.tiledeck.data.DnsConfig,
        longPressEnabled: Boolean
    ): View {
        val isActive = liveStates.isActive(tile.actionType)
        val tileCard = LinearLayout(displayContext).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                setColor(if (isActive) accentColor else Color.argb(44, 255, 255, 255))
                cornerRadius = cardRadius
                setStroke(dp(1), Color.argb(if (isActive) 80 else 36, 255, 255, 255))
            }
        }

        val badge = TextView(displayContext).apply {
            text = tileShortSymbol(tile.actionType)
            setTextColor(Color.WHITE)
            textSize = if (compact) 13f else 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val label = TextView(displayContext).apply {
            text = if (tile.actionType == TileActionType.PRIVATE_DNS) {
                "DNS · ${liveStates.dnsStatus.shortLabel}"
            } else {
                tile.title
            }
            setTextColor(Color.WHITE)
            textSize = if (compact) 10f else 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, dp(3), 0, 0)
        }

        tileCard.addView(badge)
        tileCard.addView(label)

        tileCard.setOnClickListener {
            val closesPanel = tile.actionType == TileActionType.WIFI_DIRECT ||
                tile.actionType == TileActionType.HOTSPOT ||
                tile.actionType == TileActionType.APP_LAUNCH ||
                tile.actionType == TileActionType.SCREENSHOT ||
                tile.actionType == TileActionType.SCREEN_RECORD
            SystemActionExecutor.executePrimary(displayContext, tile, dnsConfig, displayId)
            if (closesPanel) {
                dismiss()
            } else {
                handler.postDelayed({ refreshInPlace() }, 260L)
            }
        }

        if (longPressEnabled) {
            tileCard.setOnLongClickListener {
                val handled = SystemActionExecutor.executeLongPress(displayContext, tile, displayId)
                if (handled) dismiss()
                handled
            }
        }

        return tileCard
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

    private fun tileShortSymbol(type: TileActionType): String = when (type) {
        TileActionType.WIFI -> "Wi‑Fi"
        TileActionType.MOBILE_DATA -> "4G/5G"
        TileActionType.BLUETOOTH -> "BT"
        TileActionType.HOTSPOT -> "AP"
        TileActionType.PRIVATE_DNS -> "DNS"
        TileActionType.WIFI_DIRECT -> "P2P"
        TileActionType.FLASHLIGHT -> "Свет"
        TileActionType.AIRPLANE -> "Полёт"
        TileActionType.NFC -> "NFC"
        TileActionType.AUTO_BRIGHTNESS -> "Авто"
        TileActionType.BRIGHTNESS_CYCLE -> "Ярк."
        TileActionType.SOUND_MODE -> "Звук"
        TileActionType.VIBRATE -> "Вибро"
        TileActionType.MEDIA_PLAYER -> "▶‖"
        TileActionType.SCREENSHOT -> "Скрин"
        TileActionType.SCREEN_RECORD -> "REC"
        TileActionType.READING_MODE -> "Чтен."
        TileActionType.BATTERY_SAVER -> "Эко"
        TileActionType.AUTO_ROTATE -> "Пов."
        TileActionType.APP_LAUNCH -> "APP"
    }
}
