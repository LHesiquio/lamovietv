package com.lamovie.tv

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class EpisodeAdapter(
    private val onClick: (EpisodeItem) -> Unit
) : RecyclerView.Adapter<EpisodeAdapter.VH>() {

    private var items: List<EpisodeItem> = emptyList()

    fun submit(list: List<EpisodeItem>) {
        items = list
        notifyDataSetChanged()
    }

    fun refresh() {
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_episode, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        private val title: TextView = v.findViewById(R.id.epTitle)
        private val watched: TextView = v.findViewById(R.id.epWatched)
        private var episode: EpisodeItem? = null

        init {
            v.setOnClickListener { episode?.let(onClick) }
        }

        fun bind(ep: EpisodeItem) {
            episode = ep
            val ctx = itemView.context
            title.text = "T${ep.season} E${ep.episode} - ${ep.title}"
            val seen = Watched.isWatched(ctx, ep.id)
            title.setTextColor(ContextCompat.getColor(ctx, if (seen) R.color.muted else R.color.text))
            watched.visibility = if (seen) View.VISIBLE else View.GONE
        }
    }
}
