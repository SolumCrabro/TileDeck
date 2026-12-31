package com.solumcrabro.tiledeck

import com.solumcrabro.tiledeck.data.AccentPalette
import com.solumcrabro.tiledeck.data.AutomationActionType
import com.solumcrabro.tiledeck.data.AutomationRule
import com.solumcrabro.tiledeck.data.CoverTriggerMode
import com.solumcrabro.tiledeck.data.DefaultDeckFactory
import com.solumcrabro.tiledeck.data.DnsMode
import com.solumcrabro.tiledeck.data.TileActionType
import com.solumcrabro.tiledeck.data.TileDeckJsonCodec
import com.solumcrabro.tiledeck.data.TileItem
import com.solumcrabro.tiledeck.data.TileShape
import com.solumcrabro.tiledeck.system.AutomationEngine
import com.solumcrabro.tiledeck.system.PrivateDnsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileDeckUnitTest {

    @Test
    fun defaultDeckHasValidInnerAndCoverProfiles() {
        val state = DefaultDeckFactory.create()
        val tileIds = state.tiles.map { it.id }.toSet()

        assertTrue(state.innerConfig.activeTileIds.all { it in tileIds })
        assertTrue(state.coverConfig.activeTileIds.all { it in tileIds })
        assertTrue("tile_dns" in state.innerConfig.activeTileIds)
        assertTrue("tile_wifi_direct" in state.innerConfig.activeTileIds)
        assertTrue("tile_dns" in state.coverConfig.activeTileIds)
        assertTrue("tile_wifi_direct" in state.coverConfig.activeTileIds)
    }

    @Test
    fun jsonCodecRoundTripPreservesAllSettings() {
        val base = DefaultDeckFactory.create()
        val customApp = TileItem(
            id = "tile_app_org_telegram_messenger",
            title = "Telegram",
            subtitle = "Запуск приложения",
            actionType = TileActionType.APP_LAUNCH,
            packageName = "org.telegram.messenger",
            categoryId = "cat_connectivity",
            appSlotIndex = 1
        )
        val modified = base.copy(
            tiles = base.tiles + customApp,
            appearance = base.appearance.copy(
                tileShape = TileShape.CIRCLE,
                glassOpacity = 0.78f,
                accentPalette = AccentPalette.EMERALD
            ),
            coverSettings = base.coverSettings.copy(
                triggerMode = CoverTriggerMode.DOUBLE_SWIPE_DOWN,
                longPressOpensSettings = true
            ),
            dnsConfig = base.dnsConfig.copy(
                hostnames = listOf("dns.adguard-dns.com", "custom.dns.local"),
                selectedHostIndex = 1
            )
        )

        val encoded = TileDeckJsonCodec.encode(modified)
        val decoded = TileDeckJsonCodec.decode(encoded)

        assertEquals(modified.tiles.size, decoded.tiles.size)
        assertEquals(customApp, decoded.appTileForSlot(1))
        assertEquals(TileShape.CIRCLE, decoded.appearance.tileShape)
        assertEquals(AccentPalette.EMERALD, decoded.appearance.accentPalette)
        assertEquals(0.78f, decoded.appearance.glassOpacity, 0.001f)
        assertEquals(CoverTriggerMode.DOUBLE_SWIPE_DOWN, decoded.coverSettings.triggerMode)
        assertEquals("custom.dns.local", decoded.dnsConfig.activeHostname)
    }

    @Test(expected = IllegalArgumentException::class)
    fun strictDecodeRejectsUnrelatedJson() {
        TileDeckJsonCodec.decode("""{"foo":"bar"}""", strict = true)
    }

    @Test
    fun automationRulesRoundTripAndHelpersWork() {
        val rule = AutomationRule(
            id = "rule_gemini_dns",
            appPackage = "com.google.android.apps.bard",
            appLabel = "Gemini",
            actionType = AutomationActionType.PRIVATE_DNS,
            targetValue = "hostname:dns.adguard-dns.com",
            restoreOnExit = true,
            revertDelaySeconds = 45,
            enabled = true
        )
        val state = DefaultDeckFactory.create().copy(automationRules = listOf(rule))
        val decoded = TileDeckJsonCodec.decode(TileDeckJsonCodec.encode(state), strict = true)

        assertEquals(1, decoded.automationRules.size)
        val restored = decoded.automationRules.first()
        assertEquals("com.google.android.apps.bard", restored.appPackage)
        assertEquals(AutomationActionType.PRIVATE_DNS, restored.actionType)
        assertEquals("hostname:dns.adguard-dns.com", restored.targetValue)
        assertEquals(45, restored.revertDelaySeconds)
        assertTrue(AutomationEngine.isTransientPackage("com.android.systemui", "com.solumcrabro.tiledeck"))
        assertTrue(AutomationEngine.isTransientPackage("com.google.android.inputmethod.latin", "com.solumcrabro.tiledeck"))
        assertEquals("dns.adguard-dns.com", AutomationEngine.describeTarget(AutomationActionType.PRIVATE_DNS, "hostname:dns.adguard-dns.com"))
        assertEquals("30 сек", AutomationEngine.formatDelay(30))
        assertEquals("2 мин", AutomationEngine.formatDelay(120))

        // Gemini launcher stub (bard) hands off UI to Google app (googlequicksearchbox / RobinActivity)
        val inGeminiAfterStub = AutomationEngine.nextGeminiSessionState(false, AutomationEngine.GEMINI_STUB_PACKAGE, "")
        assertTrue(inGeminiAfterStub)
        val inGeminiRobin = AutomationEngine.nextGeminiSessionState(
            false,
            AutomationEngine.GOOGLE_APP_PACKAGE,
            "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity"
        )
        assertTrue(inGeminiRobin)
        assertTrue(
            AutomationEngine.matchesAppRule(
                AutomationEngine.GEMINI_STUB_PACKAGE,
                AutomationEngine.GOOGLE_APP_PACKAGE,
                "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity",
                inGeminiRobin
            )
        )
        val stillInGeminiDialog = AutomationEngine.nextGeminiSessionState(
            inGeminiRobin,
            AutomationEngine.GOOGLE_APP_PACKAGE,
            "android.widget.FrameLayout"
        )
        assertTrue(stillInGeminiDialog)
        val leftGeminiToChrome = AutomationEngine.nextGeminiSessionState(
            stillInGeminiDialog,
            "com.android.chrome",
            "org.chromium.chrome.browser.ChromeTabbedActivity"
        )
        assertTrue(!leftGeminiToChrome)

        // Gemini rule takes precedence over a later Google app rule for the same action
        val geminiRule = AutomationRule(
            id = "r_gemini",
            appPackage = AutomationEngine.GEMINI_STUB_PACKAGE,
            appLabel = "Gemini",
            actionType = AutomationActionType.PRIVATE_DNS,
            targetValue = "hostname:dns.adguard-dns.com"
        )
        val googleRule = AutomationRule(
            id = "r_google",
            appPackage = AutomationEngine.GOOGLE_APP_PACKAGE,
            appLabel = "Google",
            actionType = AutomationActionType.PRIVATE_DNS,
            targetValue = "opportunistic"
        )
        val selected = AutomationEngine.selectMatchingRules(
            listOf(geminiRule, googleRule),
            AutomationEngine.GOOGLE_APP_PACKAGE,
            "com.google.android.apps.search.assistant.surfaces.voice.robin.main.MainActivity",
            inGeminiSession = true
        )
        assertEquals("r_gemini", selected[AutomationActionType.PRIVATE_DNS]?.id)
    }

    @Test
    fun privateDnsCycleTransitionsCorrectly() {
        assertEquals(DnsMode.OPPORTUNISTIC, PrivateDnsController.nextMode(DnsMode.OFF))
        assertEquals(DnsMode.HOSTNAME, PrivateDnsController.nextMode(DnsMode.OPPORTUNISTIC))
        assertEquals(DnsMode.OFF, PrivateDnsController.nextMode(DnsMode.HOSTNAME))
        assertEquals(DnsMode.OFF, DnsMode.fromSystemValue("off"))
        assertEquals(DnsMode.HOSTNAME, DnsMode.fromSystemValue("hostname"))
        assertEquals(DnsMode.OPPORTUNISTIC, DnsMode.fromSystemValue("opportunistic"))
        assertEquals(DnsMode.OPPORTUNISTIC, DnsMode.fromSystemValue(null))
    }
}
