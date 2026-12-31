package com.argisofttechnology.argisecurity.guard

import android.app.Activity
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * La franja que dice que la app esta en demo.
 *
 * Va pegada al borde de arriba, ocupa su propio espacio y empuja hacia abajo lo que hubiera: no
 * tapa nada de lo que la persona ha ido a hacer. Es lo primero que se lee al entrar en la pantalla,
 * y el lector de pantalla la anuncia sola al abrirla, sin tener que ir a buscarla.
 *
 * Se puede quitar sin dejar rastro: al activarse la licencia desaparece en la siguiente mirada del
 * guardian.
 */
internal object ArgiDemoNotice {

    private const val ETIQUETA_FRANJA = "argi-demo-franja"
    private const val ETIQUETA_ENVOLTORIO = "argi-demo-envoltorio"

    private fun dp(activity: Activity, value: Float): Int =
        (value * activity.resources.displayMetrics.density).roundToInt()

    fun show(activity: Activity, corto: String, largo: String) {
        val raiz = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

        val existente = raiz.findViewWithTag<View>(ETIQUETA_FRANJA)
        if (existente is TextView) {
            existente.text = corto
            existente.contentDescription = largo
            return
        }

        val franja = TextView(activity).apply {
            tag = ETIQUETA_FRANJA
            text = corto
            contentDescription = largo
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#FFD54F"))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(activity, 12f), dp(activity, 8f), dp(activity, 12f), dp(activity, 8f))
            minHeight = dp(activity, 40f)
        }

        val envoltorio = raiz.findViewWithTag<LinearLayout>(ETIQUETA_ENVOLTORIO)
        if (envoltorio != null) {
            envoltorio.addView(franja, 0, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return
        }

        val contenido = if (raiz.childCount > 0) raiz.getChildAt(0) else null
        raiz.removeAllViews()
        val nuevo = LinearLayout(activity).apply {
            tag = ETIQUETA_ENVOLTORIO
            orientation = LinearLayout.VERTICAL
            addView(franja, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            if (contenido != null) {
                addView(contenido, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            }
        }
        raiz.addView(nuevo, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    /** Quita la franja y deja el contenido como estaba. */
    fun hide(activity: Activity) {
        val raiz = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val envoltorio = raiz.findViewWithTag<LinearLayout>(ETIQUETA_ENVOLTORIO) ?: return
        val contenido = if (envoltorio.childCount > 1) envoltorio.getChildAt(1) else null
        raiz.removeAllViews()
        if (contenido != null) {
            (contenido.parent as? ViewGroup)?.removeView(contenido)
            raiz.addView(contenido, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }
}
