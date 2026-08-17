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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// ── Navigation ──────────────────────────────────────────────────────

private enum class Tab(val label: String, val icon: String) {
    GAMES("Games", "🎮"),
    SETTINGS("Settings", "⚙️"),
    ABOUT("About", "ℹ️")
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
    private var detectedGames by mutableStateOf<List<GameInfo>>(emptyList())

    // Settings toggles
    private var touchControls by mutableStateOf(true)
    private var immersiveMode by mutableStateOf(true)
    private var volumeButtons by mutableStateOf(false)

    private val directoryPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        gamePath = preferences.getString("gamepath", gamePath) ?: gamePath
        refreshGames()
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
            AppTheme {
                LauncherMainScreen(
                    selectedTab = selectedTab,
                    games = detectedGames,
                    commandLine = commandLine,
                    environment = environment,
                    gamePath = gamePath,
                    touchControls = touchControls,
                    immersiveMode = immersiveMode,
                    volumeButtons = volumeButtons,
                    showAbout = showAbout,
                    onTabSelected = { selectedTab = it },
                    onCommandLineChange = { commandLine = it },
                    onEnvironmentChange = { environment = it },
                    onGamePathChange = { gamePath = it },
                    onTouchControlsChange = { touchControls = it },
                    onImmersiveModeChange = { immersiveMode = it },
                    onVolumeButtonsChange = { volumeButtons = it },
                    onChooseDirectory = {
                        directoryPicker.launch(Intent(this, DirchActivity::class.java))
                    },
                    onRefreshGames = ::refreshGames,
                    onLaunch = { gameDir ->
                        startSourceWithGame(gameDir)
                    },
                    onAbout = { showAbout = true },
                    onDismissAbout = { showAbout = false }
                )
            }
        }

        ensureStorageAccess()
    }

    override fun onResume() {
        super.onResume()
        refreshGames()
        if (!hasLegacyStorageAccess()) return
        if (!hasModernStorageAccess()) {
            if (storageSettingsRequested) {
                storageSettingsRequested = false
            } else {
                requestModernStorageAccess()
            }
            return
        }
        requestNotificationPermission()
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
            .apply()
    }

    // ── Game detection ──────────────────────────────────────────────

    private val knownGames = mapOf(
        "hl2" to "Half-Life 2",
        "hl2ep1" to "Half-Life 2: Episode One",
        "hl2ep2" to "Half-Life 2: Episode Two",
        "portal" to "Portal",
        "hl1" to "Half-Life 1",
        "cstrike" to "Counter-Strike: Source",
        "dod" to "Day of Defeat: Source",
        "tf2" to "Team Fortress 2",
    )

    private fun refreshGames() {
        detectedGames = detectGames()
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
                val known = knownGames[dirName.lowercase()]

                if (known != null) {
                    games.add(GameInfo(
                        id = dirName,
                        name = known,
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

        // Sort: installed games first, then alphabetical
        return (games + mods).sortedWith(
            compareByDescending<GameInfo> { it.isInstalled }
                .thenBy { it.name }
        )
    }

    // ── Launch ──────────────────────────────────────────────────────

    private fun startSourceWithGame(gameDir: String?) {
        if (!hasStorageAccess() || !hasRuntimePermissions()) {
            ensureStorageAccess()
            Toast.makeText(
                this,
                "Storage and microphone permissions are required before launching the engine",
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
        }
        startActivity(intent)
    }

    // ── Permissions (unchanged from original) ───────────────────────

    private fun hasLegacyStorageAccess(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasModernStorageAccess(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
    }

    private fun hasStorageAccess(): Boolean {
        return hasLegacyStorageAccess() && hasModernStorageAccess()
    }

    private fun hasRuntimePermissions(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ||
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureStorageAccess() {
        if (!hasLegacyStorageAccess()) {
            requestRuntimePermissions()
        } else if (!hasModernStorageAccess()) {
            requestModernStorageAccess()
        }
    }

    private fun requestModernStorageAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || storageSettingsRequested) return
        storageSettingsRequested = true
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            })
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }

    private fun requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val permissions = buildList {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (permissions.isNotEmpty()) requestPermissions(permissions.toTypedArray(), REQUEST_PERMISSIONS)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATION_PERMISSION
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_PERMISSIONS) {
            if (grantResults.any { it != PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(
                    this,
                    com.valvesoftware.source.R.string.srceng_launcher_error_no_permission,
                    Toast.LENGTH_LONG
                ).show()
            } else {
                ensureStorageAccess()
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

// ── Theme ───────────────────────────────────────────────────────────

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    // Use dynamic colors on Android 12+ (Material You), fallback to dark orange
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicColorSchemeOrFallback(LocalContext.current)
    } else {
        srcEngDarkScheme()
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

/** Safe wrapper around [dynamicDarkColorScheme] that falls back on failure. */
@Composable
private fun dynamicColorSchemeOrFallback(context: android.content.Context) = runCatching {
    dynamicDarkColorScheme(context)
}.getOrElse { srcEngDarkScheme() }

// ── Main screen ─────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LauncherMainScreen(
    selectedTab: Tab,
    games: List<GameInfo>,
    commandLine: String,
    environment: String,
    gamePath: String,
    touchControls: Boolean,
    immersiveMode: Boolean,
    volumeButtons: Boolean,
    showAbout: Boolean,
    onTabSelected: (Tab) -> Unit,
    onCommandLineChange: (String) -> Unit,
    onEnvironmentChange: (String) -> Unit,
    onGamePathChange: (String) -> Unit,
    onTouchControlsChange: (Boolean) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit,
    onVolumeButtonsChange: (Boolean) -> Unit,
    onChooseDirectory: () -> Unit,
    onRefreshGames: () -> Unit,
    onLaunch: (String?) -> Unit,
    onAbout: () -> Unit,
    onDismissAbout: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Source Engine", fontWeight = FontWeight.Bold)
                        Text(
                            "Android launcher",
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
                            Text(
                                tab.icon,
                                fontSize = 20.sp
                            )
                        },
                        label = { Text(tab.label) },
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
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier.padding(innerPadding)
        ) { tab ->
            when (tab) {
                Tab.GAMES -> GamesScreen(
                    games = games,
                    gamePath = gamePath,
                    onRefresh = onRefreshGames,
                    onLaunch = { dir -> onLaunch(dir) },
                    onChooseDirectory = onChooseDirectory
                )
                Tab.SETTINGS -> SettingsScreen(
                    commandLine = commandLine,
                    environment = environment,
                    gamePath = gamePath,
                    touchControls = touchControls,
                    immersiveMode = immersiveMode,
                    volumeButtons = volumeButtons,
                    onCommandLineChange = onCommandLineChange,
                    onEnvironmentChange = onEnvironmentChange,
                    onGamePathChange = onGamePathChange,
                    onTouchControlsChange = onTouchControlsChange,
                    onImmersiveModeChange = onImmersiveModeChange,
                    onVolumeButtonsChange = onVolumeButtonsChange,
                    onChooseDirectory = onChooseDirectory,
                    onLaunch = { onLaunch(null) }
                )
                Tab.ABOUT -> AboutPage(onAbout = onAbout, onDismissAbout = onDismissAbout)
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
    val context = LocalContext.current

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
            Text(
                text = "📂",
                fontSize = 64.sp
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "No games found",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Set the correct game resources path\nto auto-detect installed games",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            FilledTonalButton(onClick = onChooseDirectory) {
                Text("Choose game directory")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Current: $gamePath",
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
                text = "Game Library",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onChooseDirectory) {
                Text("Change path", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = gamePath,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(12.dp))

        // Game grid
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
    val gameEmoji = when {
        game.isMod -> "🔧"
        game.id.contains("hl2", ignoreCase = true) -> "🔫"
        game.id.contains("portal", ignoreCase = true) -> "🌀"
        game.id.contains("hl1", ignoreCase = true) -> "🔦"
        game.id.contains("cstrike", ignoreCase = true) -> "💣"
        game.id.contains("tf2", ignoreCase = true) -> "🎖️"
        game.id.contains("dod", ignoreCase = true) -> "🎯"
        else -> "🎮"
    }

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
            // Game icon area
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (game.isInstalled)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        else
                            MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gameEmoji,
                    fontSize = 32.sp
                )
            }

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
                    text = "Mod",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            Spacer(Modifier.height(12.dp))

            // Action button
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
                Text(
                    text = if (game.isInstalled) "Launch" else "Not found",
                    maxLines = 1
                )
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
    onCommandLineChange: (String) -> Unit,
    onEnvironmentChange: (String) -> Unit,
    onGamePathChange: (String) -> Unit,
    onTouchControlsChange: (Boolean) -> Unit,
    onImmersiveModeChange: (Boolean) -> Unit,
    onVolumeButtonsChange: (Boolean) -> Unit,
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
            SectionHeader("Launch")
        }

        item {
            SettingsCard {
                OutlinedTextField(
                    value = commandLine,
                    onValueChange = onCommandLineChange,
                    label = { Text("Command-line arguments") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = environment,
                    onValueChange = onEnvironmentChange,
                    label = { Text("Environment variables") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onLaunch,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Launch engine (default game)")
                }
            }
        }

        // ── Game Resources section ──────────────────────────────────
        item {
            SectionHeader("Game Resources")
        }

        item {
            SettingsCard {
                OutlinedTextField(
                    value = gamePath,
                    onValueChange = onGamePathChange,
                    label = { Text("Path to game resources") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onChooseDirectory,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Browse directory")
                }
            }
        }

        // ── Controls section ────────────────────────────────────────
        item {
            SectionHeader("Controls")
        }

        item {
            SettingsCard {
                SettingsSwitch(
                    label = "Touch controls",
                    description = "Show on-screen touch controls",
                    checked = touchControls,
                    onCheckedChange = onTouchControlsChange
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsSwitch(
                    label = "Volume buttons",
                    description = "Volume up = L_TRIGGER, volume down = R_TRIGGER",
                    checked = volumeButtons,
                    onCheckedChange = onVolumeButtonsChange
                )
            }
        }

        // ── Display section ─────────────────────────────────────────
        item {
            SectionHeader("Display")
        }

        item {
            SettingsCard {
                SettingsSwitch(
                    label = "Immersive mode",
                    description = "Hide navigation and status bars",
                    checked = immersiveMode,
                    onCheckedChange = onImmersiveModeChange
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
                    text = "Tip: use -console for a visible engine console. Settings are saved automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    // Bottom spacer for nav bar
    Spacer(Modifier.height(80.dp))
}

// ── Settings widgets ────────────────────────────────────────────────

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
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

        Text(
            text = "⚡",
            fontSize = 64.sp
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Source Engine",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Android Launcher",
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
                AboutRow("Version", "1.18")
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                AboutRow("minSdk", "24")
                AboutRow("targetSdk", "36")
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    text = "Engine",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Source Engine (Valve) + SDL2",
                    style = MaterialTheme.typography.bodyMedium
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
                    text = "Credits",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "nillerusr & jusic — Android port\nValve — Source Engine\n\nNot for commercial use!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = onAbout) {
            Text("Full credits & donation info")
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
        title = { Text("About Source Engine") },
        text = {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    context.getString(com.valvesoftware.source.R.string.srceng_launcher_about_text)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissAbout) {
                Text("OK")
            }
        }
    )
}