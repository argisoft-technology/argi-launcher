package com.argisofttechnology.argilauncher

import android.content.Context
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Boton de navegacion entre paginas del inicio. Es un boton de verdad, con su etiqueta, su
 * papel y su posicion en la cuadricula. Nunca un gesto.
 */
class NavTileView(context: Context) : LinearLayout(context) {

    private val labelView = TextView(context)

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        minimumHeight = context.dp(124f)
        setPadding(context.dp(8f), context.dp(12f), context.dp(8f), context.dp(12f))

        labelView.gravity = Gravity.CENTER
        labelView.maxLines = 3
        labelView.ellipsize = TextUtils.TruncateAt.END
        labelView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addView(labelView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    fun bind(
        label: String,
        position: Int,
        columns: Int,
        palette: Palette,
        onOpen: () -> Unit,
        onRemoveStep: (() -> Unit)?
    ) {
        labelView.text = label
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, context.textSizeSp(18f))
        labelView.setTextColor(palette.text)
        contentDescription = label
        background = context.navBackground(palette)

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
                if (onRemoveStep != null) {
                    info.addAction(
                        AccessibilityNodeInfo.AccessibilityAction(
                            ACTION_REMOVE_STEP,
                            context.getString(R.string.action_remove_step)
                        )
                    )
                }
            }

            override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean {
                if (action == ACTION_REMOVE_STEP && onRemoveStep != null) {
                    onRemoveStep()
                    return true
                }
                return super.performAccessibilityAction(host, action, args)
            }
        }

        setOnClickListener { onOpen() }
        setOnLongClickListener {
            onRemoveStep?.invoke()
            onRemoveStep != null
        }
    }

    companion object {
        const val ACTION_REMOVE_STEP = 0x7f0f0003
    }
}
