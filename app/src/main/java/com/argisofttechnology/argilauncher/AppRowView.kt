package com.argisofttechnology.argilauncher

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Fila de aplicacion para la lista completa y para la pantalla de orden y visibilidad. */
class AppRowView(context: Context) : LinearLayout(context) {

    private val iconView = ImageView(context)
    private val labelView = TextView(context)
    private val stateView = TextView(context)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        minimumHeight = context.dp(72f)
        setPadding(context.dp(14f), context.dp(12f), context.dp(14f), context.dp(12f))

        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        iconView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(iconView, LayoutParams(context.dp(44f), context.dp(44f)))

        val texts = LinearLayout(context).apply {
            orientation = VERTICAL
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, context.textSizeSp(18f))
        labelView.maxLines = 2
        stateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, context.textSizeSp(14f))
        texts.addView(labelView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        texts.addView(stateView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        addView(
            texts,
            LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = context.dp(14f) }
        )
    }

    fun bind(entry: AppEntry, palette: Palette, state: String?, onOpen: () -> Unit) {
        iconView.setImageDrawable(entry.icon)
        labelView.text = entry.label
        labelView.setTextColor(palette.text)
        if (state.isNullOrBlank()) {
            stateView.visibility = View.GONE
        } else {
            stateView.visibility = View.VISIBLE
            stateView.text = state
            stateView.setTextColor(palette.text)
        }
        contentDescription = if (state.isNullOrBlank()) entry.label else context.getString(R.string.row_description, entry.label, state)
        background = context.focusBackground(palette, radius = 10f)
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
            }
        }
        setOnClickListener { onOpen() }
    }
}
