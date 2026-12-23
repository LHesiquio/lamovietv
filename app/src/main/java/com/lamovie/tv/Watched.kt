package com.lamovie.tv

import android.content.Context

// Locally persisted set of episode ids that were opened at least once.
object Watched {
    private const val PREF = "watched_prefs"
    private const val KEY = "episode_ids"
    @Volatile private var cached: Set<Int>? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun ids(ctx: Context): Set<Int> {
        cached?.let { return it }
        val raw = prefs(ctx).getStringSet(KEY, emptySet()) ?: emptySet()
        val loaded = raw.mapNotNull { it.toIntOrNull() }.toHashSet()
        cached = loaded
        return loaded
    }

    fun isWatched(ctx: Context, episodeId: Int): Boolean = episodeId in ids(ctx)

    fun markWatched(ctx: Context, episodeId: Int) {
        if (episodeId <= 0) return
        val current = ids(ctx)
        if (episodeId in current) return
        val next = current + episodeId
        cached = next
        prefs(ctx).edit().putStringSet(KEY, next.mapTo(HashSet()) { it.toString() }).apply()
    }
}
