package com.argisofttechnology.argisecurity

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * La cara que ve la app. Aqui no hay reglas: se pregunta al nucleo nativo y se traduce el
 * resultado a algo que la pantalla pueda explicar.
 */
object LicenseManager {

    const val STATUS_TRIAL = 0
    const val STATUS_ACTIVE = 1
    const val STATUS_EXPIRED = 2
    const val STATUS_TAMPERED = 3
    const val STATUS_NOT_CONFIGURED = 4
    const val STATUS_INVALID_CODE = 5
    const val STATUS_WRONG_DEVICE = 6
    const val STATUS_CODE_EXPIRED = 7

    /** Sin codigo de prueba: no hay prueba hasta que el cliente pegue el que le manda el dueno. */
    const val STATUS_NO_CODE = 9

    /** Margen de los primeros minutos: la app se puede usar, pero el reloj ya corre. */
    const val STATUS_GRACE = 10

    enum class State {
        /** Dentro del periodo de prueba. */
        TRIAL,

        /** Licencia valida. */
        ACTIVE,

        /** Margen de los primeros minutos. Se puede usar, y queda menos. */
        GRACE,

        /** Sin codigo de prueba todavia y sin margen: hay que pedirlo para seguir. */
        NO_CODE,

        /** La prueba termino y no hay licencia. */
        EXPIRED,

        /** El registro guardado no es autentico: alguien lo toco. */
        TAMPERED,

        /** La app no esta firmada con el certificado de la suite. */
        SIGNATURE_MISMATCH,

        /** Esta compilacion no tiene llave publica: no se puede activar. */
        NOT_CONFIGURED,

        /** La libreria nativa no se pudo cargar: no se puede comprobar nada. */
        UNAVAILABLE
    }

    data class Status(
        val state: State,
        val remainingMs: Long,
        val expiresWallMs: Long,
        val requestCode: String,
        val trialMinutes: Int,
        /** Hay llave publica en esta compilacion: se puede activar. */
        val configured: Boolean = true
    ) {
        val isActive: Boolean get() = state == State.ACTIVE
        val blocks: Boolean get() = state == State.NO_CODE || state == State.EXPIRED ||
            state == State.TAMPERED || state == State.SIGNATURE_MISMATCH ||
            state == State.UNAVAILABLE

        /**
         * Si hay que quitar de en medio el inicio entero. Es casi lo mismo que [blocks], pero la
         * libreria que no carga no lo quita: si un dia una arquitectura se queda fuera del APK, es
         * preferible que el telefono siga teniendo inicio y que la pantalla lo explique, a dejar al
         * cliente con un telefono sin nada. Lo demas si bloquea.
         */
        val blocksHome: Boolean get() = blocks && state != State.UNAVAILABLE
    }

    enum class Activation { OK, EMPTY, INVALID, WRONG_DEVICE, CODE_EXPIRED, NOT_CONFIGURED }

    /** Minutos de margen desde que el lanzador queda utilizable. */
    const val GRACE_MINUTES = 10

    /** Lo que puede pasar al pegar un codigo de prueba. */
    enum class TrialActivation { OK, EMPTY, INVALID, WRONG_DEVICE, CODE_EXPIRED, ALREADY, NOT_CONFIGURED }

    private var androidId: String = ""
    private var certHash: String = ""
    private var initialized = false

    /** Duracion de la prueba en minutos. Es una constante de compilacion. */
    fun trialMinutes(): Int = BuildConfig.ARGI_TRIAL_MINUTES

    /**
     * Un contacto de activación por WhatsApp. El botón se lee entero: nombre, subtítulo y horario.
     * No vale con que el lector anuncie solo el número.
     */
    data class WhatsAppContact(
        val number: String,
        val name: String,
        val subtitle: String,
        val hours: String
    ) {
        /** Lo que se oye al llegar al botón, con las partes que existan. */
        val spoken: String
            get() = listOf(name, subtitle, hours).filter { it.isNotBlank() }.joinToString(", ")
    }

    /** Contactos configurados: ninguno, uno o dos. Lo que no tenga número no existe. */
    fun whatsappContacts(): List<WhatsAppContact> = listOfNotNull(
        contact(
            BuildConfig.ARGI_WA1_NUMBER, BuildConfig.ARGI_WA1_NAME,
            BuildConfig.ARGI_WA1_SUBTITLE, BuildConfig.ARGI_WA1_HOURS
        ),
        contact(
            BuildConfig.ARGI_WA2_NUMBER, BuildConfig.ARGI_WA2_NAME,
            BuildConfig.ARGI_WA2_SUBTITLE, BuildConfig.ARGI_WA2_HOURS
        )
    )

    private fun contact(number: String, name: String, subtitle: String, hours: String):
        WhatsAppContact? {
        val limpio = number.filter { it.isDigit() }
        if (limpio.isEmpty()) return null
        return WhatsAppContact(limpio, name.trim(), subtitle.trim(), hours.trim())
    }

    /** Texto del precio, tal cual se lee. Vacio si no hay precio configurado. */
    fun priceText(): String = BuildConfig.ARGI_PRICE_TEXT.trim()

    /**
     * El numero partido en grupos de tres, para que el lector de pantalla no lo lea como un
     * numero enorme sino como grupos de digitos. El numero de verdad, el que se marca, no cambia.
     */
    fun spellNumber(number: String): String {
        val digits = number.filter { it.isDigit() }
        if (digits.length < 6) return number
        val out = StringBuilder()
        var i = 0
        while (i < digits.length) {
            if (i > 0) out.append(' ')
            out.append(digits, i, minOf(i + 3, digits.length))
            i += 3
        }
        return out.toString()
    }

    private fun ensureInit(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        androidId = runCatching {
            Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        certHash = SignatureCheck.certificateSha256(app, app.packageName)
            ?: SignatureCheck.configuredFingerprint()
        NativeCore.nativeInit(androidId, certHash)
        initialized = true
    }

    /** Codigo de solicitud de este telefono, en la forma "A4F9-21B8". */
    @Synchronized
    fun requestCode(context: Context): String {
        if (!NativeCore.available) return ""
        ensureInit(context)
        return NativeCore.nativeRequestCode(androidId)
    }

    @Synchronized
    fun status(context: Context): Status {
        val minutes = trialMinutes()
        if (!NativeCore.available) {
            return Status(State.UNAVAILABLE, 0L, 0L, "", minutes)
        }
        ensureInit(context)
        val app = context.applicationContext
        val code = NativeCore.nativeRequestCode(androidId)

        if (SignatureCheck.check(app) == SignatureCheck.Result.MISMATCH) {
            return Status(State.SIGNATURE_MISMATCH, 0L, 0L, code, minutes)
        }
        // La prueba corre igual aunque no haya llave publica: son dos cosas distintas. Sin llave
        // solo no se puede activar, y la pantalla lo dice.
        val configured = NativeCore.nativeConfigured()
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()

        val license = if (configured) LicenseStore.readLicense(app) else null
        if (license != null) {
            val info = NativeCore.nativeLicenseInfo(license, code, wall)
            if (info[0] == STATUS_ACTIVE.toLong()) {
                return Status(State.ACTIVE, 0L, info[1], code, minutes, configured)
            }
        }

        val record = LicenseStore.readTrial(app)
        if (record == null) {
            // Antes de pedir nada, el margen de los primeros minutos. Corre desde que el lanzador
            // queda configurado, no desde que se instala.
            val margen = margen(app, wall, elapsed)
            if (margen != null) return margen
            // Sin codigo de prueba no corre el reloj. La pantalla pide el codigo y el mensaje de
            // WhatsApp va ya escrito con el codigo de solicitud dentro.
            return Status(State.NO_CODE, 0L, 0L, code, minutes, configured)
        }
        val stepped = NativeCore.nativeStepTrial(record, wall, elapsed)
        if (stepped.isEmpty()) {
            return Status(State.TAMPERED, 0L, 0L, code, minutes, configured)
        }
        LicenseStore.writeTrial(app, stepped)
        val info = NativeCore.nativeTrialInfo(stepped)
        val state = if (info[0] == STATUS_TRIAL.toLong()) State.TRIAL else State.EXPIRED
        return Status(state, info[1], 0L, code, minutes, configured)
    }

    @Synchronized
    fun activate(context: Context, rawCode: String): Activation {
        if (!NativeCore.available) return Activation.NOT_CONFIGURED
        ensureInit(context)
        val app = context.applicationContext
        val code = NativeCore.nativeRequestCode(androidId)
        val normalized = LicenseCode.normalize(rawCode)
        if (normalized.isEmpty()) return Activation.EMPTY
        if (!NativeCore.nativeConfigured()) return Activation.NOT_CONFIGURED

        val wall = System.currentTimeMillis()
        val record = NativeCore.nativeActivate(normalized, code, wall)
        if (record.isNotEmpty()) {
            LicenseStore.writeLicense(app, record)
            return Activation.OK
        }
        return when (NativeCore.nativeActivateError(normalized, code, wall)) {
            STATUS_WRONG_DEVICE -> Activation.WRONG_DEVICE
            STATUS_CODE_EXPIRED -> Activation.CODE_EXPIRED
            STATUS_NOT_CONFIGURED -> Activation.NOT_CONFIGURED
            else -> Activation.INVALID
        }
    }

    /**
     * Abre el margen de los primeros minutos si no estaba abierto. Se llama cuando termina la
     * configuracion inicial, que es cuando el lanzador queda utilizable de verdad.
     */
    @Synchronized
    fun startGrace(context: Context) {
        if (!NativeCore.available) return
        ensureInit(context)
        val app = context.applicationContext
        if (LicenseStore.hasGrace(app)) return
        if (LicenseStore.readTrial(app) != null) return
        // Con licencia no hace falta margen, y abrirlo no debe tocar nada de lo que ya hay.
        if (LicenseStore.readLicense(app) != null) return
        val cap = trialMinutes().toLong() * 60_000L
        val concedido = GRACE_MINUTES * 60_000L
        val wall = System.currentTimeMillis()
        val record = NativeCore.nativeStartTrialWindow(
            wall - (cap - concedido), wall, SystemClock.elapsedRealtime()
        )
        if (record.isNotEmpty()) LicenseStore.writeGrace(app, record)
    }

    /** El estado del margen, o null si no hay margen abierto o ya se acabo. */
    private fun margen(app: Context, wall: Long, elapsed: Long): Status? {
        val guardado = LicenseStore.readGrace(app) ?: return null
        val paso = NativeCore.nativeStepTrial(guardado, wall, elapsed)
        if (paso.isEmpty()) return null
        LicenseStore.writeGrace(app, paso)
        val info = NativeCore.nativeTrialInfo(paso)
        if (info[0] != STATUS_TRIAL.toLong() || info[1] <= 0L) return null
        return Status(State.GRACE, info[1], 0L, NativeCore.nativeRequestCode(androidId), trialMinutes())
    }

    /**
     * Pega un codigo de prueba: comprueba la firma, el telefono y la fecha de emision, y abre la
     * prueba con la ventana que concede el codigo. La duracion la decide quien lo emite, no esta
     * compilacion.
     */
    @Synchronized
    fun activateTrial(context: Context, rawCode: String): TrialActivation {
        if (!NativeCore.available) return TrialActivation.NOT_CONFIGURED
        ensureInit(context)
        val app = context.applicationContext
        val normalized = LicenseCode.normalize(rawCode)
        if (normalized.isEmpty()) return TrialActivation.EMPTY
        if (!NativeCore.nativeConfigured()) return TrialActivation.NOT_CONFIGURED
        if (LicenseStore.readTrial(app) != null) return TrialActivation.ALREADY

        val code = NativeCore.nativeRequestCode(androidId)
        val wall = System.currentTimeMillis()
        val info = NativeCore.nativeVerifyTrialCode(normalized, code, wall)
        val status = info[0].toInt()
        if (status == STATUS_WRONG_DEVICE) return TrialActivation.WRONG_DEVICE
        if (status == STATUS_CODE_EXPIRED) return TrialActivation.CODE_EXPIRED
        if (status == STATUS_NOT_CONFIGURED) return TrialActivation.NOT_CONFIGURED
        if (status != STATUS_TRIAL) return TrialActivation.INVALID

        // La ventana concedida se abre desplazando el inicio: asi el registro de siempre sirve y
        // lo que queda es exactamente lo que concedio el codigo.
        val cap = trialMinutes().toLong() * 60_000L
        val granted = if (info[1] in 1..cap) info[1] else cap
        val firstWall = wall - (cap - granted)
        val record = NativeCore.nativeStartTrialWindow(firstWall, wall, SystemClock.elapsedRealtime())
        if (record.isEmpty()) return TrialActivation.INVALID
        LicenseStore.writeTrial(app, record)
        return TrialActivation.OK
    }

    /** Prueba HMAC que se entrega a una app satelite. Solo la usan el proveedor y las satelite. */
    @Synchronized
    internal fun guardProof(context: Context, nonce: ByteArray, callerPackage: String,
                            status: Int, remainingMs: Long): ByteArray {
        ensureInit(context)
        return NativeCore.nativeGuardProof(nonce, callerPackage, status, remainingMs)
    }
}
