package com.valvesoftware

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import me.nillerusr.ExtractAssets
import me.nillerusr.LauncherActivity
import java.io.File
import java.util.Locale

/** Native launch configuration bridge used by SDLActivity. */
object ValveActivity2 {
    /** GPU driver choices surfaced in the launcher settings. */
    enum class GpuDriver { SYSTEM, TURNIP }

    const val DRIVER_PREF_KEY = "gpu_driver"
    const val TURNIP_LIB_NAME = "libvulkan_purple.so"
    const val SHIM_LIB_NAME = "libvulkan_shim.so"
    const val TURNIP_ICD_JSON = "vulkan_purple.json"
    val TURNIP_DEPS = arrayOf("libcutils.so", "libhardware.so")

    @JvmField
    var mPref: SharedPreferences? = null

    @JvmStatic
    external fun setArgs(args: String)

    @JvmStatic
    external fun setenv(name: String, value: String, overwrite: Int): Int

    @JvmStatic
    private external fun nativeOnActivityResult(activity: Activity, requestCode: Int, resultCode: Int, intent: Intent?)

    @JvmStatic
    fun findGameinfo(path: String): Boolean {
        val root = File(path)
        return root.listFiles().orEmpty()
            .filter { it.isDirectory }
            .flatMap { it.listFiles().orEmpty().asSequence().asIterable() }
            .any { it.isFile && it.name.equals("gameinfo.txt", ignoreCase = true) }
    }

    @JvmStatic
    fun isModGameinfoExists(path: String): Boolean {
        return File(path).listFiles().orEmpty()
            .any { it.isFile && it.name.equals("gameinfo.txt", ignoreCase = true) }
    }

    @JvmStatic
    fun preInit(context: Context, intent: Intent): Boolean {
        val prefs = context.getSharedPreferences("mod", Context.MODE_PRIVATE)
        mPref = prefs
        val gamePath = prefs.getString(
            "gamepath",
            LauncherActivity.getDefaultDir() + "/srceng",
        ).orEmpty()
        val gameDir = intent.getStringExtra("gamedir")
            ?.takeIf { it.isNotEmpty() }
            ?: "hl2"

        return findGameinfo(gamePath) && isModGameinfoExists("$gamePath/$gameDir")
    }

    @JvmStatic
    fun initNatives(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("mod", Context.MODE_PRIVATE)
        mPref = prefs
        val appInfo = context.applicationInfo
        val gamePath = prefs.getString(
            "gamepath",
            LauncherActivity.getDefaultDir() + "/srceng",
        ).orEmpty()
        val gameDir = intent.getStringExtra("gamedir")
            ?.takeIf { it.isNotEmpty() }
            ?: "hl2"
        val customVpk = intent.getStringExtra("vpk")
        val gameLibDir = intent.getStringExtra("gamelibdir")

        val map = intent.getStringExtra("map")?.takeIf { it.isNotEmpty() }

        val userArgv = if (intent.hasExtra("argv")) {
            intent.getStringExtra("argv").orEmpty()
        } else {
            prefs.getString("argv", "-console").orEmpty()
        }.trim()

        val hasExplicitGameFlag = Regex("""(?:^|\s)-game(?:\s|$)""", RegexOption.IGNORE_CASE)
            .containsMatchIn(userArgv)
        val launchedSpecificGame = !intent.getStringExtra("gamedir").isNullOrEmpty()
        var argv = if (launchedSpecificGame || !hasExplicitGameFlag) {
            if (userArgv.isNotEmpty()) "-game $gameDir $userArgv" else "-game $gameDir"
        } else {
            userArgv
        }

        // Loads a custom map straight away, no console command needed.
        if (map != null) {
            argv = "$argv +map $map"
        }

        if (!gameLibDir.isNullOrEmpty()) setenv("APP_MOD_LIB", gameLibDir, 1)

        // Native font loading uses APP_DATA_PATH/files/*.ttf.
        ExtractAssets.extractAssets(context)
        var vpks = File(context.filesDir, ExtractAssets.VPK_NAME).path
        if (!customVpk.isNullOrEmpty()) vpks = "$customVpk,$vpks"

        setenv("EXTRAS_VPK_PATH", vpks, 1)
        setenv("LANG", Locale.getDefault().toString(), 1)
        setenv("APP_DATA_PATH", appInfo.dataDir, 1)
        setenv("APP_LIB_PATH", appInfo.nativeLibraryDir, 1)

        val valveGamePath = if (prefs.getBoolean("rodir", false)) {
            LauncherActivity.getAndroidDataDir()
        } else {
            gamePath
        }
        setenv("VALVE_GAME_PATH", valveGamePath, 1)

        setupGpuDriver(context)

        val userEnv = if (intent.hasExtra("env")) {
            intent.getStringExtra("env").orEmpty()
        } else {
            prefs.getString("env", "").orEmpty()
        }
        applyUserEnv(userEnv)

        Log.v("SRCAPK", "argv=$argv")
        Log.v("SRCAPK", "vpks=$vpks")
        Log.v("SRCAPK", "fontDir=${context.filesDir.path}")
        setArgs(argv)
    }

    /**
     * Parses user-supplied KEY=VALUE entries (separated by whitespace, newlines,
     * or semicolons, with optional single/double quotes around values) and
     * exports them into the native process environment.
     */
    @JvmStatic
    fun applyUserEnv(rawEnv: String) {
        if (rawEnv.isBlank()) return
        val tokens = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        var i = 0
        while (i < rawEnv.length) {
            val ch = rawEnv[i]
            if (quote != null) {
                if (ch == quote) {
                    quote = null
                } else if (ch == '\\' && quote == '"' && i + 1 < rawEnv.length) {
                    i++
                    cur.append(rawEnv[i])
                } else {
                    cur.append(ch)
                }
            } else {
                when (ch) {
                    '"', '\'' -> quote = ch
                    ' ', '\t', '\r', '\n', ';' -> {
                        if (cur.isNotEmpty()) {
                            tokens.add(cur.toString())
                            cur.setLength(0)
                        }
                    }
                    else -> cur.append(ch)
                }
            }
            i++
        }
        if (cur.isNotEmpty()) tokens.add(cur.toString())

        for (token in tokens) {
            if (token.equals("export", ignoreCase = true)) continue
            val eq = token.indexOf('=')
            if (eq <= 0) continue
            val key = token.substring(0, eq).trim()
            val value = token.substring(eq + 1)
            if (key.isEmpty()) continue
            setenv(key, value, 1)
            Log.i("SRCAPK", "user env: $key=$value")
        }
    }

    /**
     * Installs the Turnip (Purple T27) Vulkan ICD when selected by the user.
     *
     * Turnip is a standard Vulkan ICD whose entry points are hidden behind ELF
     * local binding, and Android's system loader only drives the firmware GPU
     * driver. To bypass that, a small loader shim (libvulkan_shim.so) is shipped
     * in the APK; it dlopen()s the Turnip library and resolves its instance
     * dispatch entry from the ELF symbol table. dxvk (and SDL) then load the
     * shim, so every Vulkan call reaches Turnip without root and without the
     * firmware loader being involved at all.
     */
    @JvmStatic
    fun isQualcommAdreno(): Boolean {
        if (File("/dev/kgsl-3d0").exists()) return true
        val hw = Build.HARDWARE.lowercase(Locale.ROOT)
        if (hw.contains("qcom") || hw.contains("qualcomm") || hw.contains("adreno")) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socMfr = Build.SOC_MANUFACTURER.lowercase(Locale.ROOT)
            if (socMfr.contains("qualcomm") || socMfr.contains("qti")) return true
        }
        return false
    }

    @JvmStatic
    fun defaultGpuDriverName(): String {
        return if (isQualcommAdreno()) GpuDriver.TURNIP.name else GpuDriver.SYSTEM.name
    }

    @JvmStatic
    fun setupGpuDriver(context: Context) {
        val prefs = mPref ?: context.getSharedPreferences("mod", Context.MODE_PRIVATE).also {
            mPref = it
        }
        val defaultDriver = defaultGpuDriverName()
        val driverName = prefs.getString(DRIVER_PREF_KEY, defaultDriver) ?: defaultDriver
        val useTurnip = driverName.equals(GpuDriver.TURNIP.name, ignoreCase = true) && isQualcommAdreno()

        if (!useTurnip) {
            setenv("SRCENG_VULKAN_SHIM", "", 1)
            setenv("SDL_VULKAN_LIBRARY", "", 1)
            setenv("VK_ICD_FILENAMES", "", 1)
            Log.i("SRCAPK", "GPU driver: system Vulkan")
            return
        }

        try {
            val appInfo = context.applicationInfo
            val nativeLibDir = appInfo.nativeLibraryDir

            // Load everything straight from nativeLibraryDir: Android's linker
            // namespace only permits dlopen of app-owned libs there. Copies in
            // filesDir would be rejected by the classloader namespace.
            val shimPath = File(nativeLibDir, SHIM_LIB_NAME).absolutePath
            val turnipPath = File(nativeLibDir, TURNIP_LIB_NAME).absolutePath

            setenv("SRCENG_VULKAN_SHIM", shimPath, 1)
            setenv("SDL_VULKAN_LIBRARY", shimPath, 1)
            setenv("SRCENG_TURNIP_LIB", turnipPath, 1)
            setenv("SRCENG_TURNIP_DEPS_DIR", nativeLibDir, 1)
            setenv("SRCENG_LOG_DIR", context.filesDir.path, 1)
            setenv("VK_ICD_FILENAMES", "", 1)
            Log.i("SRCAPK", "GPU driver: Turnip T27 ($turnipPath) via $shimPath")
        } catch (error: Exception) {
            Log.e("SRCAPK", "Failed to configure Turnip, falling back to system", error)
            setenv("SRCENG_VULKAN_SHIM", "", 1)
            setenv("SDL_VULKAN_LIBRARY", "", 1)
        }
    }
}
