package com.argisofttechnology.argilauncher.keepalive

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import com.argisofttechnology.argilauncher.R

/** Lo que el telefono deja o no deja hacer a la app cuando no esta delante. */
data class KeepAliveFacts(
    val batteryUnrestricted: Boolean,
    val autostartScreen: Boolean
)

/**
 * Pieza reutilizable: que el telefono no duerma la app.
 *
 * En varias marcas (Xiaomi y su MIUI sobre todo) una app con la bateria
 * restringida no arranca de fondo, y entonces no atiende un aviso ni una
 * llamada. Android no deja cambiar esos ajustes por codigo: lo unico que se
 * puede hacer es llevar a la persona a la pantalla exacta, y decir en el
 * diagnostico en que estado esta.
 *
 * No depende de nada mas de Argi Phone: se copia esta carpeta, el diseno
 * component_keep_alive.xml y las cadenas keepalive_*, y funciona en cualquier
 * app de la suite.
 */
object KeepAlive {

    fun facts(context: Context): KeepAliveFacts = KeepAliveFacts(
        batteryUnrestricted = batteryUnrestricted(context),
        autostartScreen = autostartIntent(context) != null
    )

    /** Si el sistema deja a la app trabajar sin restriccion de bateria. */
    fun batteryUnrestricted(context: Context): Boolean = try {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
    } catch (e: Exception) {
        false
    }

    /** La pantalla para que no se optimice la bateria de esta app. */
    fun batteryIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return null
        val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        request.data = Uri.parse("package:" + context.packageName)
        if (resolves(context, request)) return request
        // Respaldo: la lista de apps, donde se elige a mano.
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        return if (resolves(context, list)) list else null
    }

    /** La pantalla de autoarranque de MIUI, que es propia de Xiaomi. */
    fun autostartIntent(context: Context): Intent? {
        val candidates = listOf(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            ),
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.appmanager.ApplicationsDetailsActivity"
            )
        )
        for (component in candidates) {
            val intent = Intent("miui.intent.action.OP_AUTO_START")
                .addCategory(Intent.CATEGORY_DEFAULT)
                .setComponent(component)
            if (resolves(context, intent)) return intent
        }
        return null
    }

    /** Si el telefono tiene esa pantalla, sin abrirla. */
    fun resolves(context: Context, intent: Intent): Boolean = try {
        intent.resolveActivity(context.packageManager) != null
    } catch (e: Exception) {
        false
    }

    fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Si el fabricante la anuncia y no la tiene, no se cae la pantalla.
        }
    }

    /**
     * Conecta los dos botones de component_keep_alive.xml.
     *
     * El de la bateria se anuncia al pulsarlo; el de autoarranque se esconde en
     * los telefonos que no tienen esa pantalla, que son casi todos.
     */
    fun attach(root: View) {
        val context = root.context
        val batteryButton = root.findViewById<Button>(R.id.keepalive_battery_button)
        val battery = batteryIntent(context)
        if (batteryButton != null) {
            if (battery == null) {
                batteryButton.visibility = View.GONE
            } else {
                batteryButton.setOnClickListener {
                    root.announceForAccessibility(context.getString(R.string.keepalive_battery_opening))
                    open(context, battery)
                }
            }
        }
        val autostartButton = root.findViewById<Button>(R.id.keepalive_autostart_button)
        val autostart = autostartIntent(context)
        if (autostartButton != null) {
            if (autostart == null) {
                autostartButton.visibility = View.GONE
            } else {
                autostartButton.setOnClickListener {
                    root.announceForAccessibility(context.getString(R.string.keepalive_autostart_opening))
                    open(context, autostart)
                }
            }
        }
    }
}
