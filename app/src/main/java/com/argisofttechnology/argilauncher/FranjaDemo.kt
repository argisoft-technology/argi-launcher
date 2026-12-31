package com.argisofttechnology.argilauncher

import android.app.Activity
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.argisofttechnology.argisecurity.LicenseManager

/**
 * La franja que dice que el lanzador esta en demo.
 *
 * Va arriba del todo, ocupa su propio espacio y empuja hacia abajo lo que haya: no tapa nada. Se
 * lee lo primero y el lector de pantalla la anuncia sola al abrir la pantalla.
 *
 * Sale mientras no haya licencia definitiva, tambien en el margen de los primeros minutos, y
 * desaparece sola en cuanto se activa: se vuelve a mirar en cada vuelta del vigilante.
 *
 * Los textos estan en `strings.xml`, en ingles y en espanol.
 */
internal object FranjaDemo {

    private const val ETIQUETA = "argi-demo-franja"

    /** Pinta la franja o la quita, segun el estado de la licencia. */
    fun aplicar(activity: Activity, root: LinearLayout, status: LicenseManager.Status) {
        val existente = root.findViewWithTag<View>(ETIQUETA)
        val enDemo = status.state == LicenseManager.State.TRIAL || status.state == LicenseManager.State.GRACE
        if (!enDemo) {
            if (existente != null) root.removeView(existente)
            return
        }
        val cuanto = cuantoQueda(activity, status.remainingMs)
        val corto = activity.getString(R.string.argi_demo_strip, cuanto)
        val largo = activity.getString(R.string.argi_demo_label, cuanto)
        if (existente is TextView) {
            existente.text = corto
            existente.contentDescription = largo
            return
        }
        val franja = TextView(activity).apply {
            tag = ETIQUETA
            text = corto
            contentDescription = largo
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(activity, 12f), dp(activity, 10f), dp(activity, 12f), dp(activity, 10f))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        }
        root.addView(franja, 0, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        // Se anuncia una vez al entrar en la pantalla, sin tener que ir a buscarla.
        root.postDelayed({ root.announceForAccessibility(largo) }, 500L)
    }

    /** El tiempo que queda, en la unidad mas grande que tenga sentido. */
    private fun cuantoQueda(activity: Activity, remainingMs: Long): String {
        val minutos = (remainingMs / 60_000L).coerceAtLeast(1L)
        return when {
            minutos >= 1_440L -> {
                val dias = (minutos / 1_440L).toInt()
                activity.resources.getQuantityString(R.plurals.argi_demo_days, dias, dias)
            }
            minutos >= 60L -> {
                val horas = (minutos / 60L).toInt()
                activity.resources.getQuantityString(R.plurals.argi_demo_hours, horas, horas)
            }
            else -> {
                val mins = minutos.toInt()
                activity.resources.getQuantityString(R.plurals.argi_demo_minutes, mins, mins)
            }
        }
    }

    private fun dp(activity: Activity, value: Float): Int =
        (value * activity.resources.displayMetrics.density).toInt()
}
