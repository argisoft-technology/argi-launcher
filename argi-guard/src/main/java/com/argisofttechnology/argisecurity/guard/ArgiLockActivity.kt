package com.argisofttechnology.argisecurity.guard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * Pantalla de bloqueo de las apps satelite.
 *
 * Nunca se queda en blanco ni en silencio: dice por que no se puede usar la app, con palabras, y
 * ofrece el camino de salida. Los botones son botones de verdad, con su etiqueta, y el texto crece
 * con el tamano de letra del sistema.
 */
class ArgiLockActivity : Activity() {

    companion object {
        private const val EXTRA_ESTADO = "estado"
        private const val EXTRA_RESTANTE = "restanteMs"
        private const val EXTRA_MINUTOS = "minutosPrueba"

        fun open(context: Context, state: ArgiSuiteGuard.State, remainingMs: Long,
                 trialMinutes: Int) {
            val intent = Intent(context, ArgiLockActivity::class.java).apply {
                putExtra(EXTRA_ESTADO, state.name)
                putExtra(EXTRA_RESTANTE, remainingMs)
                putExtra(EXTRA_MINUTOS, trialMinutes)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val estado = runCatching {
            ArgiSuiteGuard.State.valueOf(intent.getStringExtra(EXTRA_ESTADO) ?: "")
        }.getOrDefault(ArgiSuiteGuard.State.UNREACHABLE)
        val minutos = intent.getIntExtra(EXTRA_MINUTOS, 2880)
        buildUi(estado, minutos)
        root.post { root.announceForAccessibility(getString(R.string.argi_lock_title)) }
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun heading(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        setTextColor(Color.WHITE)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(4f), 0, dp(12f))
        if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    private fun body(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(Color.WHITE)
        setPadding(0, dp(4f), 0, dp(12f))
        setLineSpacing(dp(4f).toFloat(), 1f)
    }

    private fun button(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTextColor(Color.BLACK)
        setBackgroundColor(Color.parseColor("#FFD54F"))
        minimumHeight = dp(64f)
        minHeight = dp(64f)
        isFocusable = true
        isClickable = true
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
    }

    private fun buildUi(estado: ArgiSuiteGuard.State, minutosPrueba: Int) {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(20f), dp(24f), dp(20f), dp(24f))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        content.addView(heading(getString(R.string.argi_lock_title)))
        content.addView(body(mensaje(estado, minutosPrueba)))

        content.addView(
            button(getString(R.string.argi_lock_open_launcher)) {
                ArgiSuiteGuard.openLauncher(this@ArgiLockActivity)
            }
        )
        // Cuando falta el lanzador, la pantalla no se queda en un callejon sin salida: si esta
        // version trae la direccion de descarga, se ofrece el boton. Si no la trae, no se inventa
        // nada y el texto ya dice que hay que pedirlo.
        if (estado == ArgiSuiteGuard.State.LAUNCHER_MISSING && ArgiSuiteGuard.downloadUrl().isNotEmpty()) {
            content.addView(
                button(getString(R.string.argi_lock_download)) {
                    ArgiSuiteGuard.openDownload(this@ArgiLockActivity)
                }
            )
        }
        content.addView(
            button(getString(R.string.argi_lock_retry)) {
                if (ArgiSuiteGuard.check(this@ArgiLockActivity).allowed) {
                    finish()
                } else {
                    root.announceForAccessibility(getString(R.string.argi_lock_still))
                }
            }
        )
        content.addView(
            button(getString(R.string.argi_lock_close)) { finish() }
        )
    }

    /** La duracion de la prueba, en palabras: "2 minutos", "48 horas". */
    private fun duracion(minutos: Int): String =
        if (minutos >= 60 && minutos % 60 == 0) {
            val horas = minutos / 60
            resources.getQuantityString(R.plurals.argi_lock_hours, horas, horas)
        } else {
            resources.getQuantityString(R.plurals.argi_lock_minutes, minutos, minutos)
        }

    private fun mensaje(estado: ArgiSuiteGuard.State, minutosPrueba: Int): String = when (estado) {
        ArgiSuiteGuard.State.EXPIRED ->
            getString(R.string.argi_lock_expired, duracion(minutosPrueba))
        ArgiSuiteGuard.State.NO_CODE -> getString(R.string.argi_lock_no_code)
        ArgiSuiteGuard.State.TAMPERED -> getString(R.string.argi_lock_tampered)
        ArgiSuiteGuard.State.NOT_CONFIGURED -> getString(R.string.argi_lock_not_configured)
        ArgiSuiteGuard.State.LAUNCHER_MISSING -> getString(R.string.argi_lock_launcher_missing)
        ArgiSuiteGuard.State.LAUNCHER_MISMATCH -> getString(R.string.argi_lock_launcher_mismatch)
        else -> getString(R.string.argi_lock_unreachable)
    }
}
