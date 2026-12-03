package com.wwkhub.bluefin

import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal enum class SettingsPage(
    @StringRes val title: Int,
    @StringRes val help: Int = 0,
    @DrawableRes val icon: Int = R.drawable.ic_bluefin_badge,
) {
    HOME(R.string.settings_title),
    OVERLAY(R.string.settings_overlay, R.string.settings_overlay_help, R.drawable.ic_cat_overlay),
    PET(R.string.settings_pet, R.string.settings_pet_help, R.drawable.ic_cat_pet),
    CHARACTER(R.string.settings_character, R.string.character_import_help, R.drawable.ic_cat_character),
    MODEL(R.string.settings_model, R.string.model_format_help, R.drawable.ic_cat_model),
    DEEPSEEK_GUIDE(R.string.deepseek_guide_title, icon = R.drawable.ic_cat_model),
    PERSONA(R.string.persona_title, R.string.persona_help, R.drawable.ic_cat_persona),
    VOICE(R.string.voice_settings_title, R.string.voice_settings_summary, R.drawable.ic_cat_voice),
    SPEECH(R.string.speech_title, R.string.speech_help, R.drawable.ic_cat_speech),
    SCREEN(R.string.screen_awareness, icon = R.drawable.ic_cat_screen),
    GUIDE(R.string.guide_title, icon = R.drawable.ic_cat_guide),
    ABOUT(R.string.settings_about, icon = R.drawable.ic_cat_about),
}

internal class SettingsPanel(
    private val activity: MainActivity,
    private val onClose: () -> Unit,
    private val buildPage: (SettingsPage, LinearLayout) -> Unit,
    private val onExternalPage: (SettingsPage) -> Unit,
) {
    val view = AppPanel(activity, ::back)
    var page = SettingsPage.HOME
        private set
    private val pages = mutableMapOf<SettingsPage, ScrollView>()
    private var homeScroll = 0
    var fromGuide = false
    private val mascotThumb by lazy {
        runCatching {
            activity.assets.open("bluefin/assets/thumb.png").use(BitmapFactory::decodeStream)
        }.getOrNull()
    }

    fun show(next: SettingsPage) {
        if (page == SettingsPage.HOME) homeScroll = (view.content.getChildAt(0) as? ScrollView)?.scrollY ?: homeScroll
        hideKeyboard()
        page = next
        view.title.setText(next.title)
        ViewCompat.setAccessibilityPaneTitle(view, activity.getString(next.title))
        view.action.visibility = if (next.help == 0) View.GONE else View.VISIBLE
        view.action.setText(R.string.settings_help)
        view.action.setOnClickListener {
            val message = if (page == SettingsPage.OVERLAY) {
                activity.getString(page.help, activity.getString(R.string.overlay_switch_help),
                    activity.getString(R.string.bubble_preview_help))
            } else activity.getString(page.help)
            MaterialAlertDialogBuilder(activity)
                .setTitle(page.title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
        view.content.removeAllViews()
        val scroll = if (next == SettingsPage.HOME) {
            view.scroll(view.column().apply { buildIndex(this) })
        } else {
            pages.getOrPut(next) { view.scroll(view.column().apply { buildPage(next, this) }) }
        }
        view.content.addView(scroll)
        scroll.getChildAt(0).requestFocus()
        if (next == SettingsPage.HOME) scroll.post { scroll.scrollTo(0, homeScroll) }
    }

    fun back() {
        when {
            page == SettingsPage.DEEPSEEK_GUIDE -> show(SettingsPage.MODEL)
            page == SettingsPage.HOME || fromGuide -> onClose()
            else -> show(SettingsPage.HOME)
        }
    }

    fun hideKeyboard() {
        val token = view.windowToken ?: return
        activity.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(token, 0)
    }

    private fun buildIndex(body: LinearLayout) {
        val enabled = OverlayLauncher.isShowing()
        val endpoint = ModelEndpointStore.load(activity)
        val modelReady = ModelEndpointStore.isReady(activity)
        val model = if (modelReady) endpoint.model else activity.getString(R.string.settings_not_configured)
        val overlayStatus = activity.getString(if (enabled) R.string.settings_enabled else R.string.settings_disabled)
        buildCompanionBanner(body, enabled, modelReady)
        group(body, R.string.settings_group_pet, listOf(
            RowSpec(SettingsPage.OVERLAY, overlayStatus, active = enabled),
            RowSpec(SettingsPage.CHARACTER),
            RowSpec(SettingsPage.PET),
        ))
        group(body, R.string.settings_group_chat, listOf(
            RowSpec(SettingsPage.MODEL, model, active = modelReady),
            RowSpec(SettingsPage.PERSONA),
            RowSpec(SettingsPage.VOICE),
            RowSpec(SettingsPage.SPEECH),
            RowSpec(SettingsPage.SCREEN),
        ))
        group(body, R.string.settings_group_support, listOf(
            RowSpec(SettingsPage.GUIDE),
            RowSpec(SettingsPage.ABOUT),
        ))
    }

    private data class RowSpec(
        val destination: SettingsPage,
        val status: String? = null,
        val active: Boolean = false,
    )

    private fun buildCompanionBanner(body: LinearLayout, overlayEnabled: Boolean, modelReady: Boolean) = with(view) {
        val currentName = runCatching { PackRepository.current(activity).displayName }.getOrNull()
            ?.ifBlank { null } ?: activity.getString(R.string.app_name)
        val bannerBg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFFE6F3FF.toInt(), 0xFFFFFFFF.toInt()),
        ).apply {
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), activity.getColor(R.color.blue_line))
        }
        val banner = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bannerBg
            setPadding(dp(14), dp(14), dp(16), dp(14))
            elevation = dp(1).toFloat()
        }
        val avatar = ImageView(activity).apply {
            val bmp = mascotThumb
            if (bmp != null) setImageBitmap(bmp) else setImageResource(R.drawable.ic_bluefin_badge)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundResource(R.drawable.bg_avatar_halo)
            setPadding(dp(5), dp(5), dp(5), dp(5))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        banner.addView(avatar, LinearLayout.LayoutParams(dp(54), dp(54)).apply { marginEnd = dp(12) })
        val textCol = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(label(currentName, 17, R.color.ink, bold = true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        val overlayTag = activity.getString(R.string.settings_overlay) + " · " +
            activity.getString(if (overlayEnabled) R.string.settings_enabled else R.string.settings_disabled)
        val modelTag = if (modelReady) activity.getString(R.string.settings_model) + " · " +
            activity.getString(R.string.settings_enabled)
        else activity.getString(R.string.settings_model) + " · " +
            activity.getString(R.string.settings_not_configured)
        textCol.addView(label("$overlayTag  |  $modelTag", 12, R.color.muted).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        banner.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(banner, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })
    }

    private fun group(body: LinearLayout, labelRes: Int, entries: List<RowSpec>) = with(view) {
        val heading = label(activity.getString(labelRes), 13, R.color.blue_deep, bold = true)
        ViewCompat.setAccessibilityHeading(heading, true)
        body.addView(heading, LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(8)
            bottomMargin = dp(8)
        })
        val group = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = card()
            clipToOutline = true
            elevation = dp(1).toFloat()
        }
        entries.forEachIndexed { index, spec ->
            val destination = spec.destination
            val status = spec.status
            if (index > 0) group.addView(View(activity).apply {
                setBackgroundColor(activity.getColor(R.color.blue_mist))
            }, LinearLayout.LayoutParams(-1, dp(1)).apply { marginStart = dp(60); marginEnd = dp(16) })
            val row = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(58)
                setPadding(dp(14), dp(9), dp(12), dp(9))
                selectable()
                isFocusable = true
                contentDescription = listOfNotNull(activity.getString(destination.title), status).joinToString("，")
                setOnClickListener {
                    when (destination) {
                        SettingsPage.GUIDE, SettingsPage.SCREEN -> onExternalPage(destination)
                        else -> show(destination)
                    }
                }
            }
            val iconBadge = ImageView(activity).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setImageResource(destination.icon)
                setBackgroundResource(R.drawable.bg_icon_badge)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            row.addView(iconBadge, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(12) })
            row.addView(label(activity.getString(destination.title), 16, R.color.ink, bold = false).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(0, -2, 1f))
            if (status != null) row.addView(label(
                status,
                12,
                if (spec.active) R.color.badge_active_text else R.color.muted,
                bold = spec.active,
            ).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setBackgroundResource(if (spec.active) R.drawable.bg_pill_badge_active else R.drawable.bg_pill_badge)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                maxLines = 1
                maxWidth = dp(112)
                ellipsize = TextUtils.TruncateAt.END
            })
            row.addView(ImageView(activity).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setImageResource(R.drawable.ic_settings_chevron)
            }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginStart = dp(8) })
            group.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        body.addView(group, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(20) })
    }
}
