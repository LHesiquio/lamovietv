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
        notifyDataSetChanged()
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

        fun bind(item: PostItem) {
            val ctx = itemView.context
            val cfg = Config.load(ctx)
            poster.load(Config.imageUrl(cfg, item.poster))
            val hasYear = item.year.isNotBlank() && !item.title.contains("(${item.year})")
            name.text = if (hasYear) "${item.title} (${item.year})" else item.title
            sub.text = item.originalTitle
            sub.visibility = if (item.originalTitle.isBlank()) View.GONE else View.VISIBLE

            cert.text = item.certification
            cert.visibility = if (item.certification.isBlank()) View.GONE else View.VISIBLE
            val lang = Taxonomy.langShort(item.langIds)
            langs.text = lang
            langs.visibility = if (lang.isBlank()) View.GONE else View.VISIBLE

            if (HomeAdapter.isValidRating(item.rating)) {
                tmdbBadge.visibility = View.VISIBLE
                rating.text = item.rating
                rating.visibility = View.VISIBLE
            } else {
                tmdbBadge.visibility = View.GONE
                rating.visibility = View.GONE
            }
            year.text = item.year
            year.visibility = if (item.year.isBlank()) View.GONE else View.VISIBLE

            playIcon.visibility = View.GONE
            itemView.scaleX = 1f
            itemView.scaleY = 1f

            var fav = Favorites.isFav(ctx, item.id)
            fun refreshFav() {
                more.text = if (fav) "♥" else "⋮"
                more.setTextColor(ContextCompat.getColor(ctx, if (fav) R.color.accent else R.color.muted))
            }
            fun toggleFav() {
                fav = Favorites.toggle(ctx, item)
                refreshFav()
                Toast.makeText(ctx, if (fav) "Añadido a favoritos" else "Quitado de favoritos", Toast.LENGTH_SHORT).show()
            }
            refreshFav()

            itemView.setOnClickListener { onClick(item) }
            itemView.setOnLongClickListener { toggleFav(); true }
            itemView.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_MENU) {
                    toggleFav()
                    true
                } else false
            }
            itemView.setOnFocusChangeListener { view, focused ->
                playIcon.visibility = if (focused) View.VISIBLE else View.GONE
                view.animate().scaleX(if (focused) 1.03f else 1f).scaleY(if (focused) 1.03f else 1f).setDuration(100).start()
            }
        }
    }

    companion object {
        private const val TYPE_POSTER = 0
        private const val TYPE_SKELETON = 1
    }
}
