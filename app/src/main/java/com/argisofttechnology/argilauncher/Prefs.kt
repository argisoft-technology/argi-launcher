package com.argisofttechnology.argilauncher

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencias del lanzador. Todo se guarda en un solo archivo y se lee de forma sincrona,
 * porque cada pantalla necesita saber el tamano de letra y el contraste antes de dibujar.
 */
object Prefs {
    private const val FILE = "lanzador_prefs"
    private const val SEP = "|"

    private lateinit var sp: SharedPreferences
    private var owner: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        if (!::sp.isInitialized || owner !== app) {
            sp = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            owner = app
        }
    }

    var setupDone: Boolean
        get() = sp.getBoolean("setup_done", false)
        set(value) = sp.edit().putBoolean("setup_done", value).apply()

    /** 2, 3 o 4 botones por fila. */
    var columns: Int
        get() = sp.getInt("columns", 3).coerceIn(2, 4)
        set(value) = sp.edit().putInt("columns", value.coerceIn(2, 4)).apply()

    /** 0 normal, 1 grande, 2 muy grande. */
    var textStep: Int
        get() = sp.getInt("text_step", 0).coerceIn(0, 2)
        set(value) = sp.edit().putInt("text_step", value.coerceIn(0, 2)).apply()

    /** 0 claro, 1 oscuro, 2 alto contraste. */
    var contrast: Int
        get() = sp.getInt("contrast", 0).coerceIn(0, 2)
        set(value) = sp.edit().putInt("contrast", value.coerceIn(0, 2)).apply()

    var homeOrder: String
        get() = sp.getString("home_order", "").orEmpty()
        set(value) = sp.edit().putString("home_order", value).apply()

    var homeInitialized: Boolean
        get() = sp.getBoolean("home_initialized", false)
        set(value) = sp.edit().putBoolean("home_initialized", value).apply()

    /** Paso del asistente inicial, para no volver a empezar si Android recrea la pantalla. */
    var setupStep: Int
        get() = sp.getInt("setup_step", 0).coerceIn(0, 4)
        set(value) = sp.edit().putInt("setup_step", value.coerceIn(0, 4)).apply()

    /** Paginas del inicio, guardadas como JSON. Ver HomePage.kt. */
    var pagesJson: String
        get() = sp.getString("pages_json", "").orEmpty()
        set(value) = sp.edit().putString("pages_json", value).apply()

    /** Ultima pagina en la que estaba el usuario. */
    var currentPage: Int
        get() = sp.getInt("current_page", 0)
        set(value) = sp.edit().putInt("current_page", value).apply()

    /** Apps de Argi que el usuario quito del inicio a proposito: no se vuelven a colocar solas. */
    var argiDismissed: String
        get() = sp.getString("argi_dismissed", "").orEmpty()
        set(value) = sp.edit().putString("argi_dismissed", value).apply()

    fun argiDismissedSet(): MutableSet<String> =
        argiDismissed.split(SEP).filter { it.isNotBlank() }.toMutableSet()

    fun setArgiDismissed(set: Set<String>) {
        argiDismissed = set.joinToString(SEP)
    }

    var hidden: String
        get() = sp.getString("hidden", "").orEmpty()
        set(value) = sp.edit().putString("hidden", value).apply()

    fun textScale(): Float = when (textStep) {
        1 -> 1.35f
        2 -> 1.70f
        else -> 1.0f
    }

    fun homeList(): MutableList<String> =
        homeOrder.split(SEP).filter { it.isNotBlank() }.toMutableList()

    fun setHomeList(list: List<String>) {
        homeOrder = list.joinToString(SEP)
    }

    fun hiddenSet(): MutableSet<String> =
        hidden.split(SEP).filter { it.isNotBlank() }.toMutableSet()

    fun setHiddenSet(set: Set<String>) {
        hidden = set.joinToString(SEP)
    }

    fun styleSignature(): String = "$columns-$textStep-$contrast"
}
