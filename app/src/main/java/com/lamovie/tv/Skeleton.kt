package com.lamovie.tv

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

// Shimmer-style placeholders shown while content loads (pulsing alpha: cheap on low-end TV boxes)
object Skeleton {
    private const val COLOR = 0xFF242731.toInt()

    private fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    private fun block(ctx: Context, w: Int, h: Int): View = View(ctx).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 8).toFloat()
            setColor(COLOR)
        }
        layoutParams = LinearLayout.LayoutParams(w, h)
    }

    private fun cell(ctx: Context, imgH: Int): View {
        val cell = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
        }
        val img = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 10).toFloat()
                setColor(COLOR)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, imgH))
        }
        val line1 = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 5).toFloat()
                setColor(COLOR)
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 11)).apply { topMargin = dp(ctx, 8) }
        }
        val line2 = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 5).toFloat()
                setColor(COLOR)
            }
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 85), dp(ctx, 9)).apply { topMargin = dp(ctx, 6) }
        }
        cell.addView(img)
        cell.addView(line1)
        cell.addView(line2)
        return cell
    }

    private fun posterRow(ctx: Context, imgH: Int): LinearLayout {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        repeat(6) {
            val c = cell(ctx, imgH)
            c.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(c)
        }
        return row
    }

    fun fillHome(container: ViewGroup) {
        val ctx = container.context
        container.removeAllViews()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 8))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val hero = block(ctx, ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 300)).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 12).toFloat()
                setColor(COLOR)
            }
        }
        root.addView(hero)
        repeat(2) {
            val title = block(ctx, dp(ctx, 180), dp(ctx, 18)).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 180), dp(ctx, 18)).apply { topMargin = dp(ctx, 16); bottomMargin = dp(ctx, 4) }
            }
            root.addView(title)
            root.addView(posterRow(ctx, 196))
        }
        container.addView(root)
    }

    fun fillGrid(container: ViewGroup, rows: Int = 2) {
        val ctx = container.context
        container.removeAllViews()
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        repeat(rows) { root.addView(posterRow(ctx, 196)) }
        container.addView(root)
    }

    fun fillEpisodes(container: LinearLayout, count: Int = 5) {
        val ctx = container.context
        container.removeAllViews()
        repeat(count) {
            val row = View(ctx).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(ctx, 8).toFloat()
                    setColor(COLOR)
                }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 48)).apply { bottomMargin = dp(ctx, 8) }
            }
            container.addView(row)
        }
    }

    private fun animTarget(v: View): View = (v as? ViewGroup)?.getChildAt(0) ?: v

    fun startAnim(v: View) {
        stopAnim(v)
        v.visibility = View.VISIBLE
        val anim = ValueAnimator.ofFloat(0.55f, 1f).apply {
            duration = 850
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { v.alpha = it.animatedValue as Float }
            start()
        }
        v.setTag(R.id.skeleton_anim, anim)
    }

    fun stopAnim(v: View) {
        (v.getTag(R.id.skeleton_anim) as? ValueAnimator)?.cancel()
        v.setTag(R.id.skeleton_anim, null)
        v.alpha = 1f
    }

    fun start(overlay: View) {
        stop(overlay)
        overlay.visibility = View.VISIBLE
        startAnim(animTarget(overlay))
    }

    fun stop(overlay: View) {
        stopAnim(overlay)
        stopAnim(animTarget(overlay))
        overlay.visibility = View.GONE
    }
}
