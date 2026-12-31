package com.argisofttechnology.argilauncher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.LinearLayout
import com.argisofttechnology.argisecurity.LicenseManager

/**
 * Los dos caminos para pedir por WhatsApp: el código de prueba o la licencia definitiva.
 *
 * Solo cambia el verbo: el mensaje, el precio y los contactos son los mismos. Cada botón dice a
 * quién escribe y qué pide, y debajo van el subtítulo y el horario del contacto como dos líneas
 * normales, para que se oigan siempre, en los cuatro botones igual.
 */
class ContactActivity : BaseActivity() {

    companion object {
        const val EXTRA_MODO = "modo"
        const val MODO_DEMO = "demo"
        const val MODO_LICENCIA = "licencia"

        fun open(context: Context, demo: Boolean) {
            val intent = Intent(context, ContactActivity::class.java).apply {
                putExtra(EXTRA_MODO, if (demo) MODO_DEMO else MODO_LICENCIA)
            }
            context.startActivity(intent)
        }
    }

    private var demo = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        demo = intent.getStringExtra(EXTRA_MODO) != MODO_LICENCIA
        buildUi()
    }

    private fun buildUi() {
        val scroll = android.widget.ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(12f), dp(20f), dp(24f))
        }
        scroll.addView(
            content,
            android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        content.addView(makeHeading(getString(R.string.contact_title), palette))
        content.addView(
            makeBody(
                getString(
                    if (demo) R.string.contact_demo_explain else R.string.contact_full_explain
                ),
                palette
            )
        )

        val precio = LicenseManager.priceText()
        if (precio.isNotBlank()) {
            content.addView(
                makeBody(precio, palette).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(19f))
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setPadding(0, dp(4f), 0, dp(12f))
                }
            )
        }

        val codigo = LicenseManager.status(this).requestCode
        val contactos = LicenseManager.whatsappContacts()
        if (contactos.isEmpty()) {
            content.addView(makeBody(getString(R.string.license_whatsapp_missing), palette))
        } else {
            contactos.forEach { contacto ->
                // El botón dice a quién y qué pide. Nada de "descargar" ni "enviar" a secas.
                val plantilla = if (demo) R.string.contact_demo_button else R.string.contact_full_button
                content.addView(
                    makeButton(getString(plantilla, contacto.name), palette) {
                        openWhatsapp(contacto.number, codigo)
                    }
                )
                // Debajo, el subtítulo y el horario, cada uno en su línea y bien visibles: así los
                // lee el lector de pantalla sin depender de nada escondido.
                if (contacto.subtitle.isNotBlank()) {
                    content.addView(
                        makeBody(contacto.subtitle, palette).apply {
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(16f))
                            setPadding(dp(16f), dp(2f), dp(16f), dp(2f))
                        }
                    )
                }
                if (contacto.hours.isNotBlank()) {
                    content.addView(
                        makeBody(contacto.hours, palette).apply {
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(16f))
                            setPadding(dp(16f), dp(0f), dp(16f), dp(16f))
                        }
                    )
                }
            }
        }

        content.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            fullWidth()
        )
    }

    private fun openWhatsapp(number: String, code: String) {
        val plantilla = if (demo) R.string.license_whatsapp_trial else R.string.license_whatsapp_license
        val texto = getString(plantilla, code)
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(WhatsAppLink.url(number, texto)))
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            announce(getString(R.string.license_whatsapp_failed))
        }
    }
}
