package com.argisofttechnology.argilauncher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.argisofttechnology.argisecurity.LicenseCode
import com.argisofttechnology.argisecurity.LicenseManager

/**
 * Pantalla de licencia: dice como esta la suite, muestra el codigo de solicitud de este telefono y
 * permite pegar y activar la clave que llega por WhatsApp.
 *
 * Todo se puede hacer sin ver la pantalla: el codigo se anuncia al abrirse, los botones son
 * botones, y despues de cada accion se dice en voz alta que paso.
 */
class LicenseActivity : BaseActivity() {

    private lateinit var statusView: TextView
    private lateinit var codeView: TextView
    private lateinit var field: EditText
    private var estadoMostrado: LicenseManager.State? = null

    /**
     * Mientras la pantalla esta abierta, el estado se vuelve a mirar cada quince segundos. Asi la
     * cuenta atras se mueve delante del usuario sin tener que cerrar y abrir, y si la prueba se
     * agota con la pantalla abierta, la pantalla cambia sola.
     */
    private val refresco = object : Runnable {
        override fun run() {
            val status = LicenseManager.status(this@LicenseActivity)
            if (status.state != estadoMostrado) {
                rebuild()
                return
            }
            val texto = LicenseText.summary(this@LicenseActivity, status)
            if (statusView.text.toString() != texto) statusView.text = texto
            // Con poco tiempo por delante, la cuenta atras se mueve cada segundo para poder seguirla.
            val poco = status.state == LicenseManager.State.TRIAL && status.remainingMs < 600_000L
            root.postDelayed(this, if (poco) 1_000L else 15_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        root.removeCallbacks(refresco)
        root.postDelayed(refresco, 1_000L)
    }

    override fun onPause() {
        super.onPause()
        root.removeCallbacks(refresco)
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(12f), dp(20f), dp(24f))
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val status = LicenseManager.status(this)
        estadoMostrado = status.state
        val code = status.requestCode

        content.addView(makeHeading(getString(R.string.license_title), palette))

        statusView = makeBody(LicenseText.summary(this, status), palette).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(19f))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4f), 0, dp(12f))
        }
        content.addView(statusView)

        // El precio solo aparece mientras no hay licencia: a quien ya pago no se le repite.
        if (!status.isActive) {
            val precio = LicenseManager.priceText()
            if (precio.isNotBlank()) {
                content.addView(
                    makeBody(precio, palette).apply {
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(19f))
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        setPadding(0, dp(2f), 0, dp(12f))
                    }
                )
            }
        }

        if (!status.configured) {
            content.addView(makeBody(getString(R.string.license_not_configured), palette))
        }

        if (!status.isActive && code.isBlank()) {
            content.addView(makeBody(getString(R.string.license_unavailable), palette))
        } else if (!status.isActive) {
            content.addView(makeSectionTitle(getString(R.string.license_code_title), palette))
            content.addView(makeBody(getString(R.string.license_code_explain), palette))
            codeView = TextView(this).apply {
                text = code
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(30f))
                setTextColor(palette.text)
                setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(8f), dp(16f), dp(8f), dp(16f))
                background = focusBackground(palette)
                contentDescription = getString(R.string.license_code_label, code)
                isFocusable = true
            }
            content.addView(codeView, fullWidth())
            content.addView(
                makeButton(getString(R.string.license_copy), palette) {
                    copyCode(code)
                }
            )

            content.addView(makeSectionTitle(getString(R.string.license_activate_title), palette))
            content.addView(makeBody(getString(R.string.license_activate_explain), palette))

            val label = TextView(this).apply {
                text = getString(R.string.license_field_label)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(17f))
                setTextColor(palette.text)
                setPadding(0, dp(8f), 0, dp(4f))
            }
            content.addView(label)

            field = EditText(this).apply {
                id = android.view.View.generateViewId()
                hint = getString(R.string.license_field_hint)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(16f))
                setTextColor(palette.text)
                setHintTextColor(palette.text)
                setBackgroundColor(palette.surface)
                setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
                minLines = 3
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                isFocusable = true
            }
            label.labelFor = field.id
            content.addView(field, fullWidth())

            content.addView(
                makeButton(getString(R.string.license_paste), palette) {
                    val pasted = readClipboard()
                    if (pasted.isNullOrBlank()) {
                        announce(getString(R.string.license_clipboard_empty))
                    } else {
                        field.setText(pasted)
                        field.requestFocus()
                        announce(getString(R.string.license_pasted))
                        activate(LicenseCode.normalize(pasted))
                    }
                }
            )
            content.addView(
                makeButton(getString(R.string.license_activate), palette) {
                    activate(LicenseCode.normalize(field.text.toString()))
                }
            )

            val contactos = LicenseManager.whatsappContacts()
            if (contactos.isNotEmpty()) {
                contactos.forEach { contacto ->
                    val etiqueta = contacto.label.ifBlank {
                        getString(R.string.license_whatsapp_to, LicenseManager.spellNumber(contacto.number))
                    }
                    content.addView(
                        makeButton(etiqueta, palette) { openWhatsapp(contacto.number, code) }
                    )
                    if (contacto.name.isNotBlank()) {
                        content.addView(
                            makeBody(contacto.name, palette).apply {
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(15f))
                                setPadding(dp(16f), dp(0f), dp(16f), dp(12f))
                            }
                        )
                    }
                }
            } else {
                content.addView(makeBody(getString(R.string.license_whatsapp_missing), palette))
            }

            content.addView(makeBody(getString(R.string.license_offline), palette))
        }
        // Con la licencia activa no queda rastro de la prueba ni del precio: estado y nada mas.

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )
    }

    private fun activate(code: String) {
        if (code.isBlank()) {
            announce(getString(R.string.license_field_empty))
            return
        }
        val result = LicenseManager.activate(this, code)
        val message = when (result) {
            LicenseManager.Activation.OK -> getString(R.string.license_activated)
            LicenseManager.Activation.EMPTY -> getString(R.string.license_field_empty)
            LicenseManager.Activation.WRONG_DEVICE -> getString(R.string.license_wrong_device)
            LicenseManager.Activation.CODE_EXPIRED -> getString(R.string.license_code_expired)
            LicenseManager.Activation.NOT_CONFIGURED -> getString(R.string.license_not_configured)
            LicenseManager.Activation.INVALID -> getString(R.string.license_invalid)
        }
        announce(message)
        if (result == LicenseManager.Activation.OK) {
            rebuild()
        }
    }

    /** Vuelve a dibujar la pantalla con el estado nuevo, sin perder el foco de forma brusca. */
    private fun rebuild() {
        root.removeAllViews()
        buildUi()
        root.post { announce(getString(R.string.license_activated)) }
    }

    private fun copyCode(code: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(getString(R.string.license_code_title), code))
        announce(getString(R.string.license_copied, code))
    }

    private fun readClipboard(): String? {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(this)?.toString()
    }

    private fun openWhatsapp(number: String, code: String) {
        val text = getString(
            R.string.license_whatsapp_message,
            getString(R.string.app_name),
            code
        )
        val url = "https://wa.me/$number?text=" + Uri.encode(text)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            announce(getString(R.string.license_whatsapp_failed))
        }
    }
}
