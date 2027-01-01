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

        var argv = intent.getStringExtra("argv")
            ?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("argv", "-console").orEmpty()
        argv = "-game $gameDir $argv"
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

        Log.v("SRCAPK", "argv=$argv")
        Log.v("SRCAPK", "vpks=$vpks")
        Log.v("SRCAPK", "fontDir=${context.filesDir.path}")
        setArgs(argv)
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
