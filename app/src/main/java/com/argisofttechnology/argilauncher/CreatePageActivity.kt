package com.argisofttechnology.argilauncher

import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView

/** Crear una pantalla nueva: nombre y decision sobre el boton de paso. */
class CreatePageActivity : BaseActivity() {

    private lateinit var nameField: EditText
    private var wantsButton = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val pages = Pages.load()
        val previousName = pages.lastOrNull()?.displayName(this)
            ?: getString(R.string.page_default_name)

        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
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
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        content.addView(makeHeading(getString(R.string.page_create_title), palette))
        content.addView(makeBody(getString(R.string.page_create_body), palette))

        nameField = EditText(this).apply {
            hint = getString(R.string.page_name_hint)
            contentDescription = getString(R.string.page_name_label)
            setSingleLine(true)
            setTextColor(palette.text)
            setHintTextColor(palette.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(18f))
            setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
            minimumHeight = dp(64f)
        }
        content.addView(
            nameField,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        content.addView(makeSectionTitle(getString(R.string.page_create_question, previousName), palette))

        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        listOf(getString(R.string.page_create_yes), getString(R.string.page_create_no))
            .forEachIndexed { index, label ->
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
                    isChecked = index == 0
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
            wantsButton = (checked?.tag as? Int ?: 0) == 0
        }
        content.addView(group)

        content.addView(
            makeButton(getString(R.string.page_create_confirm), palette) { create() },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16f) }
        )

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )
    }

    private fun create() {
        val pages = Pages.load()
        val fallback = getString(R.string.page_default_numbered, pages.size + 1)
        val name = nameField.text.toString().trim().ifBlank { fallback }

        pages.add(HomePage(name, mutableListOf(), true))
        val previousIndex = pages.size - 2
        if (previousIndex >= 0) {
            pages[previousIndex].showNext = wantsButton
        }
        Pages.save(pages)

        val message = when {
            previousIndex < 0 -> getString(R.string.page_created, name)
            !wantsButton -> getString(R.string.page_created_without_button, name)
            Pages.fitsNextButton(pages, previousIndex, pages[previousIndex].apps.size) ->
                getString(
                    R.string.page_created_with_button,
                    name,
                    pages[previousIndex].displayName(this)
                )
            else -> getString(
                R.string.page_created_no_slot,
                name,
                pages[previousIndex].displayName(this)
            )
        }

        ManagePagesActivity.pendingAnnounce = message
        finish()
    }
}
