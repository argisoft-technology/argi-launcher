package com.argisofttechnology.argilauncher

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/**
 * Asistente de primera configuracion. Cuatro preguntas y la activacion como pantalla de inicio.
 * Cada cambio se aplica al momento y se anuncia en voz alta.
 */
class SetupActivity : BaseActivity() {

    companion object {
        private const val TOTAL_STEPS = 6
        private const val KEY_STEP = "step"

        /** Paso del permiso para instalar las apps de la suite. Va al principio, antes de que haga falta. */
        private const val PASO_INSTALAR = 1
    }

    private var step = 0
    private lateinit var content: LinearLayout
    private lateinit var footer: LinearLayout
    private lateinit var previewHost: LinearLayout

    private val radioGroups = HashMap<String, List<RadioButton>>()
    private var pendingFocusKey: String? = null
    private var pendingFocusIndex = 0

    /** Si el permiso de instalar apps estaba concedido la ultima vez que se dibujo el paso. */
    private var permisoInstalarMostrado: Boolean? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        step = savedInstanceState?.getInt(KEY_STEP) ?: Prefs.setupStep
        buildShell()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_STEP, step)
    }

    override fun onResume() {
        super.onResume()
        // Si ya es la pantalla de inicio, el asistente no se muestra: se termina y se va al inicio.
        if (HomeRole.isDefault(this)) {
            finishSetup()
            return
        }
        // Al volver de la pantalla del permiso se vuelve a mirar, y solo se habla si ha cambiado.
        if (step == PASO_INSTALAR) {
            val concedido = SuiteInstaller.puedeInstalar(this)
            if (permisoInstalarMostrado != null && permisoInstalarMostrado != concedido) {
                render()
                announce(
                    getString(
                        if (concedido) R.string.setup_install_done
                        else R.string.setup_install_missing
                    )
                )
            }
        }
    }

    internal fun currentStep(): Int = step

    @Deprecated("Atras vuelve al paso anterior.")
    override fun onBackPressed() {
        if (step > 0) {
            goTo(step - 1)
        } else {
            super.onBackPressed()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == HomeRole.REQUEST_CODE) {
            if (HomeRole.isDefault(this)) {
                announce(getString(R.string.setup_role_done))
                finishSetup()
            } else {
                render()
                announce(getString(R.string.role_not_default))
            }
        }
    }

    private fun buildShell() {
        root.removeAllViews()
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(12f), dp(20f), dp(16f))
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(12f))
        }
        root.addView(footer)
    }

    private fun render() {
        content.removeAllViews()
        footer.removeAllViews()
        radioGroups.clear()

        content.addView(makeBody(getString(R.string.setup_step, step + 1, TOTAL_STEPS), palette))

        when (step) {
            0 -> {
                content.addView(makeHeading(getString(R.string.setup_welcome_title), palette))
                content.addView(makeBody(getString(R.string.setup_welcome_body), palette))
                content.addView(buildPreview())
                footer.addView(
                    makeButton(getString(R.string.setup_start), palette) { goTo(1) },
                    weight()
                )
            }
            2 -> {
                content.addView(makeHeading(getString(R.string.setup_columns_title), palette))
                content.addView(makeBody(getString(R.string.setup_columns_body), palette))
                addChoices(
                    "columns",
                    listOf(
                        getString(R.string.columns_2),
                        getString(R.string.columns_3),
                        getString(R.string.columns_4)
                    ),
                    Prefs.columns - 2
                ) { index ->
                    Prefs.columns = index + 2
                    rerenderKeepingFocus("columns", index, getString(R.string.settings_applied_columns, index + 2))
                }
                content.addView(buildPreview())
                addNav(last = false)
            }
            3 -> {
                content.addView(makeHeading(getString(R.string.setup_text_title), palette))
                content.addView(makeBody(getString(R.string.setup_text_body), palette))
                addChoices(
                    "text",
                    listOf(
                        getString(R.string.text_normal),
                        getString(R.string.text_large),
                        getString(R.string.text_huge)
                    ),
                    Prefs.textStep
                ) { index ->
                    Prefs.textStep = index
                    val names = listOf(
                        getString(R.string.text_normal),
                        getString(R.string.text_large),
                        getString(R.string.text_huge)
                    )
                    rerenderKeepingFocus("text", index, getString(R.string.settings_applied_text, names[index]))
                }
                content.addView(buildPreview())
                addNav(last = false)
            }
            4 -> {
                content.addView(makeHeading(getString(R.string.setup_contrast_title), palette))
                content.addView(makeBody(getString(R.string.setup_contrast_body), palette))
                addChoices(
                    "contrast",
                    listOf(
                        getString(R.string.contrast_light),
                        getString(R.string.contrast_dark),
                        getString(R.string.contrast_high)
                    ),
                    Prefs.contrast
                ) { index ->
                    Prefs.contrast = index
                    reloadPalette()
                    val names = listOf(
                        getString(R.string.contrast_light),
                        getString(R.string.contrast_dark),
                        getString(R.string.contrast_high)
                    )
                    rerenderKeepingFocus("contrast", index, getString(R.string.settings_applied_contrast, names[index]))
                }
                content.addView(buildPreview())
                addNav(last = false)
            }
            1 -> {
                content.addView(makeHeading(getString(R.string.setup_install_title), palette))
                content.addView(makeBody(getString(R.string.setup_install_body), palette))
                val concedido = SuiteInstaller.puedeInstalar(this)
                permisoInstalarMostrado = concedido
                content.addView(
                    makeBody(
                        if (concedido) getString(R.string.setup_install_done)
                        else getString(R.string.setup_install_missing),
                        palette
                    ).apply {
                        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                    }
                )
                if (!concedido) {
                    content.addView(
                        makeButton(getString(R.string.setup_install_button), palette) {
                            if (!SuiteInstaller.abrirAjustesDeInstalacion(this)) {
                                announce(getString(R.string.setup_install_missing_settings))
                            }
                        }
                    )
                }
                addNav(last = false)
            }
            else -> {
                content.addView(makeHeading(getString(R.string.setup_role_title), palette))
                content.addView(makeBody(getString(R.string.setup_role_body), palette))
                val status = makeBody(
                    if (HomeRole.isDefault(this)) getString(R.string.setup_role_done)
                    else getString(R.string.role_not_default),
                    palette
                ).apply {
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                }
                content.addView(status)
                content.addView(
                    makeButton(getString(R.string.setup_role_button), palette) { HomeRole.request(this) }
                )
                addNav(last = true)
            }
        }

        pendingFocusKey?.let { key ->
            val index = pendingFocusIndex
            pendingFocusKey = null
            content.post {
                val radio = radioGroups[key]?.getOrNull(index) ?: return@post
                radio.requestFocus()
                if (accessibilityEnabled()) {
                    radio.performAccessibilityAction(
                        AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,
                        null
                    )
                }
            }
        }
    }

    private fun rerenderKeepingFocus(key: String, index: Int, message: String) {
        pendingFocusKey = key
        pendingFocusIndex = index
        content.post {
            render()
            announce(message)
        }
    }

    private fun addChoices(
        key: String,
        options: List<String>,
        selected: Int,
        onSelect: (Int) -> Unit
    ) {
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val radios = ArrayList<RadioButton>()
        options.forEachIndexed { index, label ->
            val option = RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(17f))
                setTextColor(palette.text)
                buttonTintList = android.content.res.ColorStateList.valueOf(palette.accent)
                minimumHeight = dp(64f)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8f), dp(12f), dp(8f), dp(12f))
                tag = index
                isChecked = index == selected
            }
            radios.add(option)
            group.addView(
                option,
                RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        radioGroups[key] = radios
        group.setOnCheckedChangeListener { parent, checkedId ->
            val checked = parent.findViewById<RadioButton>(checkedId)
            val index = checked?.tag as? Int
            if (index != null) onSelect(index)
        }
        content.addView(group)
    }

    private fun addNav(last: Boolean) {
        footer.addView(
            makeButton(getString(R.string.setup_prev), palette) { goTo(step - 1) },
            weight(endMargin = true)
        )
        footer.addView(
            makeButton(
                getString(if (last) R.string.setup_finish else R.string.setup_next),
                palette
            ) {
                if (last) finishSetup() else goTo(step + 1)
            },
            weight(startMargin = true)
        )
    }

    private fun weight(startMargin: Boolean = false, endMargin: Boolean = false): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (startMargin) marginStart = dp(6f)
            if (endMargin) marginEnd = dp(6f)
        }

    private fun goTo(newStep: Int) {
        step = newStep.coerceIn(0, TOTAL_STEPS - 1)
        Prefs.setupStep = step
        render()
        content.post {
            announce(
                getString(R.string.setup_step_title, step + 1, TOTAL_STEPS, stepTitle(step))
            )
        }
    }

    private fun stepTitle(index: Int): String = when (index) {
        0 -> getString(R.string.setup_welcome_title)
        1 -> getString(R.string.setup_install_title)
        2 -> getString(R.string.setup_columns_title)
        3 -> getString(R.string.setup_text_title)
        4 -> getString(R.string.setup_contrast_title)
        else -> getString(R.string.setup_role_title)
    }

    private fun finishSetup() {
        Prefs.setupDone = true
        // El margen de los primeros minutos empieza aqui: es cuando el lanzador queda utilizable.
        com.argisofttechnology.argisecurity.LicenseManager.startGrace(this)
        Prefs.setupStep = 0
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun buildPreview(): LinearLayout {
        previewHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12f), 0, dp(12f))
        }
        fillPreview()
        return previewHost
    }

    private fun fillPreview() {
        previewHost.removeAllViews()
        val columns = Prefs.columns
        val total = columns * 2
        var index = 0
        while (index < total) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            var placed = 0
            while (placed < columns && index < total) {
                val cell = TextView(this).apply {
                    text = getString(R.string.preview_label)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(15f))
                    setTextColor(palette.text)
                    gravity = Gravity.CENTER
                    maxLines = 2
                    minimumHeight = dp(84f)
                    background = focusBackground(palette, radius = 10f)
                    setPadding(dp(6f), dp(10f), dp(6f), dp(10f))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                row.addView(
                    cell,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(dp(4f), dp(4f), dp(4f), dp(4f))
                    }
                )
                index++
                placed++
            }
            previewHost.addView(row)
        }
    }
}
