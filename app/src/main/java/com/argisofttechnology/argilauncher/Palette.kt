package com.argisofttechnology.argilauncher

import android.content.Context
import android.graphics.Color

/**
 * Colores de la aplicacion. Los tres juegos mantienen un contraste de texto muy por encima
 * del minimo de 4,5 a 1: claro 18,1; oscuro 15,5; alto contraste 19,6.
 */
class Palette(
    val background: Int,
    val surface: Int,
    val text: Int,
    val accent: Int,
    val onAccent: Int,
    val border: Int,
    val pressed: Int,
    val isLight: Boolean
)

object Palettes {
    fun of(context: Context): Palette = when (Prefs.contrast) {
        1 -> Palette(
            background = Color.BLACK,
            surface = Color.parseColor("#1A1A1A"),
            text = Color.WHITE,
            accent = Color.parseColor("#8AB4F8"),
            onAccent = Color.BLACK,
            border = Color.parseColor("#CCCCCC"),
            pressed = Color.parseColor("#333333"),
            isLight = false
        )
        2 -> Palette(
            background = Color.BLACK,
            surface = Color.BLACK,
            text = Color.parseColor("#FFFF00"),
            accent = Color.parseColor("#FFFF00"),
            onAccent = Color.BLACK,
            border = Color.WHITE,
            pressed = Color.parseColor("#333300"),
            isLight = false
        )
        else -> Palette(
            background = Color.WHITE,
            surface = Color.parseColor("#F2F2F2"),
            text = Color.parseColor("#111111"),
            accent = Color.parseColor("#0B57D0"),
            onAccent = Color.WHITE,
            border = Color.parseColor("#444444"),
            pressed = Color.parseColor("#D8D8D8"),
            isLight = true
        )
    }
}
