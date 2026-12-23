package com.lamovie.tv

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load

class HomeSection(
    val title: String,
    val type: String,
    val orderBy: String = "latest",
    val upcoming: Boolean = false
) {
    val items = mutableListOf<PostItem>()
    var nextPage = 1
    var loading = false
    var hasMore = true
    var version = 0
    var adapter: PostAdapter? = null
}

class HomeAdapter(
    private val onClick: (PostItem) -> Unit,
    private val onLoadMore: (HomeSection) -> Unit,
    private val pool: RecyclerView.RecycledViewPool? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var hero: List<PostItem> = emptyList()
    val sections = mutableListOf<HomeSection>()

    private val hasHero get() = hero.isNotEmpty()

    fun setHero(list: List<PostItem>) {
        val had = hasHero
        hero = list
        val has = hasHero
        when {
            !had && has -> notifyItemInserted(0)
            had && !has -> notifyItemRemoved(0)
            had && has -> notifyItemChanged(0)
        }
    }

    fun setSections(list: List<HomeSection>) {
        sections.clear()
        sections.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = (if (hasHero) 1 else 0) + sections.size

    override fun getItemViewType(position: Int): Int =
        if (hasHero && position == 0) TYPE_HERO else TYPE_SECTION

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HERO) HeroVH(inflater.inflate(R.layout.item_hero, parent, false))
        else SectionVH(inflater.inflate(R.layout.item_section, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is HeroVH) holder.bind(hero)
        else (holder as SectionVH).bind(sections[position - (if (hasHero) 1 else 0)])
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder is HeroVH) holder.stop()
    }

    override fun onViewAttachedToWindow(holder: RecyclerView.ViewHolder) {
        if (holder is HeroVH) holder.start()
    }

    override fun onViewDetachedFromWindow(holder: RecyclerView.ViewHolder) {
        if (holder is HeroVH) holder.stop()
    }

    inner class HeroVH(v: View) : RecyclerView.ViewHolder(v) {
        private val image: ImageView = v.findViewById(R.id.heroImage)
        private val title: TextView = v.findViewById(R.id.heroTitle)
        private val meta: TextView = v.findViewById(R.id.heroMeta)
        private val ratingBadge: TextView = v.findViewById(R.id.heroRating)
        private val overview: TextView = v.findViewById(R.id.heroOverview)
        private val indexView: TextView = v.findViewById(R.id.heroIndex)
        private val thumbs: GridLayout = v.findViewById(R.id.heroThumbs)
        private val thumbFrames = mutableListOf<Pair<FrameLayout, ImageView>>()
        private var slides: List<PostItem> = emptyList()
        private var index = 0
        private val handler = Handler(Looper.getMainLooper())
        private val advance = object : Runnable {
            override fun run() {
                if (slides.size > 1) {
                    index = (index + 1) % slides.size
                    show()
                    handler.postDelayed(this, 6000)
                }
            }
        }

        init {
            v.setOnClickListener { slides.getOrNull(index)?.let(onClick) }
            v.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && slides.size > 1 &&
                    (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    index = if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) (index + 1) % slides.size
                    else (index - 1 + slides.size) % slides.size
                    show()
                    restartTimer()
                    true
                } else false
            }
        }

        fun bind(list: List<PostItem>) {
            slides = list
            index = 0
            buildThumbs()
            show()
            restartTimer()
        }

        fun start() = restartTimer()

        fun stop() = handler.removeCallbacks(advance)

        private fun restartTimer() {
            handler.removeCallbacks(advance)
            if (slides.size > 1) handler.postDelayed(advance, 6000)
        }

        private fun show() {
            val item = slides.getOrNull(index) ?: return
            val ctx = itemView.context
            val cfg = Config.load(ctx)
            val img = Config.imageUrl(cfg, item.backdrop).ifBlank { Config.imageUrl(cfg, item.poster) }
            image.load(img)
            title.text = item.title
            val genres = Taxonomy.genreNames(item.genres).take(3)
            meta.text = when {
                genres.isNotEmpty() -> genres.joinToString(" • ")
                item.year.isNotBlank() -> item.year
                else -> typeLabel(item.type)
            }
            if (isValidRating(item.rating)) {
                ratingBadge.text = "TMDB ${item.rating}"
                ratingBadge.visibility = View.VISIBLE
            } else {
                ratingBadge.visibility = View.GONE
            }
            overview.text = item.overview
            overview.visibility = if (item.overview.isBlank()) View.GONE else View.VISIBLE
            indexView.text = "${index + 1} / ${slides.size}"
            updateThumbSelection()
        }

        // 3x3 preview grid on the right, mirroring the site's hero thumbnails
        private fun buildThumbs() {
            thumbs.removeAllViews()
            thumbFrames.clear()
            val ctx = thumbs.context
            val cfg = Config.load(ctx)
            val density = ctx.resources.displayMetrics.density
            val gap = (4 * density).toInt()
            for (i in 0 until minOf(slides.size, 9)) {
                val s = slides[i]
                val frame = FrameLayout(ctx).apply {
                    layoutParams = GridLayout.LayoutParams().apply {
                        width = (80 * density).toInt()
                        height = (46 * density).toInt()
                        columnSpec = GridLayout.spec(i % 3)
                        rowSpec = GridLayout.spec(i / 3)
                        setMargins(gap, gap, gap, gap)
                    }
                    background = ContextCompat.getDrawable(ctx, R.drawable.poster_bg)
                    clipToOutline = true
                    isClickable = true
                    isFocusable = false
                    setOnClickListener {
                        index = i
                        show()
                        restartTimer()
                    }
                }
                val iv = ImageView(ctx).apply {
                    layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = null
                }
                val img = Config.imageUrl(cfg, s.backdrop).ifBlank { Config.imageUrl(cfg, s.poster) }
                iv.load(img)
                frame.addView(iv)
                thumbs.addView(frame)
                thumbFrames.add(frame to iv)
            }
        }

        private fun updateThumbSelection() {
            thumbFrames.forEachIndexed { i, (frame, iv) ->
                frame.foreground = if (i == index) ContextCompat.getDrawable(frame.context, R.drawable.thumb_active_ring) else null
                iv.alpha = if (i == index) 1f else 0.72f
            }
        }
    }

    inner class SectionVH(v: View) : RecyclerView.ViewHolder(v) {
        private val icon: ImageView = v.findViewById(R.id.sectionIcon)
        private val title: TextView = v.findViewById(R.id.sectionTitle)
        private val row: RecyclerView = v.findViewById(R.id.row)
        private var section: HomeSection? = null
        private var boundVersion = -1

        init {
            row.layoutManager = LinearLayoutManager(v.context, RecyclerView.HORIZONTAL, false).apply {
                initialPrefetchItemCount = 4
            }
            row.itemAnimator = null
            pool?.let { row.setRecycledViewPool(it) }
            row.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (dx <= 0) return
                    val lm = rv.layoutManager as LinearLayoutManager
                    val total = rv.adapter?.itemCount ?: 0
                    if (total > 0 && lm.findLastVisibleItemPosition() >= total - 5) {
                        section?.let(onLoadMore)
                    }
                }
            })
        }

        fun bind(s: HomeSection) {
            section = s
            title.text = s.title.uppercase()
            icon.setImageResource(when {
                s.upcoming -> R.drawable.ic_calendar
                s.type == "tvshows" -> R.drawable.ic_tv
                s.type == "animes" -> R.drawable.ic_anime
                else -> R.drawable.ic_section_movie
            })
            val ad = s.adapter ?: PostAdapter(onClick).also { s.adapter = it }
            if (row.adapter !== ad) {
                row.adapter = ad
                boundVersion = -1
            }
            if (boundVersion != s.version) {
                ad.submit(s.items)
                boundVersion = s.version
            }
        }
    }

    companion object {
        private const val TYPE_HERO = 0
        private const val TYPE_SECTION = 1

        fun typeLabel(type: String): String = when (type) {
            "movies", "movie" -> "Película"
            "tvshows", "tvshow" -> "Serie"
            "animes", "anime" -> "Anime"
            else -> type
        }

        fun isValidRating(r: String): Boolean {
            val n = r.toFloatOrNull() ?: return false
            return n > 0f
        }
    }
}
