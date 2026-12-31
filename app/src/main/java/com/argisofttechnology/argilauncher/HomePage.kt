package com.argisofttechnology.argilauncher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Una pagina del inicio: su nombre, las aplicaciones que lleva y si ofrece el boton de paso
 * a la pagina siguiente.
 */
class HomePage(
    var name: String,
    val apps: MutableList<String>,
    var showNext: Boolean
) {
    fun displayName(context: Context): String =
        if (name.isBlank()) context.getString(R.string.page_default_name) else name
}

/** Lectura, escritura y reglas de capacidad de las paginas. */
object Pages {

    fun load(): MutableList<HomePage> {
        val parsed = parse(Prefs.pagesJson)
        if (parsed.isNotEmpty()) return parsed
        // Migracion desde la version 1: una sola pagina con la lista plana de antes.
        val list = mutableListOf(HomePage("", Prefs.homeList(), true))
        save(list)
        return list
    }

    fun save(pages: List<HomePage>) {
        val array = JSONArray()
        pages.forEach { page ->
            val item = JSONObject()
            item.put("name", page.name)
            item.put("apps", JSONArray(page.apps))
            item.put("next", page.showNext)
            array.put(item)
        }
        Prefs.pagesJson = array.toString()
    }

    private fun parse(raw: String): MutableList<HomePage> {
        val pages = mutableListOf<HomePage>()
        if (raw.isBlank()) return pages
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val apps = mutableListOf<String>()
                val appsArray = item.optJSONArray("apps")
                if (appsArray != null) {
                    for (j in 0 until appsArray.length()) {
                        val key = appsArray.optString(j, "")
                        if (key.isNotBlank()) apps.add(key)
                    }
                }
                pages.add(
                    HomePage(
                        name = item.optString("name", ""),
                        apps = apps,
                        showNext = item.optBoolean("next", true)
                    )
                )
            }
        } catch (e: Exception) {
            pages.clear()
        }
        return pages
    }

    /** Botones de navegacion que ocupa una pagina: el de volver y, si toca, el de ir. */
    fun navSlots(pages: List<HomePage>, index: Int): Int {
        var slots = 0
        if (index > 0) slots++
        if (index < pages.lastIndex && pages[index].showNext) slots++
        return slots
    }

    fun appCapacity(pages: List<HomePage>, index: Int): Int =
        MAX_HOME_ITEMS - navSlots(pages, index)

    /** Borra una pagina y devuelve sus aplicaciones a la anterior. La primera no se borra. */
    fun deletePage(pages: MutableList<HomePage>, index: Int): HomePage? {
        if (index <= 0 || index !in pages.indices) return null
        val removed = pages.removeAt(index)
        val target = pages[index - 1]
        target.apps.addAll(removed.apps)
        return removed
    }

    fun movePage(pages: MutableList<HomePage>, from: Int, to: Int): Boolean {
        if (from !in pages.indices || to !in pages.indices || from == to) return false
        val page = pages.removeAt(from)
        pages.add(to, page)
        return true
    }

    fun fitsNextButton(pages: List<HomePage>, index: Int, appCount: Int): Boolean =
        index < pages.lastIndex && appCount + navSlots(pages, index) <= MAX_HOME_ITEMS
}
