package com.lamovie.tv

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var api: Api
    private lateinit var gridAdapter: PostAdapter
    private lateinit var homeAdapter: HomeAdapter
    private lateinit var homeList: RecyclerView
    private lateinit var grid: RecyclerView
    private lateinit var gridLm: GridLayoutManager
    private lateinit var status: TextView
    private lateinit var homeSkeleton: android.view.ViewGroup
    private lateinit var gridSkeleton: android.view.ViewGroup
    private val tabs = mutableMapOf<String, TextView>()

    private var mode = "home" // home|movies|tvshows|animes|upcoming|favs|search
    private var query = ""
    private var page = 1
    private var loading = false
    private var gridHasMore = true
    private var loadToken = 0

    private val homeSections = listOf(
        HomeSection("Películas recién añadidas", "movies"),
        HomeSection("Series recién añadidas", "tvshows"),
        HomeSection("Series actualizadas", "tvshows", "post_modified"),
        HomeSection("Animes recién añadidos", "animes"),
        HomeSection("Próximamente", "upcoming", upcoming = true)
    )
    private var homeStarted = false
    private var homeLoading = false
    private var homePending = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        api = Api(this)
        status = findViewById(R.id.statusText)
        homeList = findViewById(R.id.homeList)
        grid = findViewById(R.id.grid)
        homeSkeleton = findViewById(R.id.homeSkeleton)
        gridSkeleton = findViewById(R.id.gridSkeleton)

        gridAdapter = PostAdapter { openDetail(it) }
        gridLm = GridLayoutManager(this, 6)
        grid.layoutManager = gridLm
        grid.adapter = gridAdapter
        grid.itemAnimator = null
        grid.setHasFixedSize(true)
        grid.setItemViewCacheSize(12)
        grid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading) return
                if (mode == "home" || mode == "favs") return
                if (gridLm.findLastVisibleItemPosition() >= gridAdapter.itemCount - 6) loadGridPage()
            }
        })

        val rowPool = RecyclerView.RecycledViewPool().apply {
            setMaxRecycledViews(0, 24) // poster cards shared across all home rows
        }
        homeAdapter = HomeAdapter(
            onClick = { openDetail(it) },
            onLoadMore = { loadSection(it) },
            pool = rowPool
        )
        homeList.layoutManager = LinearLayoutManager(this)
        homeList.adapter = homeAdapter
        homeList.itemAnimator = null
        homeList.setItemViewCacheSize(6)

        tabs["home"] = findViewById<TextView>(R.id.tabHome).also { it.setOnClickListener { switchMode("home") } }
        tabs["movies"] = findViewById<TextView>(R.id.tabMovies).also { it.setOnClickListener { switchMode("movies") } }
        tabs["tvshows"] = findViewById<TextView>(R.id.tabTv).also { it.setOnClickListener { switchMode("tvshows") } }
        tabs["animes"] = findViewById<TextView>(R.id.tabAnime).also { it.setOnClickListener { switchMode("animes") } }
        tabs["upcoming"] = findViewById<TextView>(R.id.tabUpcoming).also { it.setOnClickListener { switchMode("upcoming") } }
        tabs["favs"] = findViewById<TextView>(R.id.tabFavs).also { it.setOnClickListener { switchMode("favs") } }

        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        val input = findViewById<EditText>(R.id.searchInput)
        findViewById<Button>(R.id.btnSearch).setOnClickListener { doSearch(input.text.toString()) }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { doSearch(input.text.toString()); true } else false
        }

        switchMode("home")
        tabs["home"]?.requestFocus()
    }

    override fun onResume() {
        super.onResume()
        if (mode == "favs") showFavs()
    }

    private fun switchMode(m: String) {
        mode = m
        page = 1
        loading = false
        gridHasMore = true
        loadToken++
        tabs.forEach { (k, v) -> v.isSelected = k == m }
        if (m == "home") {
            Skeleton.stop(gridSkeleton)
            homeList.visibility = View.VISIBLE
            grid.visibility = View.GONE
            status.text = ""
            if (!homeStarted) {
                homeStarted = true
                loadHome()
            } else if (homeLoading) {
                Skeleton.start(homeSkeleton)
            }
        } else {
            Skeleton.stop(homeSkeleton)
            homeList.visibility = View.GONE
            grid.visibility = View.VISIBLE
            gridAdapter.submit(emptyList())
            if (m == "favs") {
                Skeleton.stop(gridSkeleton)
                showFavs()
                return
            }
            loadGridPage()
        }
    }

    private fun loadHome() {
        homeAdapter.setSections(homeSections)
        homeLoading = true
        homePending = homeSections.size
        Skeleton.fillHome(homeSkeleton)
        Skeleton.start(homeSkeleton)
        lifecycleScope.launch {
            try {
                val slides = api.sliders()
                if (slides.isNotEmpty()) {
                    homeAdapter.setHero(slides)
                    // inserting at 0 keeps the old top row anchored; bring hero into view
                    if (mode == "home") homeList.scrollToPosition(0)
                }
            } catch (e: Exception) {
                android.util.Log.w("LaMovie", "sliders failed", e)
            }
        }
        homeSections.forEach { loadSection(it) }
    }

    private fun loadSection(s: HomeSection) {
        if (s.loading || !s.hasMore) return
        s.loading = true
        val p = s.nextPage
        val first = p == 1
        lifecycleScope.launch {
            try {
                val items = if (s.upcoming) api.upcoming() else api.listing(s.type, p, s.orderBy)
                if (s.upcoming) {
                    s.hasMore = false
                } else if (items.size >= Api.PAGE_SIZE) {
                    s.nextPage = p + 1
                } else {
                    s.hasMore = false
                }
                if (p == 1) {
                    s.items.clear()
                    s.items.addAll(items)
                    s.version++
                    s.adapter?.submit(s.items)
                } else if (items.isNotEmpty()) {
                    s.items.addAll(items)
                    s.version++
                    s.adapter?.append(items)
                }
            } catch (_: Exception) {
            } finally {
                s.loading = false
                if (first && homePending > 0) {
                    homePending--
                    if (homePending == 0) {
                        homeLoading = false
                        if (mode == "home") Skeleton.stop(homeSkeleton)
                    }
                }
            }
        }
    }

    private fun loadGridPage() {
        if (loading || mode == "home" || mode == "favs" || !gridHasMore) return
        loading = true
        val first = page == 1
        if (first) {
            status.text = ""
            Skeleton.fillGrid(gridSkeleton, 3)
            Skeleton.start(gridSkeleton)
        } else {
            gridAdapter.setLoadingMore(true)
        }
        val p = page
        val m = mode
        val token = loadToken
        lifecycleScope.launch {
            try {
                val items = when {
                    m == "search" -> api.search(query, p)
                    m == "upcoming" -> api.upcoming()
                    else -> api.listing(m, p, "latest")
                }
                if (token != loadToken) return@launch
                if (p == 1) gridAdapter.submit(items) else gridAdapter.append(items)
                if (m == "upcoming" || items.size < Api.PAGE_SIZE) gridHasMore = false else page = p + 1
                status.text = if (gridAdapter.itemCount == 0) "Sin resultados" else ""
            } catch (e: Exception) {
                if (token == loadToken) status.text = "Error: ${e.message?.take(60)}"
            } finally {
                if (token == loadToken) {
                    loading = false
                    if (first) Skeleton.stop(gridSkeleton)
                    gridAdapter.setLoadingMore(false)
                }
            }
        }
    }

    private fun doSearch(q: String) {
        val t = q.trim()
        if (t.length < 3) {
            status.text = "Escribe al menos 3 letras"
            return
        }
        query = t
        page = 1
        loading = false
        gridHasMore = true
        loadToken++
        mode = "search"
        tabs.forEach { (_, v) -> v.isSelected = false }
        homeList.visibility = View.GONE
        grid.visibility = View.VISIBLE
        gridAdapter.submit(emptyList())
        loadGridPage()
    }

    private fun showFavs() {
        val favs = Favorites.all(this)
        gridAdapter.submit(favs)
        status.text = if (favs.isEmpty()) "Sin favoritos" else "${favs.size} favoritos"
    }

    private fun openDetail(item: PostItem) {
        val i = Intent(this, DetailActivity::class.java)
        i.putExtra("post", item)
        startActivity(i)
    }
}
