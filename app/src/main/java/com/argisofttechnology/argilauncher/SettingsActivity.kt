package com.argisofttechnology.argilauncher

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import com.argisofttechnology.argilauncher.keepalive.KeepAlive
import com.argisofttechnology.argisecurity.LicenseManager

/** Ajustes: tamano de texto, contraste, botones por fila, orden y vuelta al inicio del sistema. */
class SettingsActivity : BaseActivity() {

    companion object {
        var pendingAnnounce: String? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        pendingAnnounce?.let { message ->
            pendingAnnounce = null
            root.post { announce(message) }
        }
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

        content.addView(makeHeading(getString(R.string.settings_title), palette))

        val textOptions = listOf(
            getString(R.string.text_normal),
            getString(R.string.text_large),
            getString(R.string.text_huge)
        )
        addChoice(content, R.string.section_text, textOptions, Prefs.textStep) { index ->
            Prefs.textStep = index
            pendingAnnounce = getString(R.string.settings_applied_text, textOptions[index])
            recreate()
        }

        val contrastOptions = listOf(
            getString(R.string.contrast_light),
            getString(R.string.contrast_dark),
            getString(R.string.contrast_high)
        )
        addChoice(content, R.string.section_contrast, contrastOptions, Prefs.contrast) { index ->
            Prefs.contrast = index
            pendingAnnounce = getString(R.string.settings_applied_contrast, contrastOptions[index])
            recreate()
        }

        val columnOptions = listOf(
            getString(R.string.columns_2),
            getString(R.string.columns_3),
            getString(R.string.columns_4)
        )
        addChoice(content, R.string.section_columns, columnOptions, Prefs.columns - 2) { index ->
            Prefs.columns = index + 2
            pendingAnnounce = getString(R.string.settings_applied_columns, index + 2)
            recreate()
        }

        content.addView(makeSectionTitle(getString(R.string.section_order), palette))
        content.addView(
            makeButton(getString(R.string.open_manage), palette) {
                startActivity(Intent(this@SettingsActivity, ManageAppsActivity::class.java))
            }
        )

        content.addView(makeSectionTitle(getString(R.string.section_pages), palette))
        content.addView(
            makeButton(getString(R.string.open_pages), palette) {
                startActivity(Intent(this@SettingsActivity, ManagePagesActivity::class.java))
            }
        )

        content.addView(makeSectionTitle(getString(R.string.section_license), palette))
        content.addView(makeBody(LicenseText.summary(this, LicenseManager.status(this)), palette))
        content.addView(
            makeButton(getString(R.string.license_open), palette) {
                startActivity(Intent(this@SettingsActivity, LicenseActivity::class.java))
            }
        )

        content.addView(makeSectionTitle(getString(R.string.section_keepalive), palette))
        val keepAlive = layoutInflater.inflate(R.layout.component_keep_alive, content, false)
        KeepAlive.attach(keepAlive)
        styleKeepAlive(keepAlive)
        content.addView(keepAlive)
        val facts = KeepAlive.facts(this)
        content.addView(
            makeBody(
                getString(
                    R.string.keepalive_state_battery,
                    getString(if (facts.batteryUnrestricted) R.string.state_yes else R.string.state_no)
                ),
                palette
            )
        )
        content.addView(
            makeBody(
                getString(
                    R.string.keepalive_state_autostart,
                    getString(if (facts.autostartScreen) R.string.state_yes else R.string.state_no)
                ),
                palette
            )
        )

        content.addView(makeSectionTitle(getString(R.string.section_system), palette))
        content.addView(makeBody(getString(R.string.system_home_explain), palette))
        content.addView(
            makeButton(getString(R.string.system_home_button), palette) {
                AlertDialog.Builder(this@SettingsActivity)
                    .setMessage(getString(R.string.system_home_confirm))
                    .setPositiveButton(R.string.ok) { _, _ ->
                        HomeRole.openSystemHomeSettings(this@SettingsActivity)
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )

        content.addView(
            makeBody(getString(R.string.settings_version, getString(R.string.version_name)), palette).apply {
                setPadding(0, dp(24f), 0, 0)
            }
        )

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )
    }

    /** Los botones de la pieza comun se pintan con la paleta y el tamano de letra del usuario. */
    private fun styleKeepAlive(root: View) {
        val ids = listOf(R.id.keepalive_battery_button, R.id.keepalive_autostart_button)
        for (id in ids) {
            val button = root.findViewById<Button>(id) ?: continue
            button.setTextColor(palette.text)
            button.background = focusBackground(palette)
            button.stateListAnimator = null
            button.isAllCaps = false
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(18f))
            button.minHeight = dp(96f)
        }
    }

    private fun addChoice(
        container: LinearLayout,
        titleRes: Int,
        options: List<String>,
        selected: Int,
        onSelect: (Int) -> Unit
    ) {
        container.addView(makeSectionTitle(getString(titleRes), palette))
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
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
            group.addView(
                option,
                RadioGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        group.setOnCheckedChangeListener { parent, checkedId ->
            val checked = parent.findViewById<RadioButton>(checkedId)
            val index = checked?.tag as? Int
            if (index != null) onSelect(index)
        }
        container.addView(group)
    }
}
