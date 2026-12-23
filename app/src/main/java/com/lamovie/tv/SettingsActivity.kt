package com.lamovie.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

class SettingsActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var api: Api

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        api = Api(this)
        status = findViewById(R.id.settingsStatus)
        refreshInfo()

        findViewById<Button>(R.id.btnUpdateEndpoints).setOnClickListener { updateEndpoints() }
        findViewById<Button>(R.id.btnCheckAppUpdate).setOnClickListener { checkAppUpdate() }
        findViewById<Button>(R.id.btnClearCache).setOnClickListener { clearCache() }
    }

    private fun refreshInfo() {
        val v = Config.version(this)
        findViewById<TextView>(R.id.endpointsVersion).text = "Versión endpoints: $v"
        findViewById<TextView>(R.id.cacheSize).text = "Caché: ${cacheSizeMb()} MB"
    }

    private fun updateEndpoints() {
        val cfg = Config.load(this)
        val url = Config.endpointsUrl(cfg)
        if (url.isBlank() || url.contains("USER/lamovietv")) {
            status.text = "Configura endpoints_url en assets/endpoints.json (tu repo)."
            return
        }
        status.text = "Descargando endpoints..."
        lifecycleScope.launch {
            try {
                val body = api.fetchText(url)
                val res = Config.saveOverride(this@SettingsActivity, body)
                res.onSuccess { v -> status.text = "Endpoints actualizados a versión $v" }
                    .onFailure { e -> status.text = "No se actualizó: ${e.message}" }
            } catch (e: Exception) {
                status.text = "Error: ${e.message?.take(80)}"
            }
            refreshInfo()
        }
    }

    private fun checkAppUpdate() {
        val cfg = Config.load(this)
        val url = Config.releasesUrl(cfg)
        if (url.isBlank() || url.contains("USER/lamovietv")) {
            status.text = "Configura releases_url en assets/endpoints.json (tu repo)."
            return
        }
        status.text = "Buscando actualización..."
        lifecycleScope.launch {
            try {
                val body = api.fetchText(url)
                val j = JSONObject(body)
                val tag = j.optString("tag_name", "")
                val html = j.optString("html_url", "")
                val current = runCatching { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" }.getOrDefault("?")
                status.text = "Actual: $current / Último release: $tag\n$html"
                if (html.isNotBlank()) {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(html)))
                }
            } catch (e: Exception) {
                status.text = "Error: ${e.message?.take(80)}"
            }
        }
    }

    private fun clearCache() {
        // clear webview/app caches but keep image/http caches? we clear all to honor "borrar cache"
        cacheDir.deleteRecursively()
        // also webview data
        val webview = File(cacheDir.parentFile, "app_webview")
        if (webview.exists()) webview.deleteRecursively()
        cacheDir.mkdirs()
        status.text = "Caché borrada."
        refreshInfo()
    }

    private fun cacheSizeMb(): Long {
        fun size(f: File?): Long {
            if (f == null || !f.exists()) return 0L
            if (f.isFile) return f.length()
            return f.listFiles()?.sumOf { size(it) } ?: 0L
        }
        val total = size(cacheDir) + size(File(cacheDir.parentFile, "app_webview"))
        return total / (1024L * 1024L)
    }
}
