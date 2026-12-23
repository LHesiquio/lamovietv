package com.lamovie.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Favorites {
    private const val PREF = "fav_prefs"
    private const val KEY = "favorites"
    @Volatile private var cachedIds: Set<Int>? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun all(ctx: Context): MutableList<PostItem> {
        val raw = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val out = mutableListOf<PostItem>()
        for (i in 0 until arr.length()) out.add(PostItem.fromJson(arr.getJSONObject(i)))
        return out
    }

    // Called on every card bind: keep favorite ids in memory instead of re-parsing JSON.
    fun isFav(ctx: Context, id: Int): Boolean {
        val ids = cachedIds ?: all(ctx).mapTo(HashSet()) { it.id }.also { cachedIds = it }
        return id in ids
    }

    fun toggle(ctx: Context, item: PostItem): Boolean {
        val list = all(ctx)
        val exists = list.indexOfFirst { it.id == item.id }
        if (exists >= 0) list.removeAt(exists) else list.add(0, item)
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("_id", it.id); put("title", it.title); put("overview", it.overview)
                put("slug", it.slug); put("type", it.type); put("rating", it.rating)
                put("release_date", it.releaseDate.ifBlank { it.year }); put("runtime", it.runtime)
                put("original_title", it.originalTitle); put("certification", it.certification)
                put("genres", JSONArray(it.genres)); put("lang", JSONArray(it.langIds))
                put("tagline", it.tagline); put("vote_count", it.voteCount)
                put("community_rating", it.communityRating); put("community_vote_count", it.communityVotes)
                put("images", JSONObject().apply { put("poster", it.poster); put("backdrop", it.backdrop) })
            })
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
        cachedIds = list.mapTo(HashSet()) { it.id }
        return exists < 0
    }
}
