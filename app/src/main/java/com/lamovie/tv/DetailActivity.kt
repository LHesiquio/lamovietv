package com.lamovie.tv

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.launch

class DetailActivity : AppCompatActivity() {
    private lateinit var api: Api
    private lateinit var item: PostItem
    private lateinit var episodesList: RecyclerView
    private lateinit var episodesSkeleton: LinearLayout
    private lateinit var episodesLabel: TextView
    private lateinit var episodeAdapter: EpisodeAdapter
    private var loadedEpisodes: List<EpisodeItem> = emptyList()
    private var seasonsToken = 0

    private val dp get() = resources.displayMetrics.density

    private fun dpi(v: Int): Int = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)
        api = Api(this)
        item = (intent.getSerializableExtra("post") as? PostItem) ?: run { finish(); return }

        val cfg = Config.load(this)
        val backdrop = Config.imageUrl(cfg, item.backdrop).ifBlank { Config.imageUrl(cfg, item.poster) }
        findViewById<ImageView>(R.id.detailBackdrop).load(backdrop)
        findViewById<ImageView>(R.id.poster).load(Config.imageUrl(cfg, item.poster))
        findViewById<TextView>(R.id.title).text = item.title
        val origTitle = findViewById<TextView>(R.id.origTitle)
        origTitle.text = item.originalTitle
        origTitle.visibility = if (item.originalTitle.isBlank() || item.originalTitle == item.title) View.GONE else View.VISIBLE

        buildMeta()
        buildRating()
        findViewById<TextView>(R.id.overview).text = item.overview.ifBlank { "Sin descripción." }

        val btnFav = findViewById<ImageView>(R.id.btnFav)
        fun refreshFav() {
            val fav = Favorites.isFav(this, item.id)
            btnFav.setImageResource(if (fav) R.drawable.ic_heart else R.drawable.ic_heart_outline)
            btnFav.contentDescription = if (fav) "Quitar de favoritos" else "Agregar a favoritos"
        }
        refreshFav()
        btnFav.setOnClickListener {
            val added = Favorites.toggle(this, item)
            refreshFav()
            Toast.makeText(this, if (added) "Añadido a favoritos" else "Quitado de favoritos", Toast.LENGTH_SHORT).show()
        }

        val btnPlay = findViewById<Button>(R.id.btnPlay)
        val bigPlay = findViewById<ImageView>(R.id.bigPlay)
        val episodesHeader = findViewById<View>(R.id.episodesHeader)
        episodesLabel = findViewById(R.id.episodesLabel)
        val seasonsContainer = findViewById<LinearLayout>(R.id.seasonsContainer)
        episodesList = findViewById(R.id.episodesList)
        episodesSkeleton = findViewById(R.id.episodesSkeleton)
        episodesList.layoutManager = GridLayoutManager(this, 2)
        episodesList.itemAnimator = null
        episodesList.setHasFixedSize(true)
        episodesList.setItemViewCacheSize(12)
        episodeAdapter = EpisodeAdapter { ep ->
            Watched.markWatched(this, ep.id)
            episodeAdapter.refresh()
            val idx = loadedEpisodes.indexOfFirst { it.id == ep.id }
            if (idx >= 0) {
                play(ep.id, "episodes", "T${ep.season}E${ep.episode} - ${item.title}", ep.id, loadedEpisodes, idx)
            }
        }
        episodesList.adapter = episodeAdapter

        val isMovie = item.type == "movies" || item.type == "movie"
        if (isMovie) {
            btnPlay.visibility = View.VISIBLE
            bigPlay.visibility = View.VISIBLE
            episodesHeader.visibility = View.GONE
            val start = View.OnClickListener { play(item.id, "movies", item.title, item.id) }
            btnPlay.setOnClickListener(start)
            bigPlay.setOnClickListener(start)
        } else {
            // series/anime: playback is per-episode (player type=episodes)
            btnPlay.visibility = View.GONE
            bigPlay.visibility = View.GONE
            episodesHeader.visibility = View.VISIBLE
            episodesLabel.visibility = View.VISIBLE
            loadSeasons(seasonsContainer, 1)
        }
    }

    private fun buildMeta() {
        val container = findViewById<LinearLayout>(R.id.metaContainer)
        container.removeAllViews()
        val runtime = item.runtime.toDoubleOrNull()?.let {
            val total = it.toInt()
            val h = total / 60
            val m = total % 60
            if (h > 0) "${h}h ${m}m" else "${m}m"
        } ?: item.runtime
        val genres = Taxonomy.genreNames(item.genres).joinToString(" • ")
        val langs = Taxonomy.langNames(item.langIds)
        addMetaRow(container, listOf(
            "Título original" to item.originalTitle,
            "Eslogan" to item.tagline,
            "Clasificación" to item.certification
        ))
        addMetaRow(container, listOf(
            "Fecha de estreno" to item.releaseDate.ifBlank { item.year },
            "Géneros" to genres,
            "Rating" to item.rating,
            "Votos" to item.voteCount,
            "Duración" to runtime
        ))
        addMetaRow(container, listOf("Idioma" to langs))
    }

    private fun addMetaRow(container: LinearLayout, pairs: List<Pair<String, String>>) {
        val cells = pairs.filter { it.second.isNotBlank() }
        if (cells.isEmpty()) return
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dpi(10) }
        }
        cells.forEachIndexed { idx, (label, value) ->
            val cell = LayoutInflater.from(this).inflate(R.layout.item_meta_cell, row, false)
            cell.findViewById<TextView>(R.id.metaLabel).text = label
            cell.findViewById<TextView>(R.id.metaValue).text = value
            cell.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (idx > 0) marginStart = dpi(14)
            }
            row.addView(cell)
        }
        container.addView(row)
    }

    private fun buildRating() {
        val row = findViewById<LinearLayout>(R.id.ratingRow)
        val value = findViewById<TextView>(R.id.ratingValue)
        val votes = findViewById<TextView>(R.id.ratingVotes)
        val hasTmdb = HomeAdapter.isValidRating(item.rating)
        val hasCommunity = (item.communityRating.toFloatOrNull() ?: 0f) > 0f
        if (!hasTmdb && !hasCommunity) {
            row.visibility = View.GONE
            return
        }
        row.visibility = View.VISIBLE
        value.text = if (hasTmdb) item.rating else "--"
        val parts = mutableListOf<String>()
        if (hasCommunity) parts.add("★ ${item.communityRating}")
        if (item.voteCount.isNotBlank()) parts.add("${item.voteCount} votos")
        votes.text = parts.joinToString("  •  ")
    }

    override fun onResume() {
        super.onResume()
        if (::episodeAdapter.isInitialized) episodeAdapter.refresh()
    }

    private fun loadSeasons(container: LinearLayout, defaultSeason: Int) {
        if (!::episodesList.isInitialized) return
        val token = ++seasonsToken
        episodesList.visibility = View.INVISIBLE
        episodesSkeleton.visibility = View.VISIBLE
        Skeleton.fillEpisodes(episodesSkeleton, 4)
        Skeleton.startAnim(episodesSkeleton)
        lifecycleScope.launch {
            try {
                val (seasons, eps) = api.episodes(item.id, defaultSeason)
                if (token != seasonsToken) return@launch
                renderSeasons(container, seasons, defaultSeason)
                renderEpisodes(eps)
                if (eps.isEmpty()) Toast.makeText(this@DetailActivity, "No hay episodios", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                if (token == seasonsToken) {
                    Toast.makeText(this@DetailActivity, "Error cargando episodios: ${e.message?.take(50)}", Toast.LENGTH_SHORT).show()
                }
            } finally {
                if (token == seasonsToken) {
                    Skeleton.stopAnim(episodesSkeleton)
                    episodesSkeleton.visibility = View.GONE
                    episodesList.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun renderEpisodes(eps: List<EpisodeItem>) {
        loadedEpisodes = eps
        episodesLabel.text = if (eps.isEmpty()) "EPISODIOS" else "EPISODIOS (${eps.size})"
        episodeAdapter.submit(eps)
        episodesList.scrollToPosition(0)
    }

    private fun renderSeasons(container: LinearLayout, seasons: List<String>, selected: Int) {
        container.removeAllViews()
        // seasons come as ["7","6",...]; show descending as given
        for (s in seasons) {
            val n = s.toIntOrNull() ?: continue
            val b = AppCompatButton(this).apply {
                text = "T$n"
                textSize = 12f
                setTextColor(Color.WHITE)
                isAllCaps = false
                includeFontPadding = false
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                setPadding(dpi(16), dpi(8), dpi(16), dpi(8))
                background = ContextCompat.getDrawable(this@DetailActivity,
                    if (n == selected) R.drawable.chip_selected_bg else R.drawable.chip_bg)
                stateListAnimator = null
                isFocusable = true
                isFocusableInTouchMode = true
                isClickable = true
                setOnClickListener { loadSeasons(container, n) }
            }
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = dpi(8)
            container.addView(b, lp)
        }
    }

    private fun play(
        postId: Int, type: String, title: String, idForPlayer: Int,
        episodes: List<EpisodeItem>? = null, episodeIndex: Int = -1
    ) {
        val i = Intent(this, PlayerActivity::class.java)
        i.putExtra("postId", idForPlayer)
        i.putExtra("type", type)
        i.putExtra("title", title)
        if (episodes != null) {
            i.putExtra("episodes", ArrayList(episodes))
            i.putExtra("episodeIndex", episodeIndex)
        }
        startActivity(i)
    }
}
