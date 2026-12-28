package me.nillerusr

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valvesoftware.ValveActivity2
import com.valvesoftware.source.R
import org.libsdl.app.SDLActivity
import java.io.File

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
    private var themeMode by mutableStateOf(ThemeMode.DARK)
    private var gpuDriver by mutableStateOf(GpuDriver.TURNIP)

    private val directoryPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        gamePath = preferences.getString("gamepath", gamePath) ?: gamePath
        refreshGames()
    }

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Audio and notifications are best-effort: a denial must never block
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
            AppTheme(themeMode = themeMode) {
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
                    themeMode = themeMode,
                    gpuDriver = gpuDriver,
                    showAbout = showAbout,
                    onTabSelected = { selectedTab = it },
                    onCommandLineChange = { commandLine = it },
                    onEnvironmentChange = { environment = it },
                    onGamePathChange = { gamePath = it },
                    onTouchControlsChange = { touchControls = it },
                    onImmersiveModeChange = { immersiveMode = it },
                    onVolumeButtonsChange = { volumeButtons = it },
                    onThemeModeChange = { themeMode = it },
                    onGpuDriverChange = { gpuDriver = it },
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

        if (hasAllRequiredPermissions()) return

        // Ask at most once per process so we never spam the user with dialogs.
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
        themeMode = try {
            ThemeMode.valueOf(preferences.getString("theme_mode", ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        } catch (_: Exception) { ThemeMode.DARK }
        gpuDriver = try {
            GpuDriver.valueOf(
                preferences.getString(ValveActivity2.DRIVER_PREF_KEY, GpuDriver.TURNIP.name)
                    ?: GpuDriver.TURNIP.name
            )
        } catch (_: Exception) { GpuDriver.TURNIP }
    }

    private fun saveSettings() {
        if (!::preferences.isInitialized) return
        preferences.edit()
            .putString("argv", commandLine)
            .putString("gamepath", gamePath)
            .putString("env", environment)
            .putBoolean("touch_controls", touchControls)
            .putBoolean("immersive_mode", immersiveMode)
            .putBoolean("volume_buttons", volumeButtons)
            .putString("theme_mode", themeMode.name)
            .putString(ValveActivity2.DRIVER_PREF_KEY, gpuDriver.name)
            .apply()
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
        saveSettings()
        val intent = Intent(this, SDLActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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

    /**
     * Runtime permissions that still need to be granted for this SDK level.
     * Storage itself is intentionally excluded on API 30+ because the platform
     * no longer honours WRITE_EXTERNAL_STORAGE there.
     */
    private fun missingRuntimePermissions(): MutableList<String> {
        val missing = mutableListOf<String>()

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

    // Storage is the only permission that actually gates launching. Audio and
    // notifications are requested best-effort and never block.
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

enum class ThemeMode { DARK, GLASS }

enum class GpuDriver { SYSTEM, TURNIP }

@Composable
fun AppTheme(themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val colorScheme = when (themeMode) {
        ThemeMode.DARK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicColorSchemeOrFallback(LocalContext.current)
        } else {
            srcEngDarkScheme()
        }
        ThemeMode.GLASS -> glassColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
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

@Composable
private fun dynamicColorSchemeOrFallback(context: android.content.Context) = runCatching {
    dynamicDarkColorScheme(context)
}.getOrElse { srcEngDarkScheme() }

// ── Glassmorphism / Liquid Glass theme ──────────────────────────────

/**
 * Liquid Glass color palette. Surfaces are very transparent so the
 * colorful gradient background (applied in GlassBackground) bleeds through.
 * iOS-style light text on translucent cards.
 */
private fun glassColorScheme() = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF1C1C1E),
    primaryContainer = Color.White.copy(alpha = 0.18f),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF5AC8FA),
    tertiary = Color(0xFF34C759),
    background = Color(0xFF1A0B2E),
    surface = Color.White.copy(alpha = 0.12f),
    surfaceVariant = Color.White.copy(alpha = 0.08f),
    surfaceContainer = Color.White.copy(alpha = 0.15f),
    surfaceContainerLow = Color.White.copy(alpha = 0.10f),
    surfaceContainerHigh = Color.White.copy(alpha = 0.22f),
    onSurface = Color.White,
    onSurfaceVariant = Color.White.copy(alpha = 0.70f),
    outline = Color.White.copy(alpha = 0.30f),
    outlineVariant = Color.White.copy(alpha = 0.15f),
    inverseSurface = Color(0xFF2C2C2E),
    inverseOnSurface = Color.White,
)

/** Rich purple-blue gradient that shows through the semi-transparent glass surfaces. */
internal fun glassGradientBrush() = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF2D1B69),  // deep purple
        Color(0xFF1A0B2E),  // darker purple
        Color(0xFF0D1B3E),  // midnight blue
        Color(0xFF1A0B2E),  // back to purple
    )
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
    onThemeModeChange: (ThemeMode) -> Unit,
    onGpuDriverChange: (GpuDriver) -> Unit,
    onChooseDirectory: () -> Unit,
    onRefreshGames: () -> Unit,
    onLaunch: (String?) -> Unit,
    onPlayMap: (MapInfo) -> Unit,
    onAbout: () -> Unit,
    onDismissAbout: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.srceng_app_name), fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.srceng_launcher_subtitle),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        icon = {
                            Icon(tab.icon, contentDescription = stringResource(tab.labelRes))
                        },
                        label = { Text(stringResource(tab.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (themeMode == ThemeMode.GLASS) Modifier.background(glassGradientBrush())
                    else Modifier.background(MaterialTheme.colorScheme.background)
                )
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
                    gpuDriver = gpuDriver,
                    onCommandLineChange = onCommandLineChange,
                    onEnvironmentChange = onEnvironmentChange,
                    onGamePathChange = onGamePathChange,
                    onTouchControlsChange = onTouchControlsChange,
                    onImmersiveModeChange = onImmersiveModeChange,
                    onVolumeButtonsChange = onVolumeButtonsChange,
                    onChooseDirectory = onChooseDirectory,
                    onThemeModeChange = onThemeModeChange,
                    onGpuDriverChange = onGpuDriverChange,
                    themeMode = themeMode,
                    onLaunch = { onLaunch(null) }
                )
                Tab.ABOUT -> AboutPage(onAbout = onAbout, onDismissAbout = onDismissAbout)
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

    if (games.isEmpty()) {
        // Empty state
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.srceng_no_games_found),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.srceng_no_games_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            FilledTonalButton(onClick = onChooseDirectory) {
                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.srceng_choose_directory))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.srceng_current_path, gamePath),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Section header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.srceng_game_library),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onChooseDirectory) {
                Text(stringResource(R.string.srceng_change_path))
            }
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.srceng_current_path, gamePath),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(games, key = { it.id }) { game ->
                GameCard(
                    game = game,
                    onLaunch = { onLaunch(game.directory) }
                )
            }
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
private fun GameBadge(name: String, isInstalled: Boolean) {
    val initials = name.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("")
    val color = if (isInstalled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(if (isInstalled) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifEmpty { "?" },
            style = MaterialTheme.typography.headlineSmall,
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

    if (maps.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.srceng_no_maps_found),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.srceng_no_maps_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            FilledTonalButton(onClick = onChooseDirectory) {
                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.srceng_choose_directory))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.srceng_current_path, gamePath),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.srceng_campaign_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Text(
                text = stringResource(R.string.srceng_campaign_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        maps.groupBy { it.gameDir }.forEach { (gameDir, gameMaps) ->
            item(key = "hdr_$gameDir") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = gameMaps.first().gameName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            gameMaps.forEach { map ->
                item(key = "${map.gameDir}/${map.name}") {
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
            Button(
                onClick = onPlay,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.srceng_play_map), maxLines = 1)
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
    themeMode: ThemeMode,
    gpuDriver: GpuDriver,
    onCommandLineChange: (String) -> Unit,
    onEnvironmentChange: (String) -> Unit,
    onGamePathChange: (String) -> Unit,
    onTouchControlsChange: (Boolean) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit,
    onVolumeButtonsChange: (Boolean) -> Unit,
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
        // ── Launch section ──────────────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_launch, Icons.Filled.PlayArrow)
        }

        item {
            SettingsCard {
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
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onLaunch,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.srceng_launch_engine_default))
                }
            }
        }

        // ── Game Resources section ──────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_game_resources, Icons.Filled.Home)
        }

        item {
            SettingsCard {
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

        // ── Controls section ────────────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_controls, Icons.Filled.Build)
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
            }
        }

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

        // ── Theme section ────────────────────────────────────────────
        item {
            SectionHeader(R.string.srceng_section_theme, Icons.Filled.Star)
        }

        item {
            SettingsCard {
                ThemeSelector(
                    currentTheme = themeMode,
                    onThemeChange = onThemeModeChange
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
private fun SectionHeader(titleRes: Int, icon: ImageVector) {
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
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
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
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
    }
}

// ── Theme Selector ──────────────────────────────────────────────────

@Composable
private fun ThemeSelector(
    currentTheme: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
) {
    Column {
        ThemeOption(
            title = stringResource(R.string.srceng_theme_dark),
            description = stringResource(R.string.srceng_theme_dark_desc),
            selected = currentTheme == ThemeMode.DARK,
            onClick = { onThemeChange(ThemeMode.DARK) }
        )
        if (currentTheme == ThemeMode.GLASS) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        ThemeOption(
            title = stringResource(R.string.srceng_theme_glass),
            description = stringResource(R.string.srceng_theme_glass_desc),
            selected = currentTheme == ThemeMode.GLASS,
            onClick = { onThemeChange(ThemeMode.GLASS) }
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
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Preview circle
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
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
    Column {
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
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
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
private fun AboutPage(
    onAbout: () -> Unit,
    onDismissAbout: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))

        Icon(
            imageVector = Icons.Filled.Star,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.srceng_app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.srceng_launcher_subtitle),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                AboutRow(
                    stringResource(R.string.srceng_version),
                    "1.20"
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                AboutRow(
                    stringResource(R.string.srceng_engine_label),
                    "Source Engine + SDL3"
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                AboutRow(
                    stringResource(R.string.srceng_min_sdk),
                    "24"
                )
                AboutRow(
                    stringResource(R.string.srceng_target_sdk),
                    "36"
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.srceng_credits),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.srceng_credits_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = onAbout) {
            Text(stringResource(R.string.srceng_full_credits))
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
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