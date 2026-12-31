package com.argisofttechnology.argilauncher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import java.text.Collator
import java.util.Locale

class AppEntry(
    val key: String,
    val component: ComponentName,
    val label: String,
    val icon: Drawable
)

/**
 * Lista de aplicaciones con actividad de lanzador, obtenida con LauncherApps.
 * No se usa QUERY_ALL_PACKAGES: la visibilidad la da el bloque <queries> del manifiesto.
 */
object AppRepository {
    private var cache: List<AppEntry>? = null

    fun invalidate() {
        cache = null
    }

    fun all(context: Context, forceReload: Boolean = false): List<AppEntry> {
        if (!forceReload) cache?.let { return it }

        val launcherApps = context.getSystemService(LauncherApps::class.java)
            ?: return emptyList()

        val entries = ArrayList<AppEntry>()
        try {
            for (info in launcherApps.getActivityList(null, Process.myUserHandle())) {
                if (info.applicationInfo.packageName == context.packageName) continue
                val component = info.componentName
                val label = info.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: component.packageName
                val icon = try {
                    info.getBadgedIcon(0)
                } catch (e: Exception) {
                    info.applicationInfo.loadIcon(context.packageManager)
                }
                entries.add(AppEntry(component.flattenToString(), component, label, icon))
            }
        } catch (e: Exception) {
            // Si el sistema no responde, se devuelve lo que haya.
        }

        val collator = Collator.getInstance(Locale.getDefault())
        entries.sortWith(compareBy(collator) { it.label })
        cache = entries
        return entries
    }

    fun launch(context: Context, entry: AppEntry): Boolean {
        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return false
        return try {
            launcherApps.startMainActivity(entry.component, Process.myUserHandle(), null, null)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun visible(context: Context, forceReload: Boolean = true): List<AppEntry> {
        val hidden = Prefs.hiddenSet()
        return all(context, forceReload).filter { !hidden.contains(it.key) }
    }
}
