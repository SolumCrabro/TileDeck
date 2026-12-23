package com.solumcrabro.tiledeck

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solumcrabro.tiledeck.system.ShizukuHelper
import com.solumcrabro.tiledeck.ui.TileDeckViewModel
import com.solumcrabro.tiledeck.ui.components.HyperBackground
import com.solumcrabro.tiledeck.ui.screens.AddTileScreen
import com.solumcrabro.tiledeck.ui.screens.CategoriesScreen
import com.solumcrabro.tiledeck.ui.screens.SettingsScreen
import com.solumcrabro.tiledeck.ui.screens.ShadeSetupScreen
import com.solumcrabro.tiledeck.ui.theme.HyperBgMid
import com.solumcrabro.tiledeck.ui.theme.HyperTextSecondary
import com.solumcrabro.tiledeck.ui.theme.TileDeckTheme
import rikka.shizuku.Shizuku

private data class NavTab(val label: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {

    private var onShizukuChanged: (() -> Unit)? = null

    private val shizukuListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == ShizukuHelper.PERMISSION_REQUEST_CODE) {
            onShizukuChanged?.invoke()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuListener) }

        setContent {
            val vm: TileDeckViewModel = viewModel()
            onShizukuChanged = { vm.refreshSystemStatus() }
            TileDeckRoot(vm = vm)
        }
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuListener) }
        super.onDestroy()
    }
}

@Composable
private fun TileDeckRoot(vm: TileDeckViewModel) {
    val state by vm.state.collectAsState()
    val selectedProfile by vm.selectedProfile.collectAsState()
    val permissions by vm.permissions.collectAsState()
    val liveStates by vm.liveStates.collectAsState()
    val installedApps by vm.installedApps.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTab by rememberSaveable { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(vm.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Резервная копия сохранена", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) vm.importBackupJson(text)
            }
        }
    }

    val tabs = listOf(
        NavTab("Шторка", Icons.Rounded.DashboardCustomize),
        NavTab("Добавить", Icons.Rounded.AddCircleOutline),
        NavTab("Блоки", Icons.Rounded.Category),
        NavTab("Настройки", Icons.Rounded.Settings)
    )

    TileDeckTheme(
        accentPalette = state.appearance.accentPalette,
        darkTheme = state.appearance.darkTheme
    ) {
        HyperBackground(accentPalette = state.appearance.accentPalette) {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    NavigationBar(
                        containerColor = HyperBgMid.copy(alpha = 0.94f),
                        contentColor = Color.White
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = currentTab == index,
                                onClick = { currentTab = index },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = Color.White,
                                    unselectedIconColor = HyperTextSecondary,
                                    unselectedTextColor = HyperTextSecondary,
                                    indicatorColor = Color(state.appearance.accentPalette.primaryHex).copy(alpha = 0.28f)
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        0 -> ShadeSetupScreen(
                            state = state,
                            selectedProfile = selectedProfile,
                            liveStates = liveStates,
                            onSelectProfile = vm::selectProfile,
                            onMoveTile = { from, to -> vm.moveTile(selectedProfile, from, to) },
                            onHideTile = { id -> vm.hideTile(selectedProfile, id) },
                            onShowTile = { id -> vm.showTile(selectedProfile, id) },
                            onToggleSliders = { vm.setShowSliders(selectedProfile, it) },
                            onToggleCompact = { vm.setCompactMode(selectedProfile, it) },
                            onToggleSmartHub = { vm.setSmartHub(selectedProfile, it) },
                            onOpenCategories = { currentTab = 2 },
                            onOpenAddTile = { currentTab = 1 },
                            onOpenSettings = { currentTab = 3 },
                            onPreviewOverlay = { vm.previewLiveOverlay(selectedProfile) }
                        )

                        1 -> AddTileScreen(
                            state = state,
                            selectedProfile = selectedProfile,
                            installedApps = installedApps,
                            onShowTile = { id -> vm.showTile(selectedProfile, id) },
                            onAddAppTile = { app -> vm.addAppTile(selectedProfile, app) },
                            onRequestAddNativeTile = vm::requestAddNativeTile
                        )

                        2 -> CategoriesScreen(
                            state = state,
                            onCreateCategory = vm::addCategory,
                            onDeleteCategory = vm::deleteCategory,
                            onMoveCategory = vm::moveCategory,
                            onAssignTileToCategory = vm::assignTileToCategory
                        )

                        3 -> SettingsScreen(
                            state = state,
                            permissions = permissions,
                            liveStates = liveStates,
                            installedApps = installedApps,
                            onSetTileShape = vm::setTileShape,
                            onSetGlassOpacity = vm::setGlassOpacity,
                            onSetAccentPalette = vm::setAccentPalette,
                            onSetDarkTheme = vm::setDarkTheme,
                            onSetCoverEnabled = vm::setCoverEnabled,
                            onSetCoverTriggerMode = vm::setCoverTriggerMode,
                            onSetLongPressOpensSettings = vm::setLongPressOpensSettings,
                            onSetAvoidCameraCutout = vm::setAvoidCameraCutout,
                            onAddDnsHost = vm::addDnsHost,
                            onSelectDnsHost = vm::selectDnsHost,
                            onRemoveDnsHost = vm::removeDnsHost,
                            onCycleDnsNow = vm::cycleDnsNow,
                            onAddAutomationRule = vm::addAutomationRule,
                            onSetAutomationRuleEnabled = vm::setAutomationRuleEnabled,
                            onDeleteAutomationRule = vm::deleteAutomationRule,
                            onGrantSecureViaShizuku = vm::grantSecureSettingsViaShizuku,
                            onExportBackup = { exportLauncher.launch("tiledeck-backup.json") },
                            onImportBackup = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            onRefreshStatus = vm::refreshSystemStatus
                        )
                    }
                }
            }
        }
    }
}
