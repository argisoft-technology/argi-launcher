package com.argisofttechnology.argilauncher

import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Normalizer

/** Lista completa de aplicaciones en vertical, con busqueda por letra o por nombre. */
class AllAppsActivity : BaseActivity() {

    private lateinit var adapter: AppListAdapter
    private lateinit var countView: TextView
    private lateinit var searchField: EditText
    private var all: List<AppEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        root.addView(
            makeHeading(getString(R.string.all_apps_title), palette).apply {
                setPadding(dp(16f), dp(16f), dp(16f), dp(4f))
            }
        )

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(4f), dp(16f), dp(4f))
        }
        searchField = EditText(this).apply {
            hint = getString(R.string.search_hint)
            contentDescription = getString(R.string.search_label)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(17f))
            setTextColor(palette.text)
            setHintTextColor(palette.text)
            minimumHeight = dp(64f)
        }
        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter(s?.toString().orEmpty())
            }
        })
        searchRow.addView(
            searchField,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        searchRow.addView(
            makeButton(getString(R.string.clear_search), palette) { searchField.setText("") },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6f) }
        )
        root.addView(searchRow)

        countView = makeBody("", palette).apply {
            setPadding(dp(16f), dp(4f), dp(16f), dp(4f))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(countView)

        val recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@AllAppsActivity)
            setPadding(dp(8f), dp(4f), dp(8f), dp(8f))
            clipToPadding = false
            itemAnimator = null
        }
        adapter = AppListAdapter(palette, null) { entry ->
            if (AppRepository.launch(this, entry)) {
                finish()
            } else {
                announce(getString(R.string.open_failed, entry.label))
            }
        }
        recycler.adapter = adapter
        root.addView(recycler, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )

        all = AppRepository.visible(this, forceReload = true)
        applyFilter("")
    }

    private fun applyFilter(query: String) {
        val text = normalize(query.trim())
        val list = if (text.isEmpty()) all else all.filter { normalize(it.label).contains(text) }
        adapter.submit(list)
        countView.text = if (list.isEmpty()) {
            getString(R.string.count_none)
        } else {
            resources.getQuantityString(R.plurals.count_apps, list.size, list.size)
        }
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "").lowercase()
    }
}
