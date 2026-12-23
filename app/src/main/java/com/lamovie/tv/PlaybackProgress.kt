package com.lamovie.tv

import android.content.Context

// Saved playback position per movie/episode so playback can resume where it stopped.
object PlaybackProgress {
    private const val PREF = "progress_prefs"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun key(type: String, id: Int): String =
        (if (type == "movies" || type == "movie") "movie:" else "episode:") + id

    fun get(ctx: Context, type: String, id: Int): Long {
        if (id <= 0) return 0L
        return prefs(ctx).getLong(key(type, id), 0L)
    }

    fun save(ctx: Context, type: String, id: Int, positionMs: Long) {
        if (id <= 0 || positionMs <= 0L) return
        prefs(ctx).edit().putLong(key(type, id), positionMs).apply()
    }

    fun clear(ctx: Context, type: String, id: Int) {
        if (id <= 0) return
        prefs(ctx).edit().remove(key(type, id)).apply()
    }
}
