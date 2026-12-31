package com.argisofttechnology.argilauncher

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Un boton de aplicacion en la pantalla de inicio: icono y nombre, un solo nodo de
 * accesibilidad, papel de boton y dos acciones personalizadas que en pantalla tactil
 * se ofrecen con una pulsacion larga.
 */
class HomeTileView(context: Context) : LinearLayout(context) {

    private val iconView = ImageView(context)
    private val labelView = TextView(context)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
        isClickable = true
        isFocusable = true
        minimumHeight = context.dp(124f)
        setPadding(context.dp(8f), context.dp(12f), context.dp(8f), context.dp(12f))

        iconView.scaleType = ImageView.ScaleType.FIT_CENTER
        iconView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(iconView, LayoutParams(context.dp(56f), context.dp(56f)))

        labelView.gravity = Gravity.CENTER
        labelView.maxLines = 3
        labelView.ellipsize = TextUtils.TruncateAt.END
        labelView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(
            labelView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(10f)
            }
        )
    }

    fun bind(
        entry: AppEntry,
        position: Int,
        columns: Int,
        palette: Palette,
        onOpen: () -> Unit,
        onLong: () -> Unit,
        onAction: (Int) -> Unit
    ) {
        iconView.setImageDrawable(entry.icon)
        labelView.text = entry.label
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, context.textSizeSp(17f))
        labelView.setTextColor(palette.text)
        contentDescription = entry.label
        background = context.focusBackground(palette)

        val safeColumns = if (columns > 0) columns else 1
        val row = position / safeColumns
        val column = position % safeColumns

        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
                @Suppress("DEPRECATION")
                info.collectionItemInfo =
                    AccessibilityNodeInfo.CollectionItemInfo.obtain(row, 1, column, 1, false, false)
                info.addAction(
                    AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_HIDE,
                        context.getString(R.string.action_hide)
                    )
                )
                info.addAction(
                    AccessibilityNodeInfo.AccessibilityAction(
                        ACTION_UNPIN,
                        context.getString(R.string.action_unpin)
                    )
                )
            }

            override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
                if (action == ACTION_HIDE || action == ACTION_UNPIN) {
                    onAction(action)
                    return true
                }
                return super.performAccessibilityAction(host, action, args)
            }
        }

        setOnClickListener { onOpen() }
        setOnLongClickListener {
            onLong()
            true
        }
    }

    companion object {
        const val ACTION_HIDE = 0x7f0f0001
        const val ACTION_UNPIN = 0x7f0f0002
    }
}
