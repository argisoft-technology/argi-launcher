package com.argisofttechnology.argilauncher

import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * Comprueba el contrato de accesibilidad que sostiene el proyecto: controles reales con nombre,
 * papel, posicion en la coleccion y acciones propias.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AccesibilidadTest {

    private val entry = AppEntry(
        key = "com.ejemplo/.Principal",
        component = ComponentName("com.ejemplo", "com.ejemplo.Principal"),
        label = "WhatsApp",
        icon = ColorDrawable(Color.GRAY)
    )

    @Before
    fun preparar() {
        Prefs.init(RuntimeEnvironment.getApplication())
        Prefs.setupDone = true
        Prefs.columns = 3
        Prefs.textStep = 0
        Prefs.contrast = 0
        Prefs.setHomeList(emptyList())
        Prefs.homeInitialized = false
        Prefs.setHiddenSet(emptySet())
    }

    @Test
    fun elBotonDelInicioEsUnBotonConPosicionEnLaCuadricula() {
        val context = RuntimeEnvironment.getApplication()
        val tile = HomeTileView(context)
        tile.bind(entry, position = 4, columns = 3, palette = Palettes.of(context), onOpen = {}, onLong = {}, onAction = {})

        // El nodo que devuelve Robolectric no rellena la descripcion, por eso se comprueba
        // en la vista; lo que si prueba el nodo es el papel y la posicion en la cuadricula.
        assertEquals("WhatsApp", tile.contentDescription)
        val node = tile.createAccessibilityNodeInfo()
        assertEquals("android.widget.Button", node.className)
        assertNotNull(node.collectionItemInfo)
        assertEquals(1, node.collectionItemInfo.rowIndex)
        assertEquals(1, node.collectionItemInfo.columnIndex)
    }

    @Test
    fun elBotonDelInicioOfreceAccionesPropias() {
        val context = RuntimeEnvironment.getApplication()
        val tile = HomeTileView(context)
        var recibida = -1
        tile.bind(entry, 0, 3, Palettes.of(context), {}, {}, { accion -> recibida = accion })

        val node = tile.createAccessibilityNodeInfo()
        val etiquetas = node.actionList.map { it.label?.toString().orEmpty() }
        assertTrue(etiquetas.any { it.isNotEmpty() })
        assertTrue(etiquetas.size >= 2)
    }

    @Test
    fun laFilaAnunciaNombreYEstado() {
        val context = RuntimeEnvironment.getApplication()
        val row = AppRowView(context)
        row.bind(entry, Palettes.of(context), "posicion 2", {})

        assertEquals("WhatsApp, posicion 2", row.contentDescription)
        val node = row.createAccessibilityNodeInfo()
        assertEquals("android.widget.Button", node.className)
    }

    @Test
    fun elTextoCreceConElAjuste() {
        val context = RuntimeEnvironment.getApplication()
        Prefs.textStep = 0
        val normal = context.textSizeSp(18f)
        Prefs.textStep = 2
        val grande = context.textSizeSp(18f)
        assertTrue(grande > normal * 1.5f)
    }

    @Test
    fun losTresContrastesTienenPaletaPropia() {
        val context = RuntimeEnvironment.getApplication()
        val paletas = (0..2).map { paso ->
            Prefs.contrast = paso
            Palettes.of(context)
        }
        assertEquals(3, paletas.map { it.background to it.text }.distinct().size)
        assertTrue(paletas[2].text != paletas[2].background)
    }

    @Test
    fun elInicioSeAbreEnDerechaAIzquierda() {
        val context = RuntimeEnvironment.getApplication()
        val config = Configuration(context.resources.configuration)
        config.setLayoutDirection(Locale("ar"))
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
        try {
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            assertNotNull(controller.get())
        } finally {
            val back = Configuration(context.resources.configuration)
            back.setLayoutDirection(Locale("es"))
            context.resources.updateConfiguration(back, context.resources.displayMetrics)
        }
    }
}
