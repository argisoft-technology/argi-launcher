package com.argisofttechnology.argilauncher

import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Las apps de Argi Suite se colocan solas en la pantalla principal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ArgiAppsTest {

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
        Prefs.argiDismissed = ""
        Prefs.hidden = ""
    }

    private fun app(pkg: String, label: String) = AppEntry(
        key = "$pkg/.Main",
        component = ComponentName(pkg, "$pkg.Main"),
        label = label,
        icon = ColorDrawable(Color.GRAY)
    )

    private fun argi(name: String) = app("com.argisofttechnology.$name", name)
    private fun otra(name: String) = app("com.ejemplo.$name", name)

    @Test
    fun reconoceLasAppsDeArgiPorElPrefijoDelPaquete() {
        assertTrue(ArgiHome.isArgi(argi("phone")))
        assertTrue(ArgiHome.isArgi("com.argisofttechnology.argilauncher"))
        assertFalse(ArgiHome.isArgi(otra("banco")))
        assertFalse(ArgiHome.isArgi("com.argisofttechnology2.falsa"))
    }

    @Test
    fun lasAppsDeArgiVanPrimero() {
        val visible = listOf(otra("banco"), argi("phone"), otra("camara"), argi("sms"))
        val orden = ArgiHome.argiFirst(visible).map { it.label }
        assertEquals(listOf("phone", "sms", "banco", "camara"), orden)
    }

    @Test
    fun unaAppDeArgiYaInstaladaEntraAlPrincipioDeLaPrimeraPagina() {
        val pages = mutableListOf(
            HomePage("Principal", mutableListOf("com.ejemplo.banco/.Main"), true)
        )
        val result = ArgiHome.sync(pages, listOf(otra("banco"), argi("phone")), emptySet())
        assertEquals(1, result.added)
        assertEquals(0, result.pageIndex)
        assertEquals(
            listOf("com.argisofttechnology.phone/.Main", "com.ejemplo.banco/.Main"),
            pages[0].apps
        )
    }

    @Test
    fun unaAppDeArgiInstaladaDespuesEntraIgual() {
        val pages = mutableListOf(HomePage("Principal", mutableListOf("com.ejemplo.banco/.Main"), true))
        ArgiHome.sync(pages, listOf(otra("banco")), emptySet())
        // mas tarde aparece Argi Phone instalada
        val result = ArgiHome.sync(
            pages,
            listOf(otra("banco"), argi("phone")),
            emptySet()
        )
        assertEquals(1, result.added)
        assertTrue(pages[0].apps.contains("com.argisofttechnology.phone/.Main"))
    }

    @Test
    fun lasAppsQueNoSonDeArgiNoSeAnadenSolas() {
        val pages = mutableListOf(HomePage("Principal", mutableListOf(), true))
        val result = ArgiHome.sync(pages, listOf(otra("banco"), otra("camara")), emptySet())
        assertEquals(0, result.added)
        assertTrue(pages[0].apps.isEmpty())
    }

    @Test
    fun unaAppDeArgiQuitadaAPropositoNoVuelve() {
        val pages = mutableListOf(HomePage("Principal", mutableListOf(), true))
        val entrada = argi("phone")
        val result = ArgiHome.sync(pages, listOf(entrada), setOf(entrada.key))
        assertEquals(0, result.added)
        assertTrue(pages[0].apps.isEmpty())
    }

    @Test
    fun siLaPrimeraPaginaEstaLlenaSePruebaLaSiguiente() {
        val lleno = (1..12).map { "com.ejemplo.app$it/.Main" }.toMutableList()
        val pages = mutableListOf(
            HomePage("Principal", lleno, false),
            HomePage("Mas", mutableListOf(), true)
        )
        val result = ArgiHome.sync(pages, listOf(argi("phone")), emptySet())
        assertEquals(1, result.added)
        assertEquals(1, result.pageIndex)
        assertTrue(pages[1].apps.contains("com.argisofttechnology.phone/.Main"))
    }

    @Test
    fun conElInicioSinPersonalizarLasAppsDeArgiSalenPrimero() {
        val visible = listOf(otra("banco"), otra("camara"), argi("phone"), otra("mapas"))
        Pages.save(mutableListOf(HomePage("", mutableListOf(), true)))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(0, visible)
        assertEquals(4, items.size)
        assertEquals("phone", (items[0] as HomeItem.App).entry.label)
    }

    @Test
    fun unaAppDeArgiQueEstabaEnOtraPaginaSeTraeALaPrincipal() {
        val pages = mutableListOf(
            HomePage("Principal", mutableListOf("com.ejemplo.banco/.Main"), true),
            HomePage("Musica", mutableListOf("com.argisofttechnology.phone/.Main"), true)
        )
        val result = ArgiHome.sync(pages, listOf(otra("banco"), argi("phone")), emptySet())
        assertEquals(1, result.added)
        assertEquals(0, result.pageIndex)
        assertTrue(pages[0].apps.contains("com.argisofttechnology.phone/.Main"))
        assertFalse(pages[1].apps.contains("com.argisofttechnology.phone/.Main"))
    }

    @Test
    fun conVariasPaginasYLaPrimeraVaciaLaAppDeArgiSaleIgual() {
        val visible = listOf(otra("banco"), argi("phone"))
        Pages.save(
            mutableListOf(
                HomePage("Principal", mutableListOf(), true),
                HomePage("Musica", mutableListOf("com.ejemplo.banco/.Main"), true)
            )
        )
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(0, visible)
        assertTrue(items.any { it is HomeItem.App && it.entry.label == "phone" })
        assertEquals("phone", (items[0] as HomeItem.App).entry.label)
    }

    @Test
    fun unaAppYaInstaladaEntraConElInicioPersonalizado() {
        Prefs.homeInitialized = true
        val pages = mutableListOf(
            HomePage("Principal", mutableListOf("com.ejemplo.banco/.Main", "com.ejemplo.camara/.Main"), true)
        )
        Pages.save(pages)
        val visible = listOf(otra("banco"), otra("camara"), argi("phone"))
        val result = ArgiHome.sync(pages, visible, emptySet())
        assertEquals(1, result.added)
        Pages.save(pages)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val items = activity.buildItems(0, visible)
        assertEquals("phone", (items[0] as HomeItem.App).entry.label)
    }

    @Test
    fun elAvisoDeAppDeArgiAnadidaNombraLaPagina() {
        val texto = context.resources.getQuantityString(R.plurals.argi_added, 1, 1, "Principal")
        assertTrue(texto.contains("Principal"))
        assertTrue(texto.contains("1"))
    }
}
