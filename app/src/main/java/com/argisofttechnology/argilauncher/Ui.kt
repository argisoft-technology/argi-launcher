package com.argisofttechnology.argilauncher

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

/** Tamano en sp, ya multiplicado por la preferencia de la app. La escala del sistema se aplica sola. */
fun Context.textSizeSp(base: Float): Float = base * Prefs.textScale()

/**
 * Fondo con borde. Al recibir el foco el borde pasa a 5 dp en color de acento, de modo que el
 * foco se ve sin depender solo del color y sin cambiar el contraste del texto.
 */
fun Context.focusBackground(p: Palette, radius: Float = 12f): StateListDrawable {
    val normal = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(p.surface)
        setStroke(dp(2f), p.border)
    }
    val focused = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(p.surface)
        setStroke(dp(5f), p.accent)
    }
    val pressed = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(p.pressed)
        setStroke(dp(5f), p.accent)
    }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), focused)
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }
}

/** Fondo de un boton de navegacion: borde de acento, para distinguirlo de una aplicacion. */
fun Context.navBackground(p: Palette): StateListDrawable {
    val normal = GradientDrawable().apply {
        cornerRadius = dp(12f).toFloat()
        setColor(p.surface)
        setStroke(dp(3f), p.accent)
    }
    val focused = GradientDrawable().apply {
        cornerRadius = dp(12f).toFloat()
        setColor(p.surface)
        setStroke(dp(6f), p.accent)
    }
    val pressed = GradientDrawable().apply {
        cornerRadius = dp(12f).toFloat()
        setColor(p.pressed)
        setStroke(dp(5f), p.accent)
    }
    return StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), focused)
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }
}

fun Context.makeHeading(text: String, p: Palette): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(24f))
    setTextColor(p.text)
    setTypeface(typeface, Typeface.BOLD)
    setPadding(0, dp(4f), 0, dp(8f))
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

fun Context.makeSectionTitle(text: String, p: Palette): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(20f))
    setTextColor(p.text)
    setTypeface(typeface, Typeface.BOLD)
    setPadding(0, dp(20f), 0, dp(8f))
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

fun Context.makeBody(text: String, p: Palette): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(17f))
    setTextColor(p.text)
    setPadding(0, dp(4f), 0, dp(8f))
    setLineSpacing(dp(4f).toFloat(), 1f)
}

/** Boton de texto con objetivo tactil de 64 dp como minimo y texto que crece con el ajuste. */
fun Context.makeButton(text: String, p: Palette, onClick: () -> Unit): Button = Button(this).apply {
    this.text = text
    isAllCaps = false
    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(18f))
    setTextColor(p.text)
    background = focusBackground(p)
    stateListAnimator = null
    minimumHeight = dp(64f)
    minHeight = dp(64f)
    minimumWidth = 0
    minWidth = 0
    gravity = Gravity.CENTER
    isFocusable = true
    isClickable = true
    setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
    setOnClickListener { onClick() }
}

fun Context.makeRowButton(text: String, p: Palette, onClick: () -> Unit): Button = makeButton(text, p, onClick).apply {
    gravity = Gravity.START or Gravity.CENTER_VERTICAL
}

fun Context.makeVerticalContainer(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
}

fun fullWidth(): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
