package com.argisofttechnology.argilauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.LinearLayout
import com.argisofttechnology.argisecurity.LicenseManager

/**
 * Base comun: paleta, fondo, margenes del sistema (barra de estado, de navegacion y recorte de
 * pantalla) y anuncios para el lector de pantalla. Con targetSdk 36 Android dibuja de borde a
 * borde, asi que los margenes se aplican a mano.
 */
open class BaseActivity : Activity() {

    protected lateinit var palette: Palette
    protected lateinit var root: LinearLayout

    /**
     * El plazo no espera a que la persona cierre la app: si la prueba se acaba con una pantalla
     * abierta, la pantalla de licencia aparece encima en el acto. Se mira como mucho una vez por
     * minuto, y la ultima mirada cae justo en el momento en que se acaba.
     */
    private var avisoDado = false

    private val vigilante = object : Runnable {
        override fun run() {
            // En las pantallas de licencia y contactos no se empuja nada: el usuario ya esta
            // resolviendolo.
            if (this@BaseActivity is LicenseActivity || this@BaseActivity is ContactActivity) {
                root.postDelayed(this, 60_000L)
                return
            }
            val status = LicenseManager.status(this@BaseActivity)
            if (::root.isInitialized) FranjaDemo.aplicar(this@BaseActivity, root, status)
            if (status.blocksHome) {
                if (this@BaseActivity is MainActivity) {
                    (this@BaseActivity as MainActivity).mostrarBloqueoSiHaceFalta()
                } else {
                    // El inicio es el que dibuja el bloqueo: se vuelve a el.
                    startActivity(
                        Intent(this@BaseActivity, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                    )
                }
                return
            }
            val conReloj = status.state == LicenseManager.State.TRIAL ||
                status.state == LicenseManager.State.GRACE
            // Dos minutos antes se avisa en voz alta: un bloqueo que aparece de golpe deja a
            // ciegas a quien usa lector de pantalla.
            if (conReloj && !avisoDado && status.remainingMs in 1..120_000L) {
                avisoDado = true
                announce(
                    getString(
                        if (status.state == LicenseManager.State.GRACE) {
                            R.string.grace_warning
                        } else {
                            R.string.trial_warning
                        }
                    )
                )
            }
            val espera = if (conReloj) {
                (status.remainingMs + 250L).coerceIn(1_000L, 60_000L)
            } else {
                60_000L
            }
            root.postDelayed(this, espera)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) {
            root.removeCallbacks(vigilante)
            root.postDelayed(vigilante, 60_000L)
            // La franja de demo se pinta al entrar y se refresca con cada vuelta del vigilante.
            FranjaDemo.aplicar(this, root, LicenseManager.status(this))
        }
    }

    override fun onPause() {
        super.onPause()
        if (::root.isInitialized) root.removeCallbacks(vigilante)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        palette = Palettes.of(this)
        window.setBackgroundDrawable(ColorDrawable(palette.background))

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.background)
        }
        applyInsets(root)
        setContentView(root)
        applyStatusBarIcons()
    }

    private fun applyInsets(view: View) {
        view.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
            }
            insets
        }
        view.requestApplyInsets()
    }

    protected fun applyStatusBarIcons() {
        if (Build.VERSION.SDK_INT >= 30) {
            val controller = window.insetsController ?: return
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            controller.setSystemBarsAppearance(if (palette.isLight) mask else 0, mask)
        } else if (Build.VERSION.SDK_INT >= 26) {
            @Suppress("DEPRECATION")
            var flags = window.decorView.systemUiVisibility
            flags = if (palette.isLight) {
                flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                flags and (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR).inv()
            }
            window.decorView.systemUiVisibility = flags
            window.statusBarColor = palette.background
            window.navigationBarColor = palette.background
        } else if (Build.VERSION.SDK_INT >= 23) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                if (palette.isLight) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else 0
            @Suppress("DEPRECATION")
            window.statusBarColor = palette.background
            @Suppress("DEPRECATION")
            window.navigationBarColor = palette.background
        }
    }

    protected fun announce(text: String) {
        window.decorView.announceForAccessibility(text)
    }

    protected fun accessibilityEnabled(): Boolean {
        val manager = getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        return manager?.isEnabled == true
    }

    /** Vuelve a leer la paleta despues de cambiar el contraste, sin recrear la pantalla. */
    protected fun reloadPalette() {
        palette = Palettes.of(this)
        root.setBackgroundColor(palette.background)
        window.setBackgroundDrawable(ColorDrawable(palette.background))
        applyStatusBarIcons()
    }
}
