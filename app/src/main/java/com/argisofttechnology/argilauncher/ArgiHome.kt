package com.argisofttechnology.argilauncher

/**
 * Coloca solas las aplicaciones de Argi Suite en el inicio. Se reconocen por el prefijo del
 * paquete, sin dialogos y sin permisos: es el propio lanzador el que manda en su pantalla.
 */
object ArgiHome {

    const val PREFIX = "com.argisofttechnology."

    fun isArgi(entry: AppEntry): Boolean =
        entry.component.packageName.startsWith(PREFIX)

    fun isArgi(packageName: String): Boolean = packageName.startsWith(PREFIX)

    /** Las apps de Argi primero, para que sean lo primero que se encuentra. */
    fun argiFirst(visible: List<AppEntry>): List<AppEntry> =
        visible.filter { isArgi(it) } + visible.filterNot { isArgi(it) }

    class Result(val added: Int, val pageIndex: Int)

    /**
     * Deja todas las apps de Argi instaladas en la primera pagina, al principio.
     *
     * Cubre los dos casos: la que se instala despues y la que ya estaba antes de actualizar
     * el lanzador. Si estaba en otra pagina, se trae a la primera, porque el requisito es que
     * esten en la pantalla principal. Si la primera pagina esta llena, se prueba la siguiente
     * para no dejarla fuera del inicio.
     */
    fun sync(
        pages: MutableList<HomePage>,
        visible: List<AppEntry>,
        dismissed: Set<String>
    ): Result {
        if (pages.isEmpty()) return Result(0, 0)

        val argiVisible = visible.filter { isArgi(it) && it.key !in dismissed }
        if (argiVisible.isEmpty()) return Result(0, 0)

        var added = 0
        var firstPage = -1

        // Al reves para que, al insertar al principio, queden en su orden natural.
        for (entry in argiVisible.asReversed()) {
            val location = pages.indexOfFirst { it.apps.contains(entry.key) }
            if (location == 0) continue

            if (location > 0) {
                // Esta en una pagina secundaria: se trae a la principal si hay sitio.
                if (pages[0].apps.size < Pages.appCapacity(pages, 0)) {
                    pages[location].apps.remove(entry.key)
                    pages[0].apps.add(0, entry.key)
                    if (firstPage < 0) firstPage = 0
                    added++
                }
                continue
            }

            // No esta en ninguna pagina: entra en la primera que tenga hueco.
            for (index in pages.indices) {
                if (pages[index].apps.size < Pages.appCapacity(pages, index)) {
                    if (index == 0) {
                        pages[index].apps.add(0, entry.key)
                    } else {
                        pages[index].apps.add(entry.key)
                    }
                    if (firstPage < 0) firstPage = index
                    added++
                    break
                }
            }
        }
        return Result(added, if (firstPage >= 0) firstPage else 0)
    }
}
