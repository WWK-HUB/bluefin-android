package com.wwkhub.bluefin

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton

internal class DeepSeekGuide(private val activity: Activity, private val panel: AppPanel) {
    val view = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        addBody(R.string.deepseek_guide_intro)

        addHeading(R.string.deepseek_guide_sign_in)
        addBody(R.string.deepseek_guide_sign_in_body)
        addScreenshot(R.drawable.deepseek_guide_sign_in, R.string.deepseek_guide_sign_in_alt)
        addLink(R.string.deepseek_guide_open_keys, "https://platform.deepseek.com/api_keys")

        addHeading(R.string.deepseek_guide_create_key)
        addBody(R.string.deepseek_guide_create_key_body)
        addScreenshot(R.drawable.deepseek_guide_official_values, R.string.deepseek_guide_official_values_alt)
        addLink(R.string.deepseek_guide_open_docs, "https://api-docs.deepseek.com/zh-cn/")

        addHeading(R.string.deepseek_guide_configure)
        addBody(R.string.deepseek_guide_configure_body)
        addBody(R.string.deepseek_guide_values, selectable = true)
        addBody(R.string.deepseek_guide_test)
        addScreenshot(R.drawable.deepseek_guide_model_settings, R.string.deepseek_guide_model_settings_alt)

        addHeading(R.string.deepseek_guide_troubleshoot)
        addBody(R.string.deepseek_guide_troubleshoot_body)
        addLink(R.string.deepseek_guide_open_usage, "https://platform.deepseek.com/usage")
    }

    private fun LinearLayout.addHeading(@StringRes title: Int) {
        val heading = panel.label(activity.getString(title), 18, R.color.ink, bold = true)
        ViewCompat.setAccessibilityHeading(heading, true)
        addView(heading, spacing(18))
    }

    private fun LinearLayout.addBody(@StringRes body: Int, selectable: Boolean = false) {
        addView(panel.label(activity.getString(body), 15, R.color.ink).apply {
            setLineSpacing(panel.dp(3).toFloat(), 1f)
            if (selectable) setTextIsSelectable(true)
        }, spacing(6))
    }

    private fun LinearLayout.addScreenshot(@DrawableRes image: Int, @StringRes description: Int) {
        addView(ImageView(activity).apply {
            setImageResource(image)
            contentDescription = activity.getString(description)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, spacing(10))
    }

    private fun LinearLayout.addLink(@StringRes label: Int, url: String) {
        addView(MaterialButton(activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(label)
            minimumHeight = panel.dp(48)
            setOnClickListener {
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(activity, R.string.deepseek_guide_browser_missing, Toast.LENGTH_SHORT).show()
                }
            }
        }, spacing(6))
    }

    private fun spacing(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = panel.dp(top) }
}
