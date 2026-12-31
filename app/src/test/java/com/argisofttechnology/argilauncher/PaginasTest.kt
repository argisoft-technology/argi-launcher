package com.argisofttechnology.argilauncher

import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Paginas del inicio: guardado, navegacion, borrado y reglas de hueco. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PaginasTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun preparar() {
        Prefs.init(context)
        Prefs.setupDone = true
        Prefs.pagesJson = ""
        Prefs.homeOrder = ""
        Prefs.homeInitialized = false
        Prefs.currentPage = 0
        Prefs.columns = 3
    }

    private fun app(n: Int) = AppEntry(
        key = "p$n/.Main",
        component = ComponentName("p$n", "p$n.Main"),
        label = "App $n",
        icon = ColorDrawable(Color.GRAY)
    )

    private fun findRecycler(view: View): RecyclerView? {
        if (view is RecyclerView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findRecycler(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    @Test
    fun lasPaginasSeGuardanYSeRecuperan() {
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf("a/.A"), true),
                HomePage("Musica", mutableListOf("b/.B"), false)
            )
        )
        val back = Pages.load()
        assertEquals(2, back.size)
        assertEquals("Musica", back[1].name)
        assertEquals(listOf("b/.B"), back[1].apps)
        assertFalse(back[1].showNext)
    }

    @Test
    fun laPrimeraPaginaUsaElNombrePorDefecto() {
        Pages.save(mutableListOf(HomePage("", mutableListOf(), true)))
        assertEquals(
            context.getString(R.string.page_default_name),
            Pages.load()[0].displayName(context)
        )
    }

    @Test
    fun borrarUnaPaginaDevuelveSusAplicacionesALaAnterior() {
        val pages = mutableListOf(
            HomePage("Principal", mutableListOf("a/.A"), true),
            HomePage("Musica", mutableListOf("b/.B", "c/.C"), true)
        )
        val removed = Pages.deletePage(pages, 1)
        assertNotNull(removed)
        assertEquals(1, pages.size)
        assertEquals(listOf("a/.A", "b/.B", "c/.C"), pages[0].apps)
    }

    @Test
    fun laPrimeraPaginaNoSeBorra() {
        val pages = mutableListOf(HomePage("Principal", mutableListOf("a/.A"), true))
        assertNull(Pages.deletePage(pages, 0))
        assertEquals(1, pages.size)
    }

    @Test
    fun lasPaginasSePuedenReordenar() {
        val pages = mutableListOf(
            HomePage("A", mutableListOf(), true),
            HomePage("B", mutableListOf(), true)
        )
        assertTrue(Pages.movePage(pages, 0, 1))
        assertEquals("B", pages[0].name)
    }

    @Test
    fun laPrimeraPaginaOfreceElBotonDePaso() {
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf(), true),
                HomePage("Musica", mutableListOf(), true)
            )
        )
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(0, emptyList())
        assertEquals(1, items.size)
        val nav = items[0] as HomeItem.Nav
        assertEquals(context.getString(R.string.nav_go_to, "Musica"), nav.label)
        assertTrue(nav.isNext)
    }

    @Test
    fun laPaginaDelMedioVuelvePrimeroYSaleDespues() {
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf(), true),
                HomePage("Musica", mutableListOf(), true),
                HomePage("Ajustes", mutableListOf(), true)
            )
        )
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(1, emptyList())
        assertEquals(2, items.size)
        val first = items[0] as HomeItem.Nav
        val last = items[1] as HomeItem.Nav
        assertEquals(context.getString(R.string.nav_back_to, "Principal"), first.label)
        assertFalse(first.isNext)
        assertEquals(context.getString(R.string.nav_go_to, "Ajustes"), last.label)
        assertTrue(last.isNext)
    }

    @Test
    fun sinBotonDePasoLaPaginaSigueExistiendoYSeAlcanzaDesdeAjustes() {
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf(), false),
                HomePage("Musica", mutableListOf(), true)
            )
        )
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue(activity.buildItems(0, emptyList()).isEmpty())
        val second = activity.buildItems(1, emptyList())
        assertEquals(1, second.size)
        assertEquals(
            context.getString(R.string.nav_back_to, "Principal"),
            (second[0] as HomeItem.Nav).label
        )
    }

    @Test
    fun laPaginaLlenaNoLlevaBotonDePaso() {
        val apps = (1..12).map { app(it) }
        Pages.save(
            mutableListOf(
                HomePage("Principal", apps.map { it.key }.toMutableList(), true),
                HomePage("Musica", mutableListOf(), true)
            )
        )
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(0, apps)
        assertEquals(12, items.size)
        assertTrue(items.none { it is HomeItem.Nav })
    }

    @Test
    fun laCuadriculaDeclaraElIndiceDePagina() {
        Pages.save(
            mutableListOf(
                HomePage("A", mutableListOf(), true),
                HomePage("B", mutableListOf(), true),
                HomePage("C", mutableListOf(), true)
            )
        )
        Prefs.currentPage = 1
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val recycler = findRecycler(activity.window.decorView)
        assertNotNull(recycler)
        val pageHost = recycler!!.parent as View
        val node = pageHost.createAccessibilityNodeInfo()
        assertNotNull(node.collectionItemInfo)
        assertEquals(1, node.collectionItemInfo.rowIndex)
    }

    @Test
    fun laEtiquetaDePonerNoPresuponeUnaSolaPantalla() {
        val etiqueta = context.getString(R.string.act_pin)
        assertFalse(etiqueta.lowercase().contains("inicio"))
        assertFalse(etiqueta.lowercase().contains("home"))
        assertTrue(etiqueta.contains("…") || etiqueta.contains("..."))
    }

    @Test
    fun elAnuncioDeAnadirNombraLaPantallaDeDestino() {
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf(), true),
                HomePage("Más", mutableListOf(), true)
            )
        )
        val activity = Robolectric.buildActivity(ManageAppsActivity::class.java).setup().get()
        val mensaje = activity.pinMessage(app(1), 1)
        assertNotNull(mensaje)
        assertTrue(mensaje!!.contains("Más"))
        assertFalse(mensaje.lowercase().contains("inicio"))
        assertFalse(mensaje.lowercase().contains("home"))
    }

    @Test
    fun laPaginaSeAnunciaConNombreIndiceYNumeroDeBotones() {
        val texto = context.resources.getQuantityString(
            R.plurals.page_announce, 9, "Musica", 2, 3, 9
        )
        assertTrue(texto.contains("Musica"))
        assertTrue(texto.contains("2"))
        assertTrue(texto.contains("9"))
    }
}
