package com.lamovie.tv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

class Api(private val ctx: Context) {
    private val http get() = (ctx.applicationContext as App).http
    private val cfg get() = Config.load(ctx)

    companion object {
        const val PAGE_SIZE = 21
    }

    private suspend fun getJson(url: String): JSONObject = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Android TV) LaMovieTV/1.0")
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            JSONObject(body)
        }
    }

    private fun parsePosts(root: JSONObject): List<PostItem> {
        if (root.optBoolean("error", false)) return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        val posts = data.optJSONArray("posts") ?: return emptyList()
        return (0 until posts.length()).map { PostItem.fromJson(posts.getJSONObject(it)) }
    }

    suspend fun listing(type: String, page: Int, orderBy: String = "latest"): List<PostItem> {
        val url = Config.url(cfg, "listing", mapOf(
            "type" to type, "page" to page.toString(), "orderBy" to orderBy, "limit" to PAGE_SIZE.toString()
        ))
        return parsePosts(getJson(url))
    }

    suspend fun upcoming(): List<PostItem> = parsePosts(getJson(Config.url(cfg, "upcoming")))

    suspend fun sliders(): List<PostItem> {
        val url = Config.url(cfg, "sliders", mapOf("limit" to "9"))
        return parsePosts(getJson(url))
    }

    suspend fun search(q: String, page: Int): List<PostItem> {
        val url = Config.url(cfg, "search", mapOf(
            "q" to URLEncoder.encode(q, "UTF-8"), "page" to page.toString(), "limit" to PAGE_SIZE.toString()
        ))
        return parsePosts(getJson(url))
    }

    suspend fun episodes(showId: Int, season: Int): Pair<List<String>, List<EpisodeItem>> {
        val url = Config.url(cfg, "episodes", mapOf("id" to showId.toString(), "season" to season.toString()))
        val data = getJson(url).optJSONObject("data") ?: return Pair(emptyList(), emptyList())
        val seasonsArr = data.optJSONArray("seasons")
        val seasons = mutableListOf<String>()
        if (seasonsArr != null) for (i in 0 until seasonsArr.length()) seasons.add(seasonsArr.optString(i))
        val posts = data.optJSONArray("posts")
        val eps = mutableListOf<EpisodeItem>()
        if (posts != null) for (i in 0 until posts.length()) eps.add(EpisodeItem.fromJson(posts.getJSONObject(i)))
        return Pair(seasons, eps)
    }

    suspend fun embeds(postId: Int, type: String): List<EmbedItem> {
        val key = if (type == "movies" || type == "movie") "player_movie" else "player_episode"
        val url = Config.url(cfg, key, mapOf("id" to postId.toString()))
        val data = getJson(url).optJSONObject("data") ?: return emptyList()
        val arr = data.optJSONArray("embeds") ?: return emptyList()
        val out = mutableListOf<EmbedItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val u = o.optString("url")
            if (u.isNotBlank()) out.add(EmbedItem(u, o.optString("lang"), o.optString("server"), o.optString("quality")))
        }
        return out
    }

    suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", "LaMovieTV/1.0").build()
        http.newCall(req).execute().use { it.body?.string().orEmpty() }
    }
}
