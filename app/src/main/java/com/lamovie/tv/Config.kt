package com.lamovie.tv

import android.content.Context
import org.json.JSONObject
import java.io.File

object Config {
    private const val FILE = "endpoints.json"
    @Volatile private var cached: JSONObject? = null

    @Synchronized
    fun load(ctx: Context): JSONObject {
        cached?.let { return it }
        val base = JSONObject(ctx.assets.open(FILE).bufferedReader().use { it.readText() })
        val override = File(ctx.filesDir, FILE)
        val result = if (!override.exists()) base else try {
            val o = JSONObject(override.readText())
            if (o.optInt("version", 0) >= base.optInt("version", 0)) o else base
        } catch (e: Exception) {
            base
        }
        cached = result
        return result
    }

    fun version(ctx: Context): Int = load(ctx).optInt("version", 0)

    fun saveOverride(ctx: Context, json: String): Result<Int> {
        return runCatching {
            val obj = JSONObject(json)
            val v = obj.optInt("version", -1)
            val base = obj.optString("base")
            val api = obj.optString("api")
            require(v > 0 && base.startsWith("http") && api.startsWith("/")) { "JSON inválido" }
            val current = version(ctx)
            require(v >= current) { "versión $v es menor que la actual ($current)" }
            File(ctx.filesDir, FILE).writeText(obj.toString())
            cached = null
            v
        }
    }

    fun clearOverride(ctx: Context) {
        File(ctx.filesDir, FILE).delete()
        cached = null
    }

    fun apiBase(cfg: JSONObject): String = cfg.optString("base").trimEnd('/') + cfg.optString("api")

    fun url(cfg: JSONObject, key: String, vars: Map<String, String> = emptyMap()): String {
        var path = cfg.optString(key)
        for ((k, v) in vars) path = path.replace("{$k}", v)
        return if (path.startsWith("http")) path else apiBase(cfg) + path
    }

    fun imageUrl(cfg: JSONObject, path: String?): String {
        if (path.isNullOrBlank()) return ""
        if (path.startsWith("http")) return path
        val clean = if (path.startsWith("/")) path else "/$path"
        // /thumbs,/backdrops,/logos are served from the site's uploads dir
        val base = cfg.optString("image_base").trimEnd('/')
        return base + clean
    }

    fun endpointsUrl(cfg: JSONObject): String = cfg.optString("endpoints_url")
    fun releasesUrl(cfg: JSONObject): String = cfg.optString("releases_url")
}
