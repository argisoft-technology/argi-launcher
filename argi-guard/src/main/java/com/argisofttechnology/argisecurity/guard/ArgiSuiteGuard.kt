package com.argisofttechnology.argisecurity.guard

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Lo que usa una app satelite para saber si puede funcionar.
 *
 * No decide nada por su cuenta y no lleva su propia cuenta de la prueba: pregunta a Argi Launcher,
 * comprueba que la respuesta venga firmada con la llave del dispositivo y, si no, bloquea. Asi no
 * hay dos verdades distintas en la suite: la licencia vive en un solo sitio y el reloj tambien.
 *
 * Cuando llamar a [attach]: una vez, desde el Application de la satelite. El guardia se encarga
 * del resto: mira al abrir cada pantalla, al volver a ella, y cuando se cumple el plazo. Al cumplirse
 * el plazo bloquea en el acto, aunque la persona este usando la app, porque detras hay un WhatsApp y
 * un telefono para activar en el momento. La unica excepcion es la alarma ([RESPETAR_ALARMA]).
 *
 * [require] sigue existiendo para una pantalla suelta, pero lo normal es [attach].
 */
object ArgiSuiteGuard {

    const val LAUNCHER_PACKAGE = "com.argisofttechnology.argilauncher"
    private const val AUTORIDAD = "com.argisofttechnology.argilauncher.license"

    const val STATUS_TRIAL = 0
    const val STATUS_ACTIVE = 1
    const val STATUS_EXPIRED = 2
    const val STATUS_TAMPERED = 3
    const val STATUS_NOT_CONFIGURED = 4

    /** El lanzador no tiene codigo de prueba todavia: hay que pedirlo y pegarlo. */
    const val STATUS_NO_CODE = 9

    /** Margen de los primeros minutos del lanzador: la suite funciona mientras quede. */
    const val STATUS_GRACE = 10

    enum class State {
        ACTIVE,
        TRIAL,
        EXPIRED,

        /** Margen de los primeros minutos del lanzador. Se puede usar. */
        GRACE,

        /** El lanzador no tiene codigo de prueba: la suite no funciona hasta que lo pegue. */
        NO_CODE,

        TAMPERED,
        NOT_CONFIGURED,

        /** Argi Launcher no esta instalado. */
        LAUNCHER_MISSING,

        /** Hay un Argi Launcher instalado, pero no es el de Argi Soft Technology. */
        LAUNCHER_MISMATCH,

        /** Argi Launcher esta, pero no respondio. */
        UNREACHABLE
    }

    data class Result(val state: State, val remainingMs: Long, val trialMinutes: Int) {
        val allowed: Boolean
            get() = state == State.ACTIVE || state == State.TRIAL || state == State.GRACE
    }

    private var androidId: String = ""
    private var certHash: String = ""
    private var initialized = false

    /**
     * Excepcion de alarma, aprobada: si hay una alarma sonando o a punto de sonar, suena y el
     * bloqueo aparece despues. En todo lo demas, bloqueo en el acto. Una linea para cambiarla.
     */
    const val RESPETAR_ALARMA: Boolean = true

    /**
     * Aviso de demo en la propia app. Encendido: mientras la suite este en prueba, cada satelite
     * lo dice en pantalla y en voz alta. Se puede apagar aqui, en una linea, para una app que
     * prefiera ponerlo por su cuenta con [demoText]. Para quitar el aviso solo en una pantalla
     * concreta, [avisoDemoEnPantalla].
     */
    const val MOSTRAR_AVISO_DEMO: Boolean = true

    /** Pantallas donde la app ha pedido que no salga el aviso. */
    private val sinAvisoDemo = java.util.WeakHashMap<Activity, Boolean>()

    /**
     * Quita el aviso de demo en esta pantalla concreta, o lo vuelve a poner.
     *
     * Es para la pantalla que manda por encima de todo: la alarma que esta sonando. Ahi la franja
     * sobra y no se pinta; en el resto de pantallas de la misma app sigue saliendo.
     *
     * Mientras haya una alarma en marcha ([alarmaEnMarcha]) el aviso tampoco sale, sin que la app
     * tenga que decir nada: en ese momento manda la alarma.
     *
     * Se llama una vez, en el onCreate de esa pantalla:
     *     ArgiSuiteGuard.avisoDemoEnPantalla(this, false)
     */
    fun avisoDemoEnPantalla(activity: Activity, mostrar: Boolean) {
        if (mostrar) sinAvisoDemo.remove(activity) else sinAvisoDemo[activity] = true
        if (!mostrar) ArgiDemoNotice.hide(activity)
    }

    private var alarmaEnCurso = false

    /** Argi Alarm avisa de que hay una alarma sonando o a punto de sonar. */
    fun alarmaEnMarcha(enMarcha: Boolean) {
        alarmaEnCurso = enMarcha
    }

    /** Lo que se espera entre reintento y reintento del primer arranque. */
    private const val ESPERA_REINTENTO_MS = 2_000L

    /** Cuantos reintentos se llevan hechos desde el ultimo "no se puede" sin nada guardado. */
    private var reintentosPrimerArranque = 0

    private val handler = Handler(Looper.getMainLooper())
    private var vigilando = false
    private var actividad: WeakReference<Activity>? = null

    private val vigilante = object : Runnable {
        override fun run() {
            val ctx = actividad?.get() ?: return
            val result = check(ctx)
            aplicarAvisoDemo(ctx, result)
            if (!result.allowed) {
                if (RESPETAR_ALARMA && alarmaEnCurso) {
                    // La alarma manda. Se vuelve a mirar en un rato, cuando ya haya sonado.
                    handler.postDelayed(this, 15_000L)
                    return
                }
                // Primer arranque de una satelite recien instalada: si no hay nada guardado y el
                // lanzador no contesta, se reintenta un par de veces antes de bloquear.
                val sinCache = GuardCache.load(ctx) == null
                if (GuardPolicy.reintentarAntesDeBloquear(
                        hayCache = !sinCache,
                        inalcanzable = result.state == State.UNREACHABLE,
                        intentos = reintentosPrimerArranque)) {
                    reintentosPrimerArranque++
                    handler.postDelayed(this, ESPERA_REINTENTO_MS)
                    return
                }
                bloquear(ctx, result)
                return
            }
            reintentosPrimerArranque = 0
            // Con la prueba corriendo, la siguiente mirada cae justo en el momento en que se
            // acaba (como mucho un minuto despues), asi que el bloqueo sale en el acto.
            val espera = if (result.state == State.TRIAL || result.state == State.GRACE) {
                (result.remainingMs + 250L).coerceIn(1_000L, 60_000L)
            } else {
                60_000L
            }
            handler.postDelayed(this, espera)
        }
    }

    /**
     * Se llama una vez, desde el Application de la app satelite. A partir de ahi el guardia mira
     * solo: al abrir cada pantalla, al volver a ella, y cuando se cumple el plazo. No hay que
     * llamar a nada mas.
     */
    fun attach(application: Application) {
        if (vigilando) return
        vigilando = true
        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(activity: Activity) {
                    actividad = WeakReference(activity)
                    handler.removeCallbacks(vigilante)
                    handler.post(vigilante)
                }

                override fun onActivityPaused(activity: Activity) {
                    if (actividad?.get() === activity) {
                        actividad = null
                        handler.removeCallbacks(vigilante)
                    }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
                override fun onActivityStarted(activity: Activity) {}
                override fun onActivityStopped(activity: Activity) {}
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
                override fun onActivityDestroyed(activity: Activity) {}
            }
        )
    }

    /**
     * Bloquea de verdad: la pantalla de bloqueo encima y la pantalla de la app cerrada. Asi, al
     * cerrar el bloqueo, no se vuelve a la app bloqueada sino al inicio del telefono.
     */
    private fun bloquear(activity: Activity, result: Result) {
        handler.removeCallbacks(vigilante)
        ArgiLockActivity.open(activity, result.state, result.remainingMs, result.trialMinutes)
        runCatching { activity.finish() }
    }

    private fun ensureInit(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        androidId = runCatching {
            Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        certHash = certificateSha256(app, app.packageName).orEmpty()
        NativeGuard.nativeInit(androidId, certHash)
        initialized = true
    }

    /**
     * Texto corto del aviso de demo, o null si la app no esta en demo (licencia activa).
     * Es el que va en la franja: "DEMO · quedan 3 dias".
     */
    fun demoText(context: Context, result: Result): String? {
        val duracion = duracion(context, result) ?: return null
        return context.getString(R.string.argi_demo_strip, duracion)
    }

    /**
     * El texto entero, el que se oye: dice que es una demo, cuanto queda y que el aviso
     * desaparece al activar la licencia.
     */
    fun demoLabel(context: Context, result: Result): String? {
        val duracion = duracion(context, result) ?: return null
        return context.getString(R.string.argi_demo_label, duracion)
    }

    private fun duracion(context: Context, result: Result): String? {
        if (result.state != State.TRIAL && result.state != State.GRACE) return null
        val partes = DemoTime.parts(result.remainingMs)
        return when (partes.unit) {
            DemoTime.Unit.DAYS -> context.resources.getQuantityString(
                R.plurals.argi_demo_days, partes.value.toInt(), partes.value.toInt())
            DemoTime.Unit.HOURS -> context.resources.getQuantityString(
                R.plurals.argi_demo_hours, partes.value.toInt(), partes.value.toInt())
            DemoTime.Unit.MINUTES -> context.resources.getQuantityString(
                R.plurals.argi_demo_minutes, partes.value.toInt(), partes.value.toInt())
        }
    }

    private var actividadAnunciada: WeakReference<Activity>? = null

    /**
     * Pinta o quita la franja, y la anuncia una vez por pantalla. Se llama en cada mirada del
     * guardian, asi que el tiempo que queda se refresca y no se queda congelado en pantalla.
     */
    private fun aplicarAvisoDemo(activity: Activity, result: Result) {
        if (!MOSTRAR_AVISO_DEMO) return
        // La alarma manda: mientras esta sonando no se pinta nada, y la pantalla que lo pide
        // tampoco.
        if (alarmaEnCurso || sinAvisoDemo[activity] == true) {
            ArgiDemoNotice.hide(activity)
            return
        }
        val corto = demoText(activity, result)
        val largo = demoLabel(activity, result)
        if (corto == null || largo == null) {
            ArgiDemoNotice.hide(activity)
            return
        }
        ArgiDemoNotice.show(activity, corto, largo)
        if (actividadAnunciada?.get() !== activity) {
            actividadAnunciada = WeakReference(activity)
            val vista = activity.window?.decorView ?: return
            vista.postDelayed({ vista.announceForAccessibility(largo) }, 500L)
        }
    }

    fun check(context: Context): Result {
        if (!NativeGuard.available) return Result(State.TAMPERED, 0L, 2880)
        ensureInit(context)
        val app = context.applicationContext

        val launcherHash = certificateSha256(app, LAUNCHER_PACKAGE)
            ?: return Result(State.LAUNCHER_MISSING, 0L, 2880)
        val own = certificateSha256(app, app.packageName)
        if (own == null || own != launcherHash) {
            return Result(State.LAUNCHER_MISMATCH, 0L, 2880)
        }

        val nonce = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val extras = Bundle().apply {
            putByteArray("nonce", nonce)
            putString("paquete", app.packageName)
        }
        val respuesta = runCatching {
            app.contentResolver.call(Uri.parse("content://$AUTORIDAD"), "estado", null, extras)
        }.getOrNull() ?: return whenUnreachable(app)

        val estado = respuesta.getInt("estado", STATUS_TAMPERED)
        val restante = respuesta.getLong("restanteMs", 0L)
        val prueba = respuesta.getByteArray("hmac") ?: return whenUnreachable(app)
        val minutos = respuesta.getInt("pruebaMinutos", 2880)

        val valida = NativeGuard.nativeVerify(nonce, app.packageName, estado, restante, prueba)
        if (!valida) return Result(State.TAMPERED, 0L, minutos)

        val state = when (estado) {
            STATUS_ACTIVE -> State.ACTIVE
            STATUS_TRIAL -> State.TRIAL
            STATUS_EXPIRED -> State.EXPIRED
            STATUS_GRACE -> State.GRACE
            STATUS_NO_CODE -> State.NO_CODE
            STATUS_NOT_CONFIGURED -> State.NOT_CONFIGURED
            else -> State.TAMPERED
        }
        GuardCache.save(app, estado, restante, System.currentTimeMillis())
        return Result(state, restante, minutos)
    }

    /**
     * El lanzador no respondio. Se mira lo ultimo que dijo, con las reglas de [GuardPolicy]: si lo
     * ultimo fue que habia derecho y hace poco, se aguanta; en cualquier otro caso, se bloquea.
     */
    private fun whenUnreachable(context: Context): Result {
        val cache = GuardCache.load(context)
        val ahora = System.currentTimeMillis()
        if (cache == null || GuardPolicy.onUnreachable(cache, ahora) != GuardPolicy.Verdict.ALLOWED) {
            return Result(State.UNREACHABLE, 0L, 2880)
        }
        val state = if (cache.status == STATUS_ACTIVE) State.ACTIVE else State.TRIAL
        return Result(state, GuardPolicy.remaining(cache, ahora), 2880)
    }

    /**
     * Comprueba y, si no hay derecho a usar la app, abre la pantalla de bloqueo.
     * Devuelve true si se puede seguir.
     *
     * Para una pantalla suelta. Lo normal es llamar a [attach] una vez en el Application y no
     * acordarse mas.
     */
    fun require(context: Context): Boolean {
        val result = check(context)
        if (result.allowed) return true
        if (RESPETAR_ALARMA && alarmaEnCurso) return true
        ArgiLockActivity.open(context, result.state, result.remainingMs, result.trialMinutes)
        return false
    }

    /** Direccion de descarga de Argi Launcher, o vacia si esta version no la trae. */
    fun downloadUrl(): String = BuildConfig.ARGI_DOWNLOAD_URL.trim()

    /** Abre el navegador en la pagina de descarga del lanzador. La app no se conecta a nada. */
    fun openDownload(context: Context) {
        val url = downloadUrl()
        if (url.isEmpty()) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun certificateSha256(context: Context, packageName: String): String? {
        val signatures = try {
            if (Build.VERSION.SDK_INT >= 28) {
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signing = info.signingInfo ?: return null
                if (signing.hasMultipleSigners()) signing.apkContentsSigners
                else signing.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                    .signatures
            }
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        } ?: return null

        val signature = signatures.firstOrNull() ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
        val out = StringBuilder(64)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            out.append("0123456789ABCDEF"[value shr 4])
            out.append("0123456789ABCDEF"[value and 0x0F])
        }
        return out.toString()
    }

    /** Lanza Argi Launcher en su pantalla de licencia. */
    fun openLauncher(context: Context) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            setClassName(LAUNCHER_PACKAGE, "$LAUNCHER_PACKAGE.LicenseActivity")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
