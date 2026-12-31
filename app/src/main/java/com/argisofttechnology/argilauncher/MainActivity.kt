package com.argisofttechnology.argilauncher

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import com.argisofttechnology.argisecurity.LicenseManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Pantalla de inicio. Puede tener varias paginas con nombre. Cada pagina que no es la primera
 * empieza con un boton de vuelta; cada pagina puede terminar con un boton de paso a la
 * siguiente. Ninguna pagina depende de un gesto para poder alcanzarse.
 */
class MainActivity : BaseActivity() {

    private lateinit var pagerHost: FrameLayout
    private lateinit var pageHost: FrameLayout
    private lateinit var recycler: RecyclerView
    private lateinit var adapter: HomeAdapter
    private lateinit var emptyView: TextView
    private lateinit var roleCard: LinearLayout
    private lateinit var licenseCard: LinearLayout
    private lateinit var licenseNotice: TextView
    private lateinit var suiteCard: LinearLayout

    /** La tarjeta de actualizar la suite: solo con licencia definitiva. */
    private lateinit var updateCard: LinearLayout

    /** Para no lanzar dos comprobaciones a la vez. */
    private var comprobando = false
    private var bloqueoMostrado = false

    private var pages: MutableList<HomePage> = mutableListOf()
    private var currentPage = 0
    private var announcedPage = -1
    private var lastItems: List<HomeItem> = emptyList()
    private var launchedPos = -1
    private var pendingFocus = true
    private var builtSignature = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Prefs.setupDone) {
            if (HomeRole.isDefault(this)) {
                // Ya es la pantalla de inicio: no hay nada que configurar y no se le pregunta nada.
                Prefs.setupDone = true
                Prefs.setupStep = 0
            } else {
                startActivity(Intent(this, SetupActivity::class.java))
                finish()
                return
            }
        }
        pages = Pages.load()
        val requested = intent?.getIntExtra(EXTRA_PAGE, -1) ?: -1
        currentPage = if (requested >= 0) {
            requested.coerceIn(0, maxOf(0, pages.lastIndex))
        } else {
            Prefs.currentPage.coerceIn(0, maxOf(0, pages.lastIndex))
        }
        announcedPage = if (requested >= 0) -1 else announcedPage
        buildUi()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        val target = intent?.getIntExtra(EXTRA_PAGE, -1) ?: -1
        if (target >= 0) {
            goToPage(target)
        } else {
            pendingFocus = true
            refresh()
        }
    }

    override fun onResume() {
        super.onResume()
        // Si se habia empezado a actualizar la suite, se mira como quedo lo ultimo que se mando
        // al instalador: al volver del instalador es cuando se sabe si esa app quedo instalada.
        if (Prefs.setupDone) retomarCola()
        if (!Prefs.setupDone) return
        if (!::adapter.isInitialized) {
            buildUi()
            return
        }
        if (builtSignature != Prefs.styleSignature()) {
            reloadPalette()
            buildUi()
            return
        }
        // Si se activo la licencia desde la pantalla de bloqueo, al volver el inicio tiene que
        // volver a ser el inicio y no quedarse en la pantalla de bloqueo.
        if (bloqueoMostrado && !LicenseManager.status(this).blocksHome) {
            bloqueoMostrado = false
            buildUi()
            return
        }
        refresh()
        updateRoleCard()
        updateLicenseCard()
        updateSuiteCard()
        if (currentPage != announcedPage) {
            announcedPage = currentPage
            pageHost.post { announcePage() }
        }
    }

    override fun onPause() {
        super.onPause()
        pendingFocus = true
    }

    @Deprecated("El boton atras no cierra la pantalla de inicio.")
    override fun onBackPressed() {
        // En el inicio no se sale con atras: para cambiar de lanzador esta Ajustes.
    }

    private fun buildUi() {
        builtSignature = Prefs.styleSignature()
        root.removeAllViews()
        if (LicenseManager.status(this).blocksHome) {
            buildBlockUi()
            return
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), dp(12f), dp(16f), dp(0f))
        }
        header.addView(
            makeHeading(getString(R.string.home_title), palette),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(header)

        roleCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(0f), dp(16f), dp(8f))
        }
        roleCard.addView(makeBody(getString(R.string.role_not_default), palette))
        roleCard.addView(
            makeButton(getString(R.string.role_activate), palette) { HomeRole.request(this) }
        )
        root.addView(roleCard)

        pagerHost = FrameLayout(this)
        root.addView(
            pagerHost,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        pageHost = FrameLayout(this)
        pagerHost.addView(
            pageHost,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        recycler = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, Prefs.columns)
            setPadding(dp(8f), dp(4f), dp(8f), dp(8f))
            clipToPadding = false
            setBackgroundColor(palette.background)
            itemAnimator = null
            setHasFixedSize(true)
        }
        adapter = HomeAdapter(
            context = this,
            palette = palette,
            columns = Prefs.columns,
            onOpenApp = { entry, position -> open(entry, position) },
            onLongApp = { entry -> showTileDialog(entry) },
            onActionApp = { entry, action -> handleTileAction(entry, action) },
            onOpenPage = { index -> goToPage(index) },
            onRemoveStep = { pageIndex -> confirmRemoveStep(pageIndex) }
        )
        recycler.adapter = adapter
        pageHost.addView(
            recycler,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        emptyView = makeBody(getString(R.string.page_empty), palette).apply {
            visibility = View.GONE
            setPadding(dp(20f), dp(16f), dp(20f), dp(16f))
        }
        pageHost.addView(
            emptyView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(12f))
        }
        footer.addView(
            makeButton(getString(R.string.home_all_apps), palette) {
                startActivity(Intent(this@MainActivity, AllAppsActivity::class.java))
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6f)
            }
        )
        footer.addView(
            makeButton(getString(R.string.home_settings), palette) {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6f)
            }
        )
        root.addView(footer)

        licenseCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(0f), dp(16f), dp(8f))
            visibility = View.GONE
        }
        licenseNotice = makeBody(getString(R.string.license_home_notice), palette)
        licenseCard.addView(licenseNotice)
        licenseCard.addView(
            makeButton(getString(R.string.license_open), palette) {
                startActivity(Intent(this@MainActivity, LicenseActivity::class.java))
            }
        )
        root.addView(licenseCard)

        // Las apps de la suite que faltan por instalar. Si ya estan todas, esta tarjeta no se ve.
        suiteCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(0f), dp(16f), dp(8f))
            visibility = View.GONE
        }
        root.addView(suiteCard)
        updateSuiteCard()

        // Actualizar la suite entera. Solo se ve con licencia definitiva.
        updateCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(0f), dp(16f), dp(8f))
            visibility = View.GONE
        }
        root.addView(updateCard)
        updateUpdateCard()

        refresh()
        updateRoleCard()
    }

    private fun refresh() {
        pages = Pages.load()
        if (pages.isEmpty()) {
            pages = mutableListOf(HomePage("", mutableListOf(), true))
            Pages.save(pages)
        }
        if (currentPage > pages.lastIndex) currentPage = pages.lastIndex
        if (currentPage < 0) currentPage = 0
        Prefs.currentPage = currentPage

        val visible = AppRepository.visible(this, forceReload = true)
        val derivedHome = pages[0].apps.isEmpty() && !Prefs.homeInitialized
        if (!derivedHome) {
            val result = ArgiHome.sync(pages, visible, Prefs.argiDismissedSet())
            if (result.added > 0) {
                Pages.save(pages)
                if (result.pageIndex == 0 && currentPage != 0) {
                    currentPage = 0
                    Prefs.currentPage = 0
                    pendingFocus = true
                    announcedPage = 0
                }
                val pageName = pages.getOrNull(result.pageIndex)?.displayName(this).orEmpty()
                pageHost.post {
                    announce(
                        resources.getQuantityString(
                            R.plurals.argi_added,
                            result.added,
                            result.added,
                            pageName
                        )
                    )
                }
            }
        }

        lastItems = buildItems(currentPage, visible)
        adapter.submit(lastItems)
        val isEmpty = lastItems.isEmpty()
        recycler.visibility = if (isEmpty) View.GONE else View.VISIBLE
        emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
        updatePageSemantics()
        if (pendingFocus) focusTarget()
    }

    internal fun buildItems(
        pageIndex: Int,
        visible: List<AppEntry> = AppRepository.visible(this, forceReload = true)
    ): List<HomeItem> {
        val page = pages.getOrNull(pageIndex) ?: return emptyList()
        val byKey = visible.associateBy { it.key }

        val apps: List<AppEntry> =
            if (page.apps.isEmpty() && !Prefs.homeInitialized) {
                ArgiHome.argiFirst(visible).take(defaultHomeCount())
            } else {
                page.apps.mapNotNull { byKey[it] }
            }

        val items = ArrayList<HomeItem>()
        if (pageIndex > 0) {
            val previous = pages[pageIndex - 1].displayName(this)
            items.add(HomeItem.Nav(pageIndex - 1, getString(R.string.nav_back_to, previous), false))
        }
        apps.forEach { items.add(HomeItem.App(it)) }
        if (pageIndex < pages.lastIndex && page.showNext && items.size < MAX_HOME_ITEMS) {
            val next = pages[pageIndex + 1].displayName(this)
            items.add(HomeItem.Nav(pageIndex + 1, getString(R.string.nav_go_to, next), true))
        }
        return items
    }

    /**
     * La cuadricula declara su indice de pagina dentro de la coleccion de paginas, y el
     * contenedor declara cuantas paginas hay. Asi el lector puede situar la pagina sin
     * depender solo del anuncio.
     */
    private fun updatePageSemantics() {
        if (pages.isEmpty()) return
        val total = pages.size
        val index = currentPage
        val name = pages[currentPage].displayName(this)

        pagerHost.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.view.ViewGroup"
                @Suppress("DEPRECATION")
                info.collectionInfo = AccessibilityNodeInfo.CollectionInfo.obtain(
                    total,
                    1,
                    false,
                    AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_NONE
                )
            }
        }

        pageHost.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.view.ViewGroup"
                @Suppress("DEPRECATION")
                info.collectionItemInfo =
                    AccessibilityNodeInfo.CollectionItemInfo.obtain(index, 1, 0, 1, false, false)
                if (Build.VERSION.SDK_INT >= 28) {
                    info.paneTitle = name
                }
            }
        }
    }

    private fun announcePage() {
        if (pages.isEmpty() || !::adapter.isInitialized) return
        val page = pages.getOrNull(currentPage) ?: return
        val appCount = lastItems.count { it is HomeItem.App }
        val name = page.displayName(this)
        val text = if (appCount == 0) {
            getString(R.string.page_announce_empty, name, currentPage + 1, pages.size)
        } else {
            resources.getQuantityString(
                R.plurals.page_announce,
                appCount,
                name,
                currentPage + 1,
                pages.size,
                appCount
            )
        }
        announce(text)
    }

    private fun goToPage(index: Int) {
        if (index !in pages.indices) return
        currentPage = index
        Prefs.currentPage = index
        launchedPos = -1
        pendingFocus = true
        refresh()
        announcedPage = index
        pageHost.post { announcePage() }
    }

    private fun defaultHomeCount(): Int = (Prefs.columns * 3).coerceIn(MIN_HOME_ITEMS, MAX_HOME_ITEMS)

    /** La tarjeta solo aparece cuando la prueba se agoto o la licencia tiene un problema. */
    private fun updateLicenseCard() {
        if (!::licenseCard.isInitialized) return
        val status = LicenseManager.status(this)
        // Con la licencia activa no queda rastro en el inicio: el estado se consulta en Ajustes.
        // Durante la prueba se ve que es una demo y cuanto queda.
        val visible = status.state == LicenseManager.State.TRIAL
        licenseCard.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) return
        licenseNotice.text = getString(R.string.demo_notice) + " " + LicenseText.summary(this, status)
    }

    private fun updateRoleCard() {
        roleCard.visibility = if (HomeRole.isDefault(this)) View.GONE else View.VISIBLE
    }

    private fun focusTarget() {
        val count = adapter.itemCount
        if (count == 0) {
            pendingFocus = false
            return
        }
        val target = (if (launchedPos >= 0) launchedPos else 0).coerceIn(0, count - 1)
        recycler.post {
            val view = recycler.layoutManager?.findViewByPosition(target)
            if (view == null) {
                recycler.postDelayed({ focusTarget() }, 150)
                return@post
            }
            view.requestFocus()
            if (accessibilityEnabled()) {
                view.performAccessibilityAction(
                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS,
                    null
                )
            }
            pendingFocus = false
        }
    }

    private fun open(entry: AppEntry, position: Int) {
        if (AppRepository.launch(this, entry)) {
            launchedPos = position
            pendingFocus = true
        } else {
            announce(getString(R.string.open_failed, entry.label))
        }
    }

    private fun showTileDialog(entry: AppEntry) {
        val items = arrayOf(getString(R.string.action_unpin), getString(R.string.action_hide))
        AlertDialog.Builder(this)
            .setTitle(entry.label)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> unpin(entry)
                    1 -> hide(entry)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun handleTileAction(entry: AppEntry, action: Int) {
        when (action) {
            HomeTileView.ACTION_HIDE -> hide(entry)
            HomeTileView.ACTION_UNPIN -> unpin(entry)
        }
    }

    private fun unpin(entry: AppEntry) {
        val page = pages.getOrNull(currentPage) ?: return
        if (page.apps.remove(entry.key)) {
            Pages.save(pages)
            Prefs.homeInitialized = true
            markArgiDismissed(entry)
        }
        refresh()
        announce(
            getString(
                R.string.unpinned_page_announce,
                entry.label,
                pages.getOrNull(currentPage)?.displayName(this).orEmpty()
            )
        )
    }

    private fun hide(entry: AppEntry) {
        val hidden = Prefs.hiddenSet().toMutableSet()
        hidden.add(entry.key)
        Prefs.setHiddenSet(hidden)
        markArgiDismissed(entry)
        refresh()
        announce(
            getString(
                R.string.hidden_page_announce,
                entry.label,
                pages.getOrNull(currentPage)?.displayName(this).orEmpty()
            )
        )
    }

    /** Si la app es de Argi, se recuerda que se quito a proposito para no volver a colocarla. */
    private fun markArgiDismissed(entry: AppEntry) {
        if (!ArgiHome.isArgi(entry)) return
        val dismissed = Prefs.argiDismissedSet().toMutableSet()
        dismissed.add(entry.key)
        Prefs.setArgiDismissed(dismissed)
    }

    private fun confirmRemoveStep(pageIndex: Int) {
        val nextPage = pages.getOrNull(pageIndex + 1) ?: return
        val nextName = nextPage.displayName(this)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.action_remove_step))
            .setMessage(getString(R.string.step_removed, nextName))
            .setPositiveButton(R.string.ok) { _, _ ->
                pages.getOrNull(pageIndex)?.showNext = false
                Pages.save(pages)
                refresh()
                announce(getString(R.string.step_removed, nextName))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_PAGE = "page"
    }

    /**
     * El telefono bloqueado: no se puede seguir usando. Se dibuja aqui mismo, en el inicio, porque
     * el inicio es el telefono entero: no hay rejilla, ni tarjetas, ni nada mas que la salida.
     */
    private fun buildBlockUi() {
        val scroll = android.widget.ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(24f), dp(20f), dp(24f))
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        content.addView(makeHeading(getString(R.string.block_title), palette))
        content.addView(makeBody(getString(R.string.block_message), palette))
        content.addView(
            makeButton(getString(R.string.block_see_license), palette) {
                startActivity(Intent(this@MainActivity, LicenseActivity::class.java))
            },
            fullWidth()
        )
        root.post {
            announce(getString(R.string.block_title) + ". " + getString(R.string.block_message))
        }
    }

    /** Lo llama el vigilante cuando se cumple el plazo con el inicio abierto. */
    fun mostrarBloqueoSiHaceFalta() {
        if (bloqueoMostrado) return
        if (!LicenseManager.status(this).blocksHome) return
        bloqueoMostrado = true
        buildUi()
    }

    /**
     * La seccion de las apps de la suite: solo las que faltan, con su nombre, lo que hacen, su
     * version y el boton para descargarlas e instalarlas. Si no falta ninguna, la tarjeta entera
     * desaparece.
     */
    private fun updateSuiteCard() {
        if (!::suiteCard.isInitialized) return
        suiteCard.removeAllViews()
        val faltan = SuiteApps.missing(this)
        if (faltan.isEmpty()) {
            suiteCard.visibility = View.GONE
            return
        }
        suiteCard.visibility = View.VISIBLE
        suiteCard.addView(makeSectionTitle(getString(R.string.section_suite), palette))
        suiteCard.addView(makeBody(getString(R.string.suite_explain), palette))
        val puedeInstalar = SuiteInstaller.puedeInstalar(this)
        faltan.forEach { app ->
            val texto = if (app.ready) {
                getString(R.string.suite_item, app.name, app.what)
            } else {
                getString(R.string.suite_item_soon, app.name, app.what)
            }
            suiteCard.addView(
                makeBody(texto, palette).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp(18f))
                    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                    setPadding(0, dp(8f), 0, dp(4f))
                }
            )
            if (app.version.isNotEmpty()) {
                suiteCard.addView(makeBody(getString(R.string.suite_version, app.version), palette))
            }
            if (!app.ready) return@forEach
            if (!puedeInstalar) {
                suiteCard.addView(
                    makeButton(getString(R.string.suite_install_open_settings), palette) {
                        abrirPermisoDeInstalacion()
                    }
                )
                return@forEach
            }
            suiteCard.addView(
                makeButton(getString(R.string.suite_download, app.name), palette) {
                    descargarEInstalar(app)
                }
            )
        }
    }

    /** Lleva a la pantalla del permiso de instalar apps, la de este mismo lanzador. */
    private fun abrirPermisoDeInstalacion() {
        if (!SuiteInstaller.abrirAjustesDeInstalacion(this)) {
            announce(getString(R.string.suite_install_settings_missing))
        }
    }

    /**
     * Descarga la app, la comprueba y abre el instalador. Todo se dice en voz alta: el progreso
     * sin pasarse, y al final lo que ha pasado, tanto si va bien como si no.
     */
    private fun descargarEInstalar(app: SuiteApps.App) {
        announce(getString(R.string.suite_downloading, app.name))
        SuiteInstaller.descargarEInstalar(
            this,
            app,
            onProgreso = { progreso ->
                if (progreso in 1..99 && progreso % 25 == 0) {
                    announce(getString(R.string.suite_download_progress, app.name, progreso))
                }
            },
            onFin = { resultado ->
                when (resultado) {
                    is SuiteInstaller.Resultado.Instalando ->
                        announce(getString(R.string.suite_download_done, app.name))

                    is SuiteInstaller.Resultado.Error -> {
                        when (resultado.fallo) {
                            SuiteInstaller.Fallo.SHA ->
                                announce(getString(R.string.suite_download_sha, app.name))

                            SuiteInstaller.Fallo.SIN_PERMISO -> {
                                announce(getString(R.string.suite_install_no_permission))
                                abrirPermisoDeInstalacion()
                            }

                            SuiteInstaller.Fallo.INSTALADOR ->
                                announce(getString(R.string.suite_install_no_installer))

                            else ->
                                announce(getString(R.string.suite_download_failed, app.name))
                        }
                        // La seccion se vuelve a dibujar: si ya se instalo, desaparece sola.
                        updateSuiteCard()
                    }
                }
            }
        )
    }

    /**
     * La tarjeta de actualizar. Solo aparece con licencia definitiva: en demo, en prueba o en el
     * margen no se ofrece, porque quien esta probando no tiene que actualizar nada.
     */
    private fun updateUpdateCard() {
        if (!::updateCard.isInitialized) return
        updateCard.removeAllViews()
        if (LicenseManager.status(this).state != LicenseManager.State.ACTIVE) {
            updateCard.visibility = View.GONE
            return
        }
        updateCard.visibility = View.VISIBLE
        updateCard.addView(makeSectionTitle(getString(R.string.section_update), palette))
        updateCard.addView(makeBody(getString(R.string.update_explain), palette))
        updateCard.addView(
            makeButton(getString(R.string.update_button), palette) { comprobarYActualizar() }
        )
    }

    /**
     * Mira que hay publicado y, si hay algo atrasado, empieza la cola.
     *
     * La lectura va fuera del hilo principal. Si no se puede leer y no hay copia guardada, se
     * dice que no se pudo comprobar: nunca se afirma que todo esta al dia sin saberlo.
     */
    private fun comprobarYActualizar() {
        if (comprobando) return
        comprobando = true
        announce(getString(R.string.update_checking))
        Thread {
            val estado = SuiteUpdates.leer(this)
            val atrasadas = SuiteUpdates.atrasadas(this, estado)
            val lanzador = SuiteUpdates.lanzadorAtrasado(this, estado)
            runOnUiThread {
                comprobando = false
                when (estado) {
                    is SuiteUpdates.Estado.SinDatos,
                    is SuiteUpdates.Estado.Ilegible -> {
                        announce(getString(R.string.update_unknown))
                        return@runOnUiThread
                    }
                    is SuiteUpdates.Estado.Ok -> {
                        if (estado.deCopia) announce(getString(R.string.update_cached))
                    }
                }
                if (atrasadas.isEmpty() && lanzador == null) {
                    announce(getString(R.string.update_none))
                    return@runOnUiThread
                }
                SuiteUpdateQueue.empezar(this, atrasadas.map { it.remoto }, lanzador)
                instalarSiguienteDeLaCola()
            }
        }.start()
    }

    /**
     * Instala el siguiente de la cola. El lanzador va el ultimo y se avisa de que la app se va a
     * cerrar, porque al instalarse a si mismo el telefono la mata.
     */
    private fun instalarSiguienteDeLaCola() {
        val revision = SuiteUpdateQueue.revisar(this)
        if (revision.paso == SuiteUpdateQueue.Paso.NADA) {
            SuiteUpdateQueue.terminar(this)
            announce(getString(R.string.update_done))
            updateSuiteCard()
            return
        }
        val item = revision.item ?: return
        if (!SuiteInstaller.puedeInstalar(this)) {
            announce(getString(R.string.suite_install_no_permission))
            abrirPermisoDeInstalacion()
            return
        }
        val nombre = nombreDe(item)
        if (item.esLanzador) {
            announce(getString(R.string.update_launcher_last))
        } else {
            val (van, total) = SuiteUpdateQueue.cuenta(this)
            announce(getString(R.string.update_progress, nombre, van, total))
        }
        val app = SuiteApps.App(
            id = item.id,
            name = nombre,
            what = "",
            packageName = item.paquete,
            version = item.version,
            url = item.url,
            sha256 = item.sha256
        )
        SuiteInstaller.descargarEInstalar(
            this,
            app,
            onProgreso = { progreso ->
                if (progreso in 1..99 && progreso % 25 == 0) {
                    announce(getString(R.string.suite_download_progress, nombre, progreso))
                }
            },
            onFin = { resultado ->
                when (resultado) {
                    is SuiteInstaller.Resultado.Instalando -> SuiteUpdateQueue.marcarLanzado(this)
                    is SuiteInstaller.Resultado.Error -> {
                        when (resultado.fallo) {
                            SuiteInstaller.Fallo.SHA ->
                                announce(getString(R.string.suite_download_sha, nombre))

                            SuiteInstaller.Fallo.SIN_PERMISO -> {
                                announce(getString(R.string.suite_install_no_permission))
                                abrirPermisoDeInstalacion()
                            }

                            SuiteInstaller.Fallo.INSTALADOR ->
                                announce(getString(R.string.suite_install_no_installer))

                            else -> announce(getString(R.string.suite_download_failed, nombre))
                        }
                        SuiteUpdateQueue.terminar(this)
                    }
                }
            }
        )
    }

    /**
     * Al volver a la app se mira como quedo lo que se habia mandado al instalador: si esa app ya
     * quedo instalada se sigue con la siguiente, y si no, se dice y se deja la cola.
     */
    private fun retomarCola() {
        val revision = SuiteUpdateQueue.revisar(this)
        when (revision.paso) {
            SuiteUpdateQueue.Paso.NADA -> return
            SuiteUpdateQueue.Paso.ESPERANDO -> {
                val item = revision.item ?: return
                if (revision.instalada) {
                    SuiteUpdateQueue.avanzar(this)
                    instalarSiguienteDeLaCola()
                } else {
                    announce(getString(R.string.update_cancelled, nombreDe(item)))
                    SuiteUpdateQueue.terminar(this)
                }
            }
            SuiteUpdateQueue.Paso.SIGUIENTE -> instalarSiguienteDeLaCola()
        }
    }

    /** El nombre de la app tal como se dice en voz alta. */
    private fun nombreDe(item: SuiteUpdateQueue.Item): String {
        if (item.esLanzador) return getString(R.string.app_name)
        return SuiteApps.textos(this, item.id)?.first ?: item.paquete
    }
}
