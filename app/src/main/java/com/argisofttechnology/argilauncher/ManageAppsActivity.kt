package com.argisofttechnology.argilauncher

import android.app.AlertDialog
import android.os.Bundle
import android.widget.LinearLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Orden y visibilidad: subir, bajar, poner o quitar del inicio, ocultar o mostrar. */
class ManageAppsActivity : BaseActivity() {

    private lateinit var adapter: AppListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        root.addView(
            makeHeading(getString(R.string.manage_title), palette).apply {
                setPadding(dp(16f), dp(16f), dp(16f), dp(4f))
            }
        )
        root.addView(
            makeBody(getString(R.string.manage_explain), palette).apply {
                setPadding(dp(16f), dp(0f), dp(16f), dp(8f))
            }
        )

        val recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@ManageAppsActivity)
            setPadding(dp(8f), dp(4f), dp(8f), dp(8f))
            clipToPadding = false
            itemAnimator = null
        }
        adapter = AppListAdapter(palette, { entry -> stateOf(entry) }) { entry ->
            showActions(entry)
        }
        recycler.adapter = adapter
        root.addView(recycler, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(
            makeButton(getString(R.string.back), palette) { finish() },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16f), dp(4f), dp(16f), dp(12f)) }
        )

        reload()
    }

    private fun reload() {
        adapter.submit(AppRepository.all(this, forceReload = true))
    }

    private fun stateOf(entry: AppEntry): String {
        if (Prefs.hiddenSet().contains(entry.key)) return getString(R.string.state_hidden)
        val pages = Pages.load()
        pages.forEachIndexed { index, page ->
            val position = page.apps.indexOf(entry.key)
            if (position >= 0) {
                return getString(R.string.state_on_page, page.displayName(this), position + 1)
            }
        }
        return getString(R.string.state_visible)
    }

    private fun showActions(entry: AppEntry) {
        val hidden = Prefs.hiddenSet().contains(entry.key)
        val pages = Pages.load()

        var pageIndex = -1
        var position = -1
        pages.forEachIndexed { index, page ->
            val found = page.apps.indexOf(entry.key)
            if (found >= 0) {
                pageIndex = index
                position = found
            }
        }

        val labels = ArrayList<String>()
        val actions = ArrayList<() -> Unit>()

        if (pageIndex >= 0) {
            val page = pages[pageIndex]
            if (position > 0) {
                labels.add(getString(R.string.act_up))
                actions.add { move(entry, pageIndex, position, position - 1) }
            }
            if (position < page.apps.lastIndex) {
                labels.add(getString(R.string.act_down))
                actions.add { move(entry, pageIndex, position, position + 1) }
            }
            labels.add(getString(R.string.act_unpin))
            actions.add { unpin(entry) }
        } else if (!hidden) {
            labels.add(getString(R.string.act_pin))
            actions.add { choosePage(entry) }
        }

        if (hidden) {
            labels.add(getString(R.string.act_show))
            actions.add { show(entry) }
        } else {
            labels.add(getString(R.string.act_hide))
            actions.add { hide(entry) }
        }

        AlertDialog.Builder(this)
            .setTitle(entry.label)
            .setItems(labels.toTypedArray()) { _, which ->
                actions[which].invoke()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun choosePage(entry: AppEntry) {
        val pages = Pages.load()
        if (pages.size <= 1) {
            pinTo(entry, 0)
            return
        }
        val names = pages.map { it.displayName(this) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.pin_choose_page)
            .setItems(names) { _, which -> pinTo(entry, which) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pinTo(entry: AppEntry, pageIndex: Int) {
        val pages = Pages.load()
        val page = pages.getOrNull(pageIndex) ?: return
        if (page.apps.size >= Pages.appCapacity(pages, pageIndex)) {
            announce(getString(R.string.page_full))
            return
        }
        if (!page.apps.contains(entry.key)) page.apps.add(entry.key)
        Pages.save(pages)
        Prefs.homeInitialized = true
        reload()
        pinMessage(entry, pageIndex)?.let { announce(it) }
    }

    /** Texto del anuncio al anadir una aplicacion, con el nombre de la pantalla de destino. */
    internal fun pinMessage(entry: AppEntry, pageIndex: Int): String? {
        val pages = Pages.load()
        val page = pages.getOrNull(pageIndex) ?: return null
        return getString(R.string.pinned_announce, entry.label, page.displayName(this))
    }

    private fun unpin(entry: AppEntry) {
        val pages = Pages.load()
        pages.forEach { page -> page.apps.remove(entry.key) }
        Pages.save(pages)
        Prefs.homeInitialized = true
        markArgiDismissed(entry)
        reload()
        announce(getString(R.string.unpinned_announce, entry.label))
    }

    private fun move(entry: AppEntry, pageIndex: Int, from: Int, to: Int) {
        val pages = Pages.load()
        val page = pages.getOrNull(pageIndex) ?: return
        if (from !in page.apps.indices || to !in page.apps.indices) return
        val item = page.apps.removeAt(from)
        page.apps.add(to, item)
        Pages.save(pages)
        Prefs.homeInitialized = true
        reload()
        announce(
            getString(
                if (to < from) R.string.moved_up else R.string.moved_down,
                entry.label,
                page.displayName(this)
            )
        )
    }

    private fun hide(entry: AppEntry) {
        val hidden = Prefs.hiddenSet().toMutableSet()
        hidden.add(entry.key)
        Prefs.setHiddenSet(hidden)
        markArgiDismissed(entry)
        reload()
        announce(getString(R.string.hidden_announce, entry.label))
    }

    private fun markArgiDismissed(entry: AppEntry) {
        if (!ArgiHome.isArgi(entry)) return
        val dismissed = Prefs.argiDismissedSet().toMutableSet()
        dismissed.add(entry.key)
        Prefs.setArgiDismissed(dismissed)
    }

    private fun show(entry: AppEntry) {
        val hidden = Prefs.hiddenSet().toMutableSet()
        hidden.remove(entry.key)
        Prefs.setHiddenSet(hidden)
        reload()
        announce(getString(R.string.shown_announce, entry.label))
    }
}
