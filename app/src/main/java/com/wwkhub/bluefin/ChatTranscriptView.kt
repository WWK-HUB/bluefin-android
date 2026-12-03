package com.wwkhub.bluefin

import android.graphics.BitmapFactory
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.doOnNextLayout

/** Updates message rows in place so streaming preserves scroll and text selection. */
internal class ChatTranscriptView(
    private val scroll: ScrollView,
    private val messages: LinearLayout,
    private val inOverlay: Boolean = false,
) {
    private val context = messages.context
    private var shown: List<ChatLine> = emptyList()
    private var emptyView: View? = null
    private var followAfterLayout = false
    private val mascotThumb by lazy {
        runCatching {
            context.assets.open("bluefin/assets/thumb.png").use(BitmapFactory::decodeStream)
        }.getOrNull()
    }

    fun showLatest() {
        if (followAfterLayout) return
        followAfterLayout = true
        messages.doOnNextLayout {
            followAfterLayout = false
            scroll.scrollTo(0, messages.bottom)
        }
        messages.requestLayout()
    }

    fun render(lines: List<ChatLine>, generating: Boolean) {
        val showEmpty = lines.isEmpty() && !generating
        if (lines == shown && showEmpty == (emptyView != null)) return
        val followLatest = !scroll.canScrollVertically(1)
        val wasShowingTranscript = shown.isNotEmpty() || emptyView != null
        emptyView?.let { messages.removeView(it) }
        emptyView = null
        lines.forEachIndexed { index, line ->
            val previous = shown.getOrNull(index)
            if (previous == line) return@forEachIndexed
            val view = if (previous?.role == line.role) {
                messages.getChildAt(index) as TextView
            } else {
                if (previous != null) messages.removeViewAt(index)
                createBubble(line.role).also {
                    messages.addView(it, index)
                    if (wasShowingTranscript && index == lines.lastIndex && index >= shown.size && followLatest) {
                        BluefinMotion.enter(it, y = dp(7).toFloat())
                    }
                }
            }
            view.text = label(line)
        }
        if (messages.childCount > lines.size) {
            messages.removeViews(lines.size, messages.childCount - lines.size)
        }
        shown = lines
        if (showEmpty) {
            emptyView = buildEmptyView().also { messages.addView(it) }
        }
        if (followLatest) showLatest()
    }

    private fun buildEmptyView(): View {
        if (inOverlay) {
            return TextView(context).apply {
                text = context.getString(R.string.chat_empty)
                textSize = 13f
                setTextColor(context.getColor(R.color.muted))
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(18), dp(8), dp(16))
            }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(52), dp(16), dp(24))
            val avatar = ImageView(context).apply {
                val bmp = mascotThumb
                if (bmp != null) setImageBitmap(bmp) else setImageResource(R.drawable.ic_bluefin_badge)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundResource(R.drawable.bg_avatar_halo)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(avatar, LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                bottomMargin = dp(14)
            })
            val prompt = TextView(context).apply {
                text = context.getString(R.string.chat_empty)
                textSize = 14f
                setTextColor(context.getColor(R.color.blue_deep))
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_pill_badge)
                setPadding(dp(18), dp(10), dp(18), dp(10))
            }
            addView(prompt, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
    }

    private fun createBubble(role: ChatRole): TextView = TextView(context).apply {
        val assistant = role == ChatRole.ASSISTANT
        textSize = if (inOverlay) 14f else 15f
        setTextColor(if (assistant) context.getColor(R.color.ink) else Color.WHITE)
        setBackgroundResource(when {
            inOverlay && assistant -> R.drawable.bg_chat_overlay_bubble
            assistant -> R.drawable.bg_chat_assistant
            else -> R.drawable.bg_chat_user
        })
        setPadding(dp(14), dp(10), dp(14), dp(10))
        setLineSpacing(dp(3).toFloat(), 1f)
        setTextIsSelectable(!inOverlay)
        if (!inOverlay) elevation = dp(1).toFloat()
        val viewport = scroll.width - scroll.paddingLeft - scroll.paddingRight
        maxWidth = ((viewport.takeIf { it > 0 } ?: context.resources.displayMetrics.widthPixels) *
            0.82f).toInt()
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = if (assistant) Gravity.START else Gravity.END
            topMargin = dp(8)
        }
    }

    private fun label(line: ChatLine): String {
        val status = when {
            line.stopped -> R.string.chat_stopped
            line.failed -> R.string.chat_failed
            else -> return line.text
        }
        val description = context.getString(status)
        return if (line.text.isBlank()) description else "${line.text}\n（$description）"
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
}
