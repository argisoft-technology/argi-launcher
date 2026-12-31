package com.argisofttechnology.argilauncher

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.argisofttechnology.argisecurity.LicenseCode
import com.argisofttechnology.argisecurity.LicenseManager

/**
 * La pantalla de licencia: dice cómo está la suite y ofrece los dos caminos, el código de prueba y
 * la licencia definitiva. Debajo está el campo para pegar lo que llegue por WhatsApp.
 *
 * El campo va aquí a propósito: si solo estuviera en la pantalla de contactos, el cliente pediría el
 * código y no tendría dónde pegarlo.
 */
class LicenseActivity : BaseActivity() {

    private lateinit var statusView: TextView
    private lateinit var field: EditText
    private var estadoMostrado: LicenseManager.State? = null

    /**
     * Mientras la pantalla está abierta, el estado se vuelve a mirar. Con poco tiempo por delante
     * la cuenta atrás se mueve cada segundo, para poder seguirla.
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
            val poco = (status.state == LicenseManager.State.TRIAL ||
                status.state == LicenseManager.State.GRACE) && status.remainingMs < 600_000L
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

        content.addView(makeHeading(getString(R.string.license_title), palette))

        statusView = makeBody(LicenseText.summary(this, status), palette).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(19f))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4f), 0, dp(12f))
        }
        content.addView(statusView)

        if (status.isActive) {
            // Agradecimiento, la linea del telefono perdido y volver: en ese orden, que es el que
            // se oye.
            LicenseText.activeLines(this).forEach { linea ->
                content.addView(makeBody(linea, palette))
            }
            content.addView(makeButton(getString(R.string.back), palette) { finish() }, fullWidth())
            return
        }

        // El precio solo aparece mientras no hay licencia: a quien ya pagó no se le repite.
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

        if (!status.configured) {
            content.addView(makeBody(getString(R.string.license_not_configured), palette))
        }

        // Los dos caminos: el código de prueba y la licencia definitiva.
        content.addView(
            makeButton(getString(R.string.license_request_demo), palette) {
                ContactActivity.open(this, demo = true)
            },
            fullWidth()
        )
        content.addView(
            makeButton(getString(R.string.license_request_full), palette) {
                ContactActivity.open(this, demo = false)
            },
            fullWidth()
        )

        // El código de solicitud de este teléfono, para quien lo necesite a mano.
        val code = status.requestCode
        if (code.isNotBlank()) {
            content.addView(makeSectionTitle(getString(R.string.license_code_title), palette))
            val codeView = TextView(this).apply {
                text = code
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(28f))
                setTextColor(palette.text)
                setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(8f), dp(14f), dp(8f), dp(14f))
                background = focusBackground(palette)
                contentDescription = getString(R.string.license_code_label, code)
                isFocusable = true
            }
            content.addView(codeView, fullWidth())
            content.addView(makeButton(getString(R.string.license_copy), palette) { copyCode(code) })
        } else {
            content.addView(makeBody(getString(R.string.license_unavailable), palette))
        }

        // Y aquí se pega lo que llegue: sin esto no habría forma de entrar.
        content.addView(makeSectionTitle(getString(R.string.license_activate_title), palette))
        content.addView(makeBody(getString(R.string.license_paste_explain), palette))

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

        content.addView(makeBody(getString(R.string.license_offline), palette))
        content.addView(makeButton(getString(R.string.back), palette) { finish() }, fullWidth())
    }

    private fun activate(code: String) {
        if (code.isBlank()) {
            announce(getString(R.string.license_field_empty))
            return
        }
        // Primero se prueba como licencia. Si no lo es, puede ser un código de prueba.
        val result = LicenseManager.activate(this, code)
        if (result == LicenseManager.Activation.OK) {
            announce(getString(R.string.license_activated))
            rebuild()
            return
        }
        if (result != LicenseManager.Activation.INVALID) {
            announce(
                when (result) {
                    LicenseManager.Activation.EMPTY -> getString(R.string.license_field_empty)
                    LicenseManager.Activation.WRONG_DEVICE -> getString(R.string.license_wrong_device)
                    LicenseManager.Activation.CODE_EXPIRED -> getString(R.string.license_code_expired)
                    LicenseManager.Activation.NOT_CONFIGURED ->
                        getString(R.string.license_not_configured)
                    else -> getString(R.string.license_invalid)
                }
            )
            return
        }
        val trial = LicenseManager.activateTrial(this, code)
        when (trial) {
            LicenseManager.TrialActivation.OK -> {
                announce(getString(R.string.license_trial_ok))
                rebuild()
            }
            LicenseManager.TrialActivation.ALREADY ->
                announce(getString(R.string.license_trial_already))
            LicenseManager.TrialActivation.CODE_EXPIRED ->
                announce(getString(R.string.license_trial_expired))
            LicenseManager.TrialActivation.WRONG_DEVICE ->
                announce(getString(R.string.license_wrong_device))
            LicenseManager.TrialActivation.EMPTY ->
                announce(getString(R.string.license_field_empty))
            LicenseManager.TrialActivation.NOT_CONFIGURED ->
                announce(getString(R.string.license_not_configured))
            LicenseManager.TrialActivation.INVALID ->
                announce(getString(R.string.license_invalid))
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
}
