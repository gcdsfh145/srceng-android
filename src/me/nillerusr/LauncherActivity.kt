package me.nillerusr

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.valvesoftware.ValveActivity2
import com.valvesoftware.source.BuildConfig
import com.valvesoftware.source.R
import java.io.File
import org.libsdl.app.SDLActivity

// ── Game data model ────────────────────────────────────────────────

data class GameInfo(
    val id: String,
    val name: String,
    val directory: String,
    val isInstalled: Boolean,
    val isMod: Boolean
)

data class MapInfo(
    val name: String,
    val gameDir: String,
    val gameName: String,
    val path: String
)

// ── Navigation ──────────────────────────────────────────────────────

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    GAMES(R.string.srceng_tab_games, Icons.Filled.PlayArrow),
    CAMPAIGN(R.string.srceng_tab_campaign, Icons.Filled.Star),
    SETTINGS(R.string.srceng_tab_settings, Icons.Filled.Settings),
    ABOUT(R.string.srceng_tab_about, Icons.Filled.Info)
}

// ── Activity ────────────────────────────────────────────────────────

class LauncherActivity : ComponentActivity() {
    companion object {
        private const val REQUEST_PERMISSIONS = 42
        private const val REQUEST_NOTIFICATION_PERMISSION = 43

        @JvmField
        var PKG_NAME: String = "com.valvesoftware.source"

        @JvmStatic
        fun getDefaultDir(): String {
            val dir = Environment.getExternalStorageDirectory()
            return if (dir == null || !dir.exists()) "/sdcard/" else dir.path
        }

        @JvmStatic
        fun getAndroidDataDir(): String {
            val path = "${getDefaultDir()}/Android/data/$PKG_NAME/files"
            FileCompat.mkdirs(path)
            return path
        }
    }

    private lateinit var preferences: SharedPreferences

    // State
    private var commandLine by mutableStateOf("")
    private var environment by mutableStateOf("")
    private var gamePath by mutableStateOf("")
    private var selectedTab by mutableStateOf(Tab.GAMES)
    private var showAbout by mutableStateOf(false)
    private var storageSettingsRequested = false
    private var permissionRequested = false
    private var detectedGames by mutableStateOf<List<GameInfo>>(emptyList())
    private var detectedMaps by mutableStateOf<List<MapInfo>>(emptyList())

    // Settings toggles
    private var touchControls by mutableStateOf(true)
    private var immersiveMode by mutableStateOf(true)
    private var volumeButtons by mutableStateOf(false)
    private var uiStyle by mutableStateOf(UiStyle.FLOW)
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var gpuDriver by mutableStateOf(
        if (ValveActivity2.isQualcommAdreno()) GpuDriver.TURNIP else GpuDriver.SYSTEM
    )

    private val directoryPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        gamePath = preferences.getString("gamepath", gamePath) ?: gamePath
        refreshGames()
    }

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Audio, notifications and Bluetooth are best-effort: a denial must never block
        // launching or re-prompt. Only storage really matters.
        maybeRequestStorageAccess()
    }

    // ── Lifecycle ───────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PKG_NAME = packageName
        preferences = getSharedPreferences("mod", MODE_PRIVATE)
        loadSettings()
        refreshGames()

        enableEdgeToEdge()
        setContent {
            AppTheme(uiStyle = uiStyle, themeMode = themeMode) {
                LauncherMainScreen(
                    selectedTab = selectedTab,
                    games = detectedGames,
                    maps = detectedMaps,
                    commandLine = commandLine,
                    environment = environment,
                    gamePath = gamePath,
                    touchControls = touchControls,
                    immersiveMode = immersiveMode,
                    volumeButtons = volumeButtons,
                    uiStyle = uiStyle,
                    themeMode = themeMode,
                    gpuDriver = gpuDriver,
                    showAbout = showAbout,
                    onTabSelected = { selectedTab = it },
                    onCommandLineChange = { commandLine = it; saveSettings() },
                    onEnvironmentChange = { environment = it; saveSettings() },
                    onGamePathChange = { gamePath = it; saveSettings() },
                    onTouchControlsChange = { touchControls = it; saveSettings() },
                    onImmersiveModeChange = { immersiveMode = it; saveSettings() },
                    onVolumeButtonsChange = { volumeButtons = it; saveSettings() },
                    onUiStyleChange = { uiStyle = it; saveSettings() },
                    onThemeModeChange = { themeMode = it; saveSettings() },
                    onGpuDriverChange = { gpuDriver = it; saveSettings() },
                    onChooseDirectory = {
                        directoryPicker.launch(Intent(this, DirchActivity::class.java))
                    },
                    onRefreshGames = ::refreshGames,
                    onLaunch = { gameDir ->
                        startSourceWithGame(gameDir)
                    },
                    onPlayMap = { map ->
                        startSourceWithGame(map.gameDir, map.name)
                    },
                    onAbout = { showAbout = true },
                    onDismissAbout = { showAbout = false }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshGames()

        // Returning from the "All files access" settings screen: clear the
        // one-shot flag once access has actually been granted.
        if (storageSettingsRequested && hasStorageAccess()) {
            storageSettingsRequested = false
        }

        if (hasAllRequiredPermissions() && !needsBluetoothPermission()) return

        // Ask once on resume, including after an update with storage already granted.
        if (!permissionRequested) {
            permissionRequested = true
            requestMissingPermissions()
        }
    }

    override fun onPause() {
        saveSettings()
        super.onPause()
    }

    // ── Settings persistence ────────────────────────────────────────

    private fun loadSettings() {
        commandLine = preferences.getString("argv", "-console") ?: "-console"
        environment = preferences.getString("env", "LIBGL_USEVBO=0") ?: "LIBGL_USEVBO=0"
        gamePath = preferences.getString("gamepath", "${getDefaultDir()}/srceng")
            ?: "${getDefaultDir()}/srceng"
        touchControls = preferences.getBoolean("touch_controls", true)
        immersiveMode = preferences.getBoolean("immersive_mode", true)
        volumeButtons = preferences.getBoolean("volume_buttons", false)
        val legacyTheme = preferences.getString("theme_mode", null)
        uiStyle = when (preferences.getString("ui_style", null)) {
            "FLOW" -> UiStyle.FLOW
            "MATERIAL" -> UiStyle.MATERIAL
            else -> UiStyle.FLOW
        }
        themeMode = try {
            ThemeMode.valueOf(legacyTheme ?: ThemeMode.SYSTEM.name)
        } catch (_: Exception) { ThemeMode.SYSTEM }
        val defaultDriverName = ValveActivity2.defaultGpuDriverName()
        gpuDriver = try {
            GpuDriver.valueOf(
                preferences.getString(ValveActivity2.DRIVER_PREF_KEY, defaultDriverName)
                    ?: defaultDriverName
            )
        } catch (_: Exception) {
            if (ValveActivity2.isQualcommAdreno()) GpuDriver.TURNIP else GpuDriver.SYSTEM
        }
    }

    private fun saveSettings(sync: Boolean = false) {
        if (!::preferences.isInitialized) return
        val editor = preferences.edit()
            .putString("argv", commandLine)
            .putString("gamepath", gamePath)
            .putString("env", environment)
            .putBoolean("touch_controls", touchControls)
            .putBoolean("immersive_mode", immersiveMode)
            .putBoolean("volume_buttons", volumeButtons)
            .putString("ui_style", uiStyle.name)
            .putString("theme_mode", themeMode.name)
            .putString(ValveActivity2.DRIVER_PREF_KEY, gpuDriver.name)
        if (sync) editor.commit() else editor.apply()
    }

    // ── Game detection ──────────────────────────────────────────────

    private val knownGames = mapOf(
        "hl2" to R.string.srceng_game_hl2,
        "hl2ep1" to R.string.srceng_game_hl2ep1,
        "hl2ep2" to R.string.srceng_game_hl2ep2,
        "portal" to R.string.srceng_game_portal,
        "hl1" to R.string.srceng_game_hl2,
        "cstrike" to R.string.srceng_game_hl2,
        "dod" to R.string.srceng_game_hl2,
        "tf2" to R.string.srceng_game_hl2,
    )

    private fun refreshGames() {
        detectedGames = detectGames()
        detectedMaps = detectMaps()
    }

    // Scans each installed game for loose custom maps (.bsp) so they can be
    // launched directly with "+map <name>" without typing any command.
    private fun detectMaps(): List<MapInfo> {
        val result = mutableListOf<MapInfo>()

        for (game in detectedGames) {
            val root = File(gamePath, game.directory)
            val mapDirs = listOf(
                File(root, "maps"),
                File(root, "download/maps"),
                File(root, "custom/maps"),
            )

            for (dir in mapDirs) {
                dir.listFiles { f: File -> f.isFile && f.extension.equals("bsp", ignoreCase = true) }
                    ?.sortedBy { it.name.lowercase() }
                    ?.forEach { f ->
                        result.add(
                            MapInfo(
                                name = f.nameWithoutExtension,
                                gameDir = game.directory,
                                gameName = game.name,
                                path = f.path
                            )
                        )
                    }
            }
        }

        return result.distinctBy { "${it.gameDir}/${it.name.lowercase()}" }
    }

    private fun detectGames(): List<GameInfo> {
        val root = File(gamePath)
        if (!root.isDirectory) return emptyList()

        val games = mutableListOf<GameInfo>()
        val mods = mutableListOf<GameInfo>()

        root.listFiles()
            ?.filter { it.isDirectory }
            ?.forEach { dir ->
                val hasGameInfo = File(dir, "gameinfo.txt").isFile
                val dirName = dir.name
                val nameRes = knownGames[dirName.lowercase()]

                if (nameRes != null) {
                    games.add(GameInfo(
                        id = dirName,
                        name = getString(nameRes),
                        directory = dirName,
                        isInstalled = hasGameInfo,
                        isMod = false
                    ))
                } else if (hasGameInfo) {
                    mods.add(GameInfo(
                        id = dirName,
                        name = dirName.replaceFirstChar { it.uppercase() },
                        directory = dirName,
                        isInstalled = true,
                        isMod = true
                    ))
                }
            }

        return (games + mods).sortedWith(
            compareByDescending<GameInfo> { it.isInstalled }
                .thenBy { it.name }
        )
    }

    // ── Launch ──────────────────────────────────────────────────────

    private fun startSourceWithGame(gameDir: String?, map: String? = null) {
        if (!hasAllRequiredPermissions()) {
            permissionRequested = false
            requestMissingPermissions()
            Toast.makeText(
                this,
                getString(R.string.srceng_perm_required),
                Toast.LENGTH_LONG
            ).show()
            return
        }
        saveSettings(sync = true)
        val intent = Intent(this, SDLActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("argv", commandLine)
            putExtra("env", environment)
            if (gameDir != null) {
                putExtra("gamedir", gameDir)
            }
            if (!map.isNullOrEmpty()) {
                putExtra("map", map)
            }
        }
        startActivity(intent)
    }

    // ── Permissions (unchanged from original) ───────────────────────

    // ── Storage model across the supported Android versions ─────────
    //
    //   * Android 7–9  (API 24–28): WRITE_EXTERNAL_STORAGE runtime permission.
    //   * Android 10   (API 29)   : same, plus requestLegacyExternalStorage.
    //   * Android 11+  (API 30+)  : WRITE_EXTERNAL_STORAGE is a no-op and can
    //                               report "denied" even after being granted.
    //                               Real file access comes from
    //                               MANAGE_EXTERNAL_STORAGE ("All files access").
    //   * Android 13+  (API 33+)  : READ/WRITE_EXTERNAL_STORAGE are ignored
    //                               entirely; RECORD_AUDIO and
    //                               POST_NOTIFICATIONS are runtime permissions.
    //
    // The engine reads arbitrary files below /storage/emulated/0/srceng, which
    // only "All files access" can grant on API 30+.

    /** True when the app can read/write the shared external storage the game needs. */
    private fun hasStorageAccess(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                Environment.isExternalStorageManager()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ->
                checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
            else -> true
        }
    }

    private fun needsBluetoothPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED

    /**
     * Runtime permissions that still need to be granted for this SDK level.
     * Storage itself is intentionally excluded on API 30+ because the platform
     * no longer honours WRITE_EXTERNAL_STORAGE there.
     */
    private fun missingRuntimePermissions(): MutableList<String> {
        val missing = mutableListOf<String>()

        // Android 12 changed paired Bluetooth device access to runtime
        // permissions. Without CONNECT the SDL HID bridge cannot enumerate
        // BLE controllers (including controllers already paired in Settings).
        if (needsBluetoothPermission()) {
            missing.add(Manifest.permission.BLUETOOTH_CONNECT)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.RECORD_AUDIO)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Legacy storage permission is only relevant before Android 11.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }

        return missing
    }

    // Storage is the only permission that actually gates launching.
    private fun hasAllRequiredPermissions(): Boolean = hasStorageAccess()

    private fun requestMissingPermissions() {
        val missing = missingRuntimePermissions()
        if (missing.isNotEmpty()) {
            runtimePermissionLauncher.launch(missing.toTypedArray())
            return
        }
        maybeRequestStorageAccess()
    }

    private fun maybeRequestStorageAccess() {
        if (hasStorageAccess()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !storageSettingsRequested) {
            storageSettingsRequested = true
            openAllFilesAccessSettings()
        }
        // On API < 30 the legacy permission is part of missingRuntimePermissions().
    }

    private fun openAllFilesAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            })
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Exception) {
                // Some OEM builds don't expose either intent; nothing else to do.
            }
        }
    }

    private object FileCompat {
        fun mkdirs(path: String) {
            try {
                java.io.File(path).mkdirs()
            } catch (_: SecurityException) {
                // Native code will report a more useful error if this path is unavailable.
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════
//  COMPOSABLES
// ══════════════════════════════════════════════════════════════════════

// ── Theme ──────────────────────────────────────────────────────────

enum class UiStyle { FLOW, MATERIAL }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class GpuDriver { SYSTEM, TURNIP }

val LocalUiStyle = staticCompositionLocalOf { UiStyle.FLOW }

@Composable
fun AppTheme(
    uiStyle: UiStyle = UiStyle.FLOW,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }
    val colorScheme = when (uiStyle) {
        UiStyle.FLOW -> if (darkTheme) flowDarkScheme() else flowLightScheme()
        UiStyle.MATERIAL -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }.getOrElse {
                if (darkTheme) srcEngDarkScheme() else srcEngLightScheme()
            }
        } else if (darkTheme) srcEngDarkScheme() else srcEngLightScheme()
    }
    val shapes = if (uiStyle == UiStyle.FLOW) {
        Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp),
        )
    } else {
        Shapes()
    }

    CompositionLocalProvider(LocalUiStyle provides uiStyle) {
        MaterialTheme(colorScheme = colorScheme, shapes = shapes, content = content)
    }
}

private fun srcEngDarkScheme() = darkColorScheme(
    primary = Color(0xFFFFA726),
    onPrimary = Color(0xFF271900),
    primaryContainer = Color(0xFF5D3A00),
    onPrimaryContainer = Color(0xFFFFDDB5),
    secondary = Color(0xFFFF7043),
    tertiary = Color(0xFF29B6F6),
    background = Color(0xFF101014),
    surface = Color(0xFF101014),
    surfaceVariant = Color(0xFF1E1E26),
    surfaceContainer = Color(0xFF1D1D24),
    surfaceContainerLow = Color(0xFF18181E),
    surfaceContainerHigh = Color(0xFF25252D),
    onSurface = Color(0xFFE8E8F0),
    onSurfaceVariant = Color(0xFFB0B0B8),
    outline = Color(0xFF3A3A45),
    outlineVariant = Color(0xFF2A2A35),
)

private fun srcEngLightScheme() = lightColorScheme(
    primary = Color(0xFFA53E00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBCA),
    onPrimaryContainer = Color(0xFF351000),
    secondary = Color(0xFF795548),
    tertiary = Color(0xFF2E6A8B),
    background = Color(0xFFFFF8F5),
    surface = Color(0xFFFFF8F5),
    surfaceContainer = Color(0xFFF7EDE9),
    surfaceContainerLow = Color(0xFFFCF2EE),
    surfaceContainerHigh = Color(0xFFF1E5E0),
    onSurface = Color(0xFF241A17),
    onSurfaceVariant = Color(0xFF766762),
    outline = Color(0xFFA08B83),
    outlineVariant = Color(0xFFEADBD5),
)

private fun flowLightScheme() = lightColorScheme(
    primary = Color(0xFF347FF0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF0A3267),
    secondary = Color(0xFF596579),
    tertiary = Color(0xFF23884C),
    background = Color(0xFFF6F6F6),
    surface = Color(0xFFF6F6F6),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color(0xFFEDEDED),
    onSurface = Color(0xFF121212),
    onSurfaceVariant = Color(0xFF747474),
    outline = Color(0xFFB7B7B7),
    outlineVariant = Color(0xFFE7E7E7),
)

private fun flowDarkScheme() = darkColorScheme(
    primary = Color(0xFF73A9FF),
    onPrimary = Color(0xFF002E68),
    primaryContainer = Color(0xFF19335D),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFB7C4DB),
    tertiary = Color(0xFF75DC9B),
    background = Color(0xFF090A0B),
    surface = Color(0xFF090A0B),
    surfaceContainer = Color(0xFF181A1C),
    surfaceContainerLow = Color(0xFF141618),
    surfaceContainerHigh = Color(0xFF222529),
    onSurface = Color(0xFFF4F4F2),
    onSurfaceVariant = Color(0xFFA1A4A8),
    outline = Color(0xFF686B70),
    outlineVariant = Color(0xFF292C30),
)

// ── Main screen ─────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LauncherMainScreen(
    selectedTab: Tab,
    games: List<GameInfo>,
    maps: List<MapInfo>,
    commandLine: String,
    environment: String,
    gamePath: String,
    touchControls: Boolean,
    immersiveMode: Boolean,
    volumeButtons: Boolean,
    uiStyle: UiStyle,
    themeMode: ThemeMode,
    gpuDriver: GpuDriver,
    showAbout: Boolean,
    onTabSelected: (Tab) -> Unit,
    onCommandLineChange: (String) -> Unit,
    onEnvironmentChange: (String) -> Unit,
    onGamePathChange: (String) -> Unit,
    onTouchControlsChange: (Boolean) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit,
    onVolumeButtonsChange: (Boolean) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onGpuDriverChange: (GpuDriver) -> Unit,
    onChooseDirectory: () -> Unit,
    onRefreshGames: () -> Unit,
    onLaunch: (String?) -> Unit,
    onPlayMap: (MapInfo) -> Unit,
    onAbout: () -> Unit,
    onDismissAbout: () -> Unit,
) {
    val fluidLayout = uiStyle == UiStyle.FLOW
    val topBarBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = if (fluidLayout) Modifier.nestedScroll(topBarBehavior.nestedScrollConnection) else Modifier,
        topBar = {
            if (fluidLayout) {
                LargeTopAppBar(
                    scrollBehavior = topBarBehavior,
                    title = {
                        Column {
                            Text(
                                stringResource(R.string.srceng_app_name),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                stringResource(if (selectedTab == Tab.GAMES) R.string.srceng_game_library else selectedTab.labelRes),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (selectedTab == Tab.GAMES || selectedTab == Tab.CAMPAIGN) {
                            IconButton(onClick = onRefreshGames) {
                                Icon(Icons.Filled.Refresh, stringResource(R.string.srceng_refresh))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(stringResource(selectedTab.labelRes), fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(R.string.srceng_app_name),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (fluidLayout) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = if (fluidLayout) 16.dp else 0.dp, vertical = if (fluidLayout) 8.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                if (fluidLayout) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(6.dp)) {
                            Tab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .selectable(selected = selected, role = Role.Tab, onClick = { onTabSelected(tab) })
                                        .heightIn(min = 62.dp)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.height(3.dp))
                                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall, color = tint, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                } else {
                    NavigationBar(
                        modifier = Modifier.fillMaxWidth(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Tab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { onTabSelected(tab) },
                                icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes), textAlign = TextAlign.Center) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (fluidLayout) 0.72f else 0.4f)
                                )
                            )
                        }
                    }
                    }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) { tab ->
                when (tab) {
                    Tab.GAMES -> GamesScreen(
                        games = games,
                        gamePath = gamePath,
                        onRefresh = onRefreshGames,
                        onLaunch = { dir -> onLaunch(dir) },
                        onChooseDirectory = onChooseDirectory
                    )
                    Tab.CAMPAIGN -> CampaignScreen(
                        maps = maps,
                        gamePath = gamePath,
                        onRefresh = onRefreshGames,
                        onPlayMap = onPlayMap,
                        onChooseDirectory = onChooseDirectory
                    )
                    Tab.SETTINGS -> SettingsScreen(
                        commandLine = commandLine,
                        environment = environment,
                        gamePath = gamePath,
                        touchControls = touchControls,
                        immersiveMode = immersiveMode,
                        volumeButtons = volumeButtons,
                        uiStyle = uiStyle,
                        gpuDriver = gpuDriver,
                        onCommandLineChange = onCommandLineChange,
                        onEnvironmentChange = onEnvironmentChange,
                        onGamePathChange = onGamePathChange,
                        onTouchControlsChange = onTouchControlsChange,
                        onImmersiveModeChange = onImmersiveModeChange,
                        onVolumeButtonsChange = onVolumeButtonsChange,
                        onUiStyleChange = onUiStyleChange,
                        onChooseDirectory = onChooseDirectory,
                        onThemeModeChange = onThemeModeChange,
                        onGpuDriverChange = onGpuDriverChange,
                        themeMode = themeMode,
                        onLaunch = { onLaunch(null) }
                    )
                    Tab.ABOUT -> AboutPage(onAbout = onAbout)
                }
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismissAbout = onDismissAbout)
    }
}

// ── Games Tab ───────────────────────────────────────────────────────

@Composable
private fun GamesScreen(
    games: List<GameInfo>,
    gamePath: String,
    onRefresh: () -> Unit,
    onLaunch: (String) -> Unit,
    onChooseDirectory: () -> Unit,
) {
    LaunchedEffect(gamePath) {
        onRefresh()
    }

    val fluid = LocalUiStyle.current == UiStyle.FLOW
    val installed = games.filter { it.isInstalled }
    val unavailable = games.filterNot { it.isInstalled }

    if (fluid) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                LibraryStatus(installedCount = installed.size, gamePath = gamePath, onChooseDirectory = onChooseDirectory)
            }
            if (games.isEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    EmptyLibrary(
                        icon = Icons.Filled.Home,
                        title = stringResource(R.string.srceng_no_games_found),
                        hint = stringResource(R.string.srceng_no_games_hint),
                        onChooseDirectory = onChooseDirectory
                    )
                }
            }
            if (installed.isNotEmpty()) {
                item { SectionHeader(R.string.srceng_installed, Icons.Filled.PlayArrow) }
                itemsIndexed(installed, key = { _, game -> game.id }) { index, game ->
                    GroupedRowSurface(index, installed.size) {
                        FluidGameRow(game = game, onLaunch = { onLaunch(game.directory) })
                    }
                }
            }
            if (unavailable.isNotEmpty()) {
                item { SectionHeader(R.string.srceng_not_found, Icons.Filled.Info) }
                itemsIndexed(unavailable, key = { _, game -> game.id }) { index, game ->
                    GroupedRowSurface(index, unavailable.size) {
                        FluidGameRow(game = game, onLaunch = { onLaunch(game.directory) })
                    }
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                SettingsCard {
                    PreferenceRow(
                        icon = Icons.Filled.Home,
                        title = stringResource(R.string.srceng_change_path),
                        description = gamePath,
                        onClick = onChooseDirectory
                    )
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(minSize = 160.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryStatus(installedCount = installed.size, gamePath = gamePath, onChooseDirectory = onChooseDirectory)
        }
        if (games.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyLibrary(
                    icon = Icons.Filled.Home,
                    title = stringResource(R.string.srceng_no_games_found),
                    hint = stringResource(R.string.srceng_no_games_hint),
                    onChooseDirectory = onChooseDirectory
                )
            }
        } else {
            items(games, key = { it.id }) { game ->
                GameCard(game = game, onLaunch = { onLaunch(game.directory) })
            }
        }
    }
}

@Composable
private fun LibraryStatus(installedCount: Int, gamePath: String, onChooseDirectory: () -> Unit) {
    val ready = installedCount > 0
    Surface(
        color = if (ready) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (ready) Icons.Filled.CheckCircle else Icons.Filled.Home,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(if (ready) R.string.srceng_library_ready else R.string.srceng_library_setup),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.srceng_games_available, installedCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(gamePath, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = onChooseDirectory, contentPadding = PaddingValues(top = 8.dp)) {
                Text(stringResource(R.string.srceng_change_path))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyLibrary(icon: ImageVector, title: String, hint: String, onChooseDirectory: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(22.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(20.dp).size(32.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onChooseDirectory) { Text(stringResource(R.string.srceng_choose_directory), textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun FluidGameRow(game: GameInfo, onLaunch: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = game.isInstalled, onClick = onLaunch)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GameBadge(name = game.name, isInstalled = game.isInstalled, size = 48)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = game.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (!game.isInstalled) stringResource(R.string.srceng_not_found) else if (game.isMod) stringResource(R.string.srceng_mod_label) else game.directory,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        FilledTonalButton(
            onClick = onLaunch,
            enabled = game.isInstalled,
            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
        ) {
            Icon(
                Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.srceng_launcher_launch),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

// ── Game Card ───────────────────────────────────────────────────────

@Composable
private fun GameCard(
    game: GameInfo,
    onLaunch: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = game.isInstalled) { onLaunch() },
        colors = CardDefaults.cardColors(
            containerColor = if (game.isInstalled)
                MaterialTheme.colorScheme.surfaceContainerHigh
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Game badge with initials
            GameBadge(
                name = game.name,
                isInstalled = game.isInstalled
            )

            Spacer(Modifier.height(12.dp))

            // Game name
            Text(
                text = game.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (game.isInstalled)
                    MaterialTheme.colorScheme.onSurface
                else
                    MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            if (game.isMod) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.srceng_mod_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onLaunch,
                enabled = game.isInstalled,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (game.isInstalled) stringResource(R.string.srceng_launcher_launch)
                           else stringResource(R.string.srceng_not_found),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun GameBadge(name: String, isInstalled: Boolean, size: Int = 64) {
    val initials = name.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("")
    val color = if (isInstalled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(if (isInstalled) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifEmpty { "?" },
            style = if (size < 64) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

// ── Campaign / Custom Maps Tab ──────────────────────────────────────

@Composable
private fun CampaignScreen(
    maps: List<MapInfo>,
    gamePath: String,
    onRefresh: () -> Unit,
    onPlayMap: (MapInfo) -> Unit,
    onChooseDirectory: () -> Unit,
) {
    LaunchedEffect(gamePath) { onRefresh() }

    val fluid = LocalUiStyle.current == UiStyle.FLOW
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (fluid) 0.dp else 8.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        stringResource(if (maps.size == 1) R.string.srceng_maps_count_one else R.string.srceng_maps_count, maps.size),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.srceng_campaign_hint), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onChooseDirectory, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.srceng_change_path))
                    }
                }
            }
        }
        if (maps.isEmpty()) {
            item {
                Spacer(Modifier.height(16.dp))
                EmptyLibrary(
                    icon = Icons.Filled.Star,
                    title = stringResource(R.string.srceng_no_maps_found),
                    hint = stringResource(R.string.srceng_no_maps_hint),
                    onChooseDirectory = onChooseDirectory
                )
            }
        }
        maps.groupBy { it.gameDir }.forEach { (gameDir, gameMaps) ->
            item(key = "hdr_$gameDir") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 8.dp, top = 24.dp, bottom = 10.dp)
                ) {
                    Text(
                        gameMaps.first().gameName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(if (gameMaps.size == 1) R.string.srceng_maps_count_one else R.string.srceng_maps_count, gameMaps.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
            itemsIndexed(gameMaps, key = { _, map -> "${map.gameDir}/${map.name}" }) { index, map ->
                if (fluid) {
                    GroupedRowSurface(index, gameMaps.size) {
                        PreferenceRow(
                            icon = Icons.Filled.Star,
                            title = map.name,
                            description = "${map.gameDir}/maps",
                            onClick = { onPlayMap(map) },
                            trailing = {
                                IconButton(onClick = { onPlayMap(map) }) {
                                    Icon(Icons.Filled.PlayArrow, stringResource(R.string.srceng_play_map), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        )
                    }
                } else {
                    MapRow(map = map, onPlay = { onPlayMap(map) })
                }
            }
        }
    }
}

@Composable
private fun MapRow(map: MapInfo, onPlay: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Star,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = map.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = map.gameName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(
                onClick = onPlay,
                contentPadding = PaddingValues(12.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.srceng_play_map), modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ── Settings Tab ────────────────────────────────────────────────────

@Composable
private fun SettingsScreen(
    commandLine: String,
    environment: String,
    gamePath: String,
    touchControls: Boolean,
    immersiveMode: Boolean,
    volumeButtons: Boolean,
    uiStyle: UiStyle,
    themeMode: ThemeMode,
    gpuDriver: GpuDriver,
    onCommandLineChange: (String) -> Unit,
    onEnvironmentChange: (String) -> Unit,
    onGamePathChange: (String) -> Unit,
    onTouchControlsChange: (Boolean) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit,
    onVolumeButtonsChange: (Boolean) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onGpuDriverChange: (GpuDriver) -> Unit,
    onChooseDirectory: () -> Unit,
    onLaunch: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // ── Appearance section ───────────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_appearance, Icons.Filled.Star)
        }

        item {
            SettingsCard(padded = true) {
                Text(
                    text = stringResource(R.string.srceng_ui_style),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                UiStyleSelector(currentStyle = uiStyle, onStyleChange = onUiStyleChange)
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                Text(
                    text = stringResource(R.string.srceng_color_mode),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                ThemeSelector(
                    currentTheme = themeMode,
                    onThemeChange = onThemeModeChange
                )
            }
        }

        // ── Launch section ──────────────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_launch, Icons.Filled.PlayArrow)
        }

        item {
            SettingsCard {
                if (uiStyle == UiStyle.FLOW) {
                    EditablePreferenceRow(
                        title = stringResource(R.string.srceng_launcher_command_args),
                        value = commandLine,
                        onValueChange = onCommandLineChange
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 64.dp))
                    EditablePreferenceRow(
                        title = stringResource(R.string.srceng_launcher_env),
                        value = environment,
                        onValueChange = onEnvironmentChange,
                        singleLine = false
                    )
                } else {
                    OutlinedTextField(
                        value = commandLine,
                        onValueChange = onCommandLineChange,
                        label = { Text(stringResource(R.string.srceng_launcher_command_args)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = environment,
                        onValueChange = onEnvironmentChange,
                        label = { Text(stringResource(R.string.srceng_launcher_env)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onLaunch,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = if (uiStyle == UiStyle.FLOW) 16.dp else 0.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.srceng_launch_engine_default), textAlign = TextAlign.Center)
                }
                if (uiStyle == UiStyle.FLOW) Spacer(Modifier.height(16.dp))
            }
        }

        // ── Game Resources section ──────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_game_resources, Icons.Filled.Home)
        }

        item {
            SettingsCard {
                if (uiStyle == UiStyle.FLOW) {
                    EditablePreferenceRow(
                        title = stringResource(R.string.srceng_launcher_game_path),
                        value = gamePath,
                        onValueChange = onGamePathChange
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 64.dp))
                    PreferenceRow(
                        icon = Icons.Filled.Home,
                        title = stringResource(R.string.srceng_browse),
                        description = stringResource(R.string.srceng_choose_location),
                        onClick = onChooseDirectory
                    )
                } else {
                    OutlinedTextField(
                        value = gamePath,
                        onValueChange = onGamePathChange,
                        label = { Text(stringResource(R.string.srceng_launcher_game_path)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onChooseDirectory,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.srceng_browse))
                }
                }
            }
        }

        // ── Controls section ────────────────────────────────────────
        item {
            SectionHeader(if (uiStyle == UiStyle.FLOW) R.string.srceng_section_controls_display else R.string.srceng_section_controls, Icons.Filled.Build)
        }

        item {
            SettingsCard {
                SettingsSwitch(
                    label = stringResource(R.string.srceng_launcher_touch_controls),
                    description = stringResource(R.string.srceng_touch_controls_desc),
                    checked = touchControls,
                    onCheckedChange = onTouchControlsChange
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitch(
                    label = stringResource(R.string.srceng_launcher_volume_buttons),
                    description = stringResource(R.string.srceng_launcher_volume_buttons_desc),
                    checked = volumeButtons,
                    onCheckedChange = onVolumeButtonsChange
                )
                if (uiStyle == UiStyle.FLOW) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsSwitch(
                        label = stringResource(R.string.srceng_launcher_immersive_mode),
                        description = stringResource(R.string.srceng_immersive_mode_desc),
                        checked = immersiveMode,
                        onCheckedChange = onImmersiveModeChange
                    )
                }
            }
        }

        if (uiStyle != UiStyle.FLOW) {
            // ── Display section ─────────────────────────────────────────
            item {
                SectionHeader(R.string.srceng_section_display, Icons.Filled.Star)
            }

            item {
                SettingsCard {
                    SettingsSwitch(
                        label = stringResource(R.string.srceng_launcher_immersive_mode),
                        description = stringResource(R.string.srceng_immersive_mode_desc),
                        checked = immersiveMode,
                        onCheckedChange = onImmersiveModeChange
                    )
                }
            }

        }

        // ── Graphics / GPU driver section ───────────────────────────
        item {
            SectionHeader(R.string.srceng_section_gpu, Icons.Filled.Build)
        }

        item {
            SettingsCard {
                GpuDriverSelector(
                    currentDriver = gpuDriver,
                    onDriverChange = onGpuDriverChange
                )
            }
        }

        // ── Tip section ─────────────────────────────────────────────
        item {
            Spacer(Modifier.height(4.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.srceng_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

// ── Settings widgets ────────────────────────────────────────────────

@Composable
private fun GroupedRowSurface(index: Int, count: Int, content: @Composable () -> Unit) {
    val top = if (index == 0) 22.dp else 0.dp
    val bottom = if (index == count - 1) 22.dp else 0.dp
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            content()
            if (index < count - 1) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 72.dp))
            }
        }
    }
}

@Composable
private fun PreferenceRow(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp).size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun EditablePreferenceRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    PreferenceRow(
        icon = Icons.Filled.Edit,
        title = title,
        description = value.ifBlank { stringResource(R.string.srceng_value_empty) },
        onClick = { draft = value; editing = true }
    )
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = singleLine,
                    maxLines = if (singleLine) 1 else 6,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { onValueChange(draft); editing = false }) { Text(stringResource(R.string.srceng_launcher_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text(stringResource(R.string.srceng_cancel)) }
            }
        )
    }
}

@Composable
private fun SectionHeader(titleRes: Int, icon: ImageVector) {
    if (LocalUiStyle.current == UiStyle.FLOW) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 8.dp)
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SettingsCard(padded: Boolean = false, content: @Composable () -> Unit) {
    val fluidLayout = LocalUiStyle.current == UiStyle.FLOW
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (fluidLayout) MaterialTheme.colorScheme.surfaceContainer
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = if (fluidLayout) MaterialTheme.shapes.large else RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(if (fluidLayout && !padded) 0.dp else 16.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val fluid = LocalUiStyle.current == UiStyle.FLOW
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = if (fluid) 16.dp else 0.dp, vertical = if (fluid) 16.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

// ── Appearance selectors ────────────────────────────────────────────

@Composable
private fun UiStyleSelector(
    currentStyle: UiStyle,
    onStyleChange: (UiStyle) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        UiStyle.entries.forEach { style ->
            val selected = currentStyle == style
            val flow = style == UiStyle.FLOW
            val title = stringResource(if (flow) R.string.srceng_style_flow else R.string.srceng_style_standard)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onStyleChange(style) })
                    .padding(12.dp)
            ) {
                LayoutThumbnail(flow)
                Spacer(Modifier.height(10.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(if (flow) R.string.srceng_style_flow_desc else R.string.srceng_style_standard_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LayoutThumbnail(flow: Boolean) {
    Column(
        Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.background).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth(if (flow) 0.65f else 0.85f).height(if (flow) 12.dp else 6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
        Spacer(Modifier.height(2.dp))
        if (flow) {
            repeat(3) {
                Box(Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(4.dp)))
            }
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(2) {
                    Box(Modifier.weight(1f).fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp)))
                }
            }
        }
        Box(Modifier.fillMaxWidth(if (flow) 0.8f else 1f).height(9.dp).align(Alignment.CenterHorizontally).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(if (flow) 8.dp else 1.dp)))
    }
}

@Composable
private fun ThemeSelector(
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
) {
    if (LocalUiStyle.current == UiStyle.FLOW) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.background).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val title = stringResource(when (mode) {
                    ThemeMode.SYSTEM -> R.string.srceng_theme_system
                    ThemeMode.LIGHT -> R.string.srceng_theme_light
                    ThemeMode.DARK -> R.string.srceng_theme_dark
                })
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (currentTheme == mode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(selected = currentTheme == mode, role = Role.RadioButton, onClick = { onThemeChange(mode) })
                        .heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
        return
    }
    Column {
        ThemeOption(
            title = stringResource(R.string.srceng_theme_system),
            description = stringResource(R.string.srceng_theme_system_desc),
            selected = currentTheme == ThemeMode.SYSTEM,
            onClick = { onThemeChange(ThemeMode.SYSTEM) }
        )
        Spacer(Modifier.height(6.dp))
        ThemeOption(
            title = stringResource(R.string.srceng_theme_light),
            description = stringResource(R.string.srceng_theme_light_desc),
            selected = currentTheme == ThemeMode.LIGHT,
            onClick = { onThemeChange(ThemeMode.LIGHT) }
        )
        Spacer(Modifier.height(6.dp))
        ThemeOption(
            title = stringResource(R.string.srceng_theme_dark),
            description = stringResource(R.string.srceng_theme_dark_desc),
            selected = currentTheme == ThemeMode.DARK,
            onClick = { onThemeChange(ThemeMode.DARK) }
        )
    }
}

@Composable
private fun ThemeOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected)
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    else
        Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ── GPU Driver Selector ─────────────────────────────────────────────

@Composable
private fun GpuDriverSelector(
    currentDriver: GpuDriver,
    onDriverChange: (GpuDriver) -> Unit,
) {
    Column(Modifier.padding(if (LocalUiStyle.current == UiStyle.FLOW) 8.dp else 0.dp)) {
        DriverOption(
            title = stringResource(R.string.srceng_gpu_driver_turnip),
            description = stringResource(R.string.srceng_gpu_driver_turnip_desc),
            selected = currentDriver == GpuDriver.TURNIP,
            onClick = { onDriverChange(GpuDriver.TURNIP) }
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        DriverOption(
            title = stringResource(R.string.srceng_gpu_driver_system),
            description = stringResource(R.string.srceng_gpu_driver_system_desc),
            selected = currentDriver == GpuDriver.SYSTEM,
            onClick = { onDriverChange(GpuDriver.SYSTEM) }
        )
    }
}

@Composable
private fun DriverOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected)
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    else
        Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ── About Tab ───────────────────────────────────────────────────────

@Composable
private fun AboutPage(onAbout: () -> Unit) {
    val fluid = LocalUiStyle.current == UiStyle.FLOW
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = if (fluid) Color.Transparent else MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (fluid) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.srceng_app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.srceng_launcher_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            } else {
                Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.ic_launcher), contentDescription = null, modifier = Modifier.size(80.dp).clip(RoundedCornerShape(24.dp)))
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.srceng_app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.srceng_launcher_subtitle), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        SettingsCard(padded = true) {
            AboutRow(stringResource(R.string.srceng_version), BuildConfig.VERSION_NAME)
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            AboutRow(stringResource(R.string.srceng_engine_label), "Source Engine + SDL3")
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            AboutRow(stringResource(R.string.srceng_min_sdk), "24")
            Spacer(Modifier.height(12.dp))
            AboutRow(stringResource(R.string.srceng_target_sdk), "36")
        }
        if (fluid) {
            SectionHeader(R.string.srceng_credits, Icons.Filled.Info)
            SettingsCard {
                PreferenceRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.srceng_full_credits),
                    description = stringResource(R.string.srceng_credits_text),
                    onClick = onAbout
                )
            }
        } else {
            SettingsCard(padded = true) {
                Text(stringResource(R.string.srceng_credits), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.srceng_credits_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 24.sp)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onAbout) { Text(stringResource(R.string.srceng_full_credits)) }
            }
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

// ── About Dialog ────────────────────────────────────────────────────

@Composable
private fun AboutDialog(onDismissAbout: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismissAbout,
        title = { Text(stringResource(R.string.srceng_launcher_about)) },
        text = {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    context.getString(R.string.srceng_launcher_about_text)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissAbout) {
                Text(stringResource(R.string.srceng_launcher_ok))
            }
        }
    )
}
