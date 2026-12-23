package com.lamovie.tv

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import coil.load

class PostAdapter(
    private val onClick: (PostItem) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<PostItem>()
    private var loadingMore = false

    fun submit(list: List<PostItem>) {
        loadingMore = false
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun append(list: List<PostItem>) {
        val start = items.size
        items.addAll(list)
        notifyItemRangeInserted(start, list.size)
    }

    // adds one row of skeleton cards at the end while the next grid page loads
    fun setLoadingMore(show: Boolean) {
        if (loadingMore == show) return
        loadingMore = show
        if (show) notifyItemRangeInserted(items.size, 6) else notifyItemRangeRemoved(items.size, 6)
    }

    override fun getItemCount(): Int = items.size + if (loadingMore) 6 else 0

    override fun getItemViewType(position: Int): Int = if (position >= items.size) TYPE_SKELETON else TYPE_POSTER

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_SKELETON) {
            SkeletonVH(inflater.inflate(R.layout.item_skeleton_poster, parent, false))
        } else {
            VH(inflater.inflate(R.layout.item_poster, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is VH) holder.bind(items[position])
    }

    class SkeletonVH(v: View) : RecyclerView.ViewHolder(v)

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        private val poster: ImageView = v.findViewById(R.id.poster)
        private val name: TextView = v.findViewById(R.id.name)
        private val sub: TextView = v.findViewById(R.id.sub)
        private val cert: TextView = v.findViewById(R.id.cert)
        private val langs: TextView = v.findViewById(R.id.langs)
        private val tmdbBadge: TextView = v.findViewById(R.id.tmdbBadge)
        private val rating: TextView = v.findViewById(R.id.rating)
        private val year: TextView = v.findViewById(R.id.year)
        private val playIcon: ImageView = v.findViewById(R.id.playIcon)
        private val more: TextView = v.findViewById(R.id.more)
        private var item: PostItem? = null
        private var fav = false

        init {
            itemView.setOnClickListener { item?.let(onClick) }
            itemView.setOnLongClickListener { toggleFav(); true }
            itemView.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_MENU) {
                    toggleFav()
                    true
                } else false
            }
            // alpha instead of visibility: no layout pass on every D-pad focus move
            itemView.setOnFocusChangeListener { _, focused ->
                playIcon.alpha = if (focused) 1f else 0f
            }
        }

        private fun show(v: View, visible: Boolean) {
            val target = if (visible) View.VISIBLE else View.GONE
            if (v.visibility != target) v.visibility = target
        }

        private fun refreshFav() {
            val ctx = itemView.context
            more.text = if (fav) "♥" else "⋮"
            more.setTextColor(ContextCompat.getColor(ctx, if (fav) R.color.accent else R.color.muted))
        }

        private fun toggleFav() {
            val current = item ?: return
            fav = Favorites.toggle(itemView.context, current)
            refreshFav()
            Toast.makeText(itemView.context, if (fav) "Añadido a favoritos" else "Quitado de favoritos", Toast.LENGTH_SHORT).show()
        }

        fun bind(post: PostItem) {
            item = post
            val ctx = itemView.context
            val url = Config.imageUrl(Config.load(ctx), post.poster)
            poster.load(url)
            val hasYear = post.year.isNotBlank() && !post.title.contains("(${post.year})")
            name.text = if (hasYear) "${post.title} (${post.year})" else post.title
            sub.text = post.originalTitle
            show(sub, post.originalTitle.isNotBlank())

            cert.text = post.certification
            show(cert, post.certification.isNotBlank())
            val lang = Taxonomy.langShort(post.langIds)
            langs.text = lang
            show(langs, lang.isNotBlank())

            val hasRating = HomeAdapter.isValidRating(post.rating)
            rating.text = post.rating
            show(tmdbBadge, hasRating)
            show(rating, hasRating)
            year.text = post.year
            show(year, post.year.isNotBlank())

            playIcon.alpha = if (itemView.isFocused) 1f else 0f
            fav = Favorites.isFav(ctx, post.id)
            refreshFav()
        }
    }

    companion object {
        private const val TYPE_POSTER = 0
        private const val TYPE_SKELETON = 1
    }
}
