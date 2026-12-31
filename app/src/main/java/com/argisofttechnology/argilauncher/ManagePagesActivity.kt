package com.argisofttechnology.argilauncher

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView

/**
 * Pantallas del inicio: crear, renombrar, ordenar y borrar. Es tambien el camino que garantiza
 * que ninguna pagina quede inalcanzable aunque no tenga boton de paso.
 */
class ManagePagesActivity : BaseActivity() {

    companion object {
        var pendingAnnounce: String? = null
    }

    private lateinit var listContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onResume() {
        super.onResume()
        renderPages()
        pendingAnnounce?.let { message ->
            pendingAnnounce = null
            root.post { announce(message) }
        }
    }

    private fun buildUi() {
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

        content.addView(makeHeading(getString(R.string.pages_title), palette))
        content.addView(makeBody(getString(R.string.pages_explain), palette))
        content.addView(
            makeButton(getString(R.string.page_create), palette) {
                startActivity(Intent(this@ManagePagesActivity, CreatePageActivity::class.java))
            }
        )

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16f), 0, 0)
        }
        content.addView(listContainer)

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )
    }

    private fun renderPages() {
        listContainer.removeAllViews()
        val pages = Pages.load()
        pages.forEachIndexed { index, page ->
            val appCount = page.apps.size
            val state = resources.getQuantityString(
                R.plurals.page_row_state,
                appCount,
                index + 1,
                pages.size,
                appCount
            )
            val label = getString(R.string.row_description, page.displayName(this), state)
            listContainer.addView(
                makeRowButton(label, palette) { showActions(index) },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, dp(4f), 0, dp(4f)) }
            )
        }
    }

    private fun showActions(index: Int) {
        val pages = Pages.load()
        val page = pages.getOrNull(index) ?: return

        val labels = ArrayList<String>()
        val actions = ArrayList<() -> Unit>()

        labels.add(getString(R.string.act_open_page))
        actions.add { openPage(index) }
        labels.add(getString(R.string.act_rename))
        actions.add { renamePage(index) }
        if (index > 0) {
            labels.add(getString(R.string.act_up))
            actions.add { movePage(index, index - 1) }
        }
        if (index < pages.lastIndex) {
            labels.add(getString(R.string.act_down))
            actions.add { movePage(index, index + 1) }
        }
        labels.add(getString(R.string.act_delete_page))
        actions.add { confirmDelete(index) }

        AlertDialog.Builder(this)
            .setTitle(page.displayName(this))
            .setItems(labels.toTypedArray()) { _, which -> actions[which].invoke() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun openPage(index: Int) {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_PAGE, index)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        startActivity(intent)
        finish()
    }

    private fun renamePage(index: Int) {
        val pages = Pages.load()
        val page = pages.getOrNull(index) ?: return
        val field = EditText(this).apply {
            setText(page.displayName(this@ManagePagesActivity))
            hint = getString(R.string.page_name_hint)
            contentDescription = getString(R.string.page_name_label)
            setSingleLine(true)
            setTextColor(palette.text)
            setHintTextColor(palette.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(17f))
            setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
            minimumHeight = dp(64f)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.renamed_title)
            .setView(field)
            .setPositiveButton(R.string.ok) { _, _ ->
                val list = Pages.load()
                val target = list.getOrNull(index) ?: return@setPositiveButton
                target.name = field.text.toString().trim()
                Pages.save(list)
                renderPages()
                announce(getString(R.string.page_renamed, target.displayName(this)))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun movePage(from: Int, to: Int) {
        val pages = Pages.load()
        val page = pages.getOrNull(from) ?: return
        if (!Pages.movePage(pages, from, to)) return
        Pages.save(pages)
        renderPages()
        announce(
            getString(
                if (to < from) R.string.page_moved_up else R.string.page_moved_down,
                page.displayName(this)
            )
        )
    }

    private fun confirmDelete(index: Int) {
        val pages = Pages.load()
        if (index <= 0) {
            announce(getString(R.string.page_first_cannot_delete))
            return
        }
        val page = pages.getOrNull(index) ?: return
        AlertDialog.Builder(this)
            .setTitle(page.displayName(this))
            .setMessage(getString(R.string.page_delete_confirm, page.displayName(this)))
            .setPositiveButton(R.string.act_delete_page) { _, _ ->
                val list = Pages.load()
                val removed = Pages.deletePage(list, index) ?: return@setPositiveButton
                val target = list[index - 1]
                Pages.save(list)
                if (Prefs.currentPage > list.lastIndex) Prefs.currentPage = list.lastIndex
                renderPages()
                announce(
                    getString(
                        R.string.page_deleted,
                        removed.displayName(this),
                        target.displayName(this)
                    )
                )
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
