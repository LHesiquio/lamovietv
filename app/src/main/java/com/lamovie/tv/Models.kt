package com.lamovie.tv

import org.json.JSONArray
import org.json.JSONObject
import java.io.Serializable

data class PostItem(
    val id: Int,
    val title: String,
    val overview: String,
    val slug: String,
    val type: String,
    val poster: String,
    val backdrop: String,
    val rating: String,
    val year: String,
    val runtime: String,
    val originalTitle: String = "",
    val certification: String = "",
    val genres: List<Int> = emptyList(),
    val langIds: List<Int> = emptyList(),
    val tagline: String = "",
    val releaseDate: String = "",
    val voteCount: String = "",
    val communityRating: String = "",
    val communityVotes: Int = 0
) : Serializable {
    companion object {
        private fun ints(arr: JSONArray?): List<Int> {
            if (arr == null) return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optInt(it, -1).takeIf { v -> v > 0 } }
        }

        fun fromJson(o: JSONObject): PostItem {
            val images = o.optJSONObject("images")
            val poster = images?.optString("poster") ?: o.optString("poster")
            val backdrop = images?.optString("backdrop") ?: ""
            val releaseDate = o.optString("release_date")
            val year = releaseDate.take(4).ifEmpty {
                val years = o.optJSONArray("years")
                if (years != null && years.length() > 0) years.optString(0) else ""
            }
            return PostItem(
                id = o.optInt("_id", o.optInt("id")),
                title = o.optString("title"),
                overview = o.optString("overview"),
                slug = o.optString("slug"),
                type = o.optString("type", "movies"),
                poster = poster ?: "",
                backdrop = backdrop ?: "",
                rating = o.optString("rating", ""),
                year = year,
                runtime = o.optString("runtime", ""),
                originalTitle = o.optString("original_title", ""),
                certification = o.optString("certification", ""),
                genres = ints(o.optJSONArray("genres")),
                langIds = ints(o.optJSONArray("lang")),
                tagline = o.optString("tagline", ""),
                releaseDate = releaseDate,
                voteCount = o.optString("vote_count", ""),
                communityRating = o.optString("community_rating", ""),
                communityVotes = o.optInt("community_vote_count", 0)
            )
        }
    }
}

data class EpisodeItem(
    val id: Int,
    val title: String,
    val season: Int,
    val episode: Int
) : Serializable {
    companion object {
        fun fromJson(o: JSONObject): EpisodeItem = EpisodeItem(
            id = o.optInt("_id"),
            title = o.optString("title"),
            season = o.optInt("season_number"),
            episode = o.optInt("episode_number")
        )
    }
}

data class EmbedItem(val url: String, val lang: String, val server: String, val quality: String) : Serializable
