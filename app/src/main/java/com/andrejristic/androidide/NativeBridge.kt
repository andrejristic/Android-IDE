package com.andrejristic.androidide

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * JS <-> Kotlin bridge, exposed to the page as `window.Native`.
 * Sync methods return JSON strings; long-running ones call back into JS
 * via [emit] (window.<callbackName>(jsonString)).
 */
class NativeBridge(
    private val activity: Activity,
    private val webView: WebView,
) {

    @JavascriptInterface
    fun appVersion(): String = BuildConfig.VERSION_NAME

    @JavascriptInterface
    fun deviceInfo(): String {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return JSONObject()
            .put("totalMemMb", mem.totalMem / MB)
            .put("availMemMb", mem.availMem / MB)
            .put("lowMemory", mem.lowMemory)
            .put("cores", Runtime.getRuntime().availableProcessors())
            .put("abis", JSONArray(Build.SUPPORTED_ABIS.toList()))
            .put("sdk", Build.VERSION.SDK_INT)
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("cpuFeatures", cpuFeatures())
            .toString()
    }

    private fun cpuFeatures(): String = try {
        File("/proc/cpuinfo").readLines()
            .firstOrNull { it.startsWith("Features") }
            ?.substringAfter(":")
            ?.trim()
            .orEmpty()
    } catch (e: Exception) {
        ""
    }

    @JavascriptInterface
    fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

    @JavascriptInterface
    fun requestAllFilesAccess() {
        activity.runOnUiThread {
            try {
                activity.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${activity.packageName}"),
                    ),
                )
            } catch (e: Exception) {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }

    @JavascriptInterface
    fun storageVolumes(): String {
        val sm = activity.getSystemService(Context.STORAGE_SERVICE) as StorageManager
        val result = JSONArray()
        for (volume in sm.storageVolumes) {
            val dir = volume.directory
            result.put(
                JSONObject()
                    .put("label", volume.getDescription(activity))
                    .put("path", dir?.absolutePath ?: JSONObject.NULL)
                    .put("removable", volume.isRemovable)
                    .put("primary", volume.isPrimary)
                    .put("state", volume.state)
                    .put("freeMb", dir?.let { it.usableSpace / MB } ?: JSONObject.NULL)
                    .put("writable", dir?.canWrite() ?: false),
            )
        }
        return result.toString()
    }

    /**
     * F0 smoke test: can we execute the bundled llama-server at all?
     * Result goes to window.onLlamaSelfTest(json).
     */
    @JavascriptInterface
    fun runLlamaSelfTest() {
        Thread {
            val result = JSONObject()
            try {
                val libDir = activity.applicationInfo.nativeLibraryDir
                val exe = File(libDir, LLAMA_SERVER_LIB)
                result.put("path", exe.absolutePath).put("exists", exe.exists())
                val pb = ProcessBuilder(exe.absolutePath, "--version").redirectErrorStream(true)
                pb.environment()["LD_LIBRARY_PATH"] = libDir
                val process = pb.start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val finished = process.waitFor(15, TimeUnit.SECONDS)
                result.put("ok", finished && process.exitValue() == 0)
                result.put("output", output.trim())
            } catch (e: Exception) {
                result.put("ok", false).put("output", e.toString())
            }
            emit("onLlamaSelfTest", result.toString())
        }.start()
    }

    private fun emit(callback: String, json: String) {
        webView.post {
            webView.evaluateJavascript(
                "window.$callback && window.$callback(${JSONObject.quote(json)})",
                null,
            )
        }
    }

    companion object {
        private const val MB = 1024L * 1024L
        const val LLAMA_SERVER_LIB = "libllama_server.so"
    }
}
