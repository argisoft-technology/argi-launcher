// Configuracion de licencias de Argi App Suite.
//
// Se aplica desde build.gradle.kts de la raiz con:
//     apply(from = "argi-config.gradle.kts")
//
// Lee argi-license.properties y deja preparadas dos cosas: los valores que los modulos usan como
// constantes de compilacion, y el encabezado C++ argi-native/generated/argi_config.h que compilan
// las dos librerias nativas. Se genera al configurar el proyecto, antes de que se compile nada,
// para que el encabezado exista siempre que lo pida CMake.

import java.util.Properties

val argiLicenseProperties = Properties().apply {
    val archivo = file("argi-license.properties")
    // Se lee en UTF-8 a proposito: Properties.load(InputStream) usa ISO-8859-1 y romperia los
    // acentos de los nombres.
    if (archivo.exists()) archivo.reader(Charsets.UTF_8).use { load(it) }
}

fun argiValue(clave: String, porOmision: String): String =
    (argiLicenseProperties.getProperty(clave) ?: porOmision).trim()

val argiSignature: String = argiValue("argi.signature.sha256", "")
val argiSignatureDebug: String = argiValue("argi.signature.sha256.debug", "")
val argiPublicKey: String = argiValue("argi.license.publicKey", "")
val argiPepper: String = argiValue("argi.key.pepper", "ARGI-CAMBIAR")
val argiTrialMinutes: String = argiValue("argi.trial.minutes", "2880")
val argiPrice: String = argiValue("argi.price.text", "")
val argiDownloadUrl: String = argiValue("argi.launcher.downloadUrl", "")
val argiSuitePhoneUrl: String = argiValue("argi.suite.phone.url", "")
val argiSuiteSmsUrl: String = argiValue("argi.suite.sms.url", "")
val argiSuiteNotificationsUrl: String = argiValue("argi.suite.notifications.url", "")
val argiSuitePhonePackage: String = argiValue("argi.suite.phone.package", "")
val argiSuiteSmsPackage: String = argiValue("argi.suite.sms.package", "")
val argiSuiteNotificationsPackage: String = argiValue("argi.suite.notifications.package", "")
val argiWa1Number: String = argiValue("argi.whatsapp.1.number", "")
val argiWa1Name: String = argiValue("argi.whatsapp.1.name", "")
val argiWa1Subtitle: String = argiValue("argi.whatsapp.1.subtitle", "")
val argiWa1Hours: String = argiValue("argi.whatsapp.1.hours", "")
val argiWa2Number: String = argiValue("argi.whatsapp.2.number", "")
val argiWa2Name: String = argiValue("argi.whatsapp.2.name", "")
val argiWa2Subtitle: String = argiValue("argi.whatsapp.2.subtitle", "")
val argiWa2Hours: String = argiValue("argi.whatsapp.2.hours", "")

extra["argiSignature"] = argiSignature
extra["argiSignatureDebug"] = argiSignatureDebug
extra["argiPublicKey"] = argiPublicKey
extra["argiTrialMinutes"] = argiTrialMinutes
extra["argiPrice"] = argiPrice
extra["argiDownloadUrl"] = argiDownloadUrl
extra["argiSuitePhoneUrl"] = argiSuitePhoneUrl
extra["argiSuiteSmsUrl"] = argiSuiteSmsUrl
extra["argiSuiteNotificationsUrl"] = argiSuiteNotificationsUrl
extra["argiSuitePhonePackage"] = argiSuitePhonePackage
extra["argiSuiteSmsPackage"] = argiSuiteSmsPackage
extra["argiSuiteNotificationsPackage"] = argiSuiteNotificationsPackage
extra["argiWa1Number"] = argiWa1Number
extra["argiWa1Name"] = argiWa1Name
extra["argiWa1Subtitle"] = argiWa1Subtitle
extra["argiWa1Hours"] = argiWa1Hours
extra["argiWa2Number"] = argiWa2Number
extra["argiWa2Name"] = argiWa2Name
extra["argiWa2Subtitle"] = argiWa2Subtitle
extra["argiWa2Hours"] = argiWa2Hours

val argiHeader = file("argi-native/generated/argi_config.h")
argiHeader.parentFile.mkdirs()
argiHeader.writeText(
    """
    // Generado por argi-config.gradle.kts desde argi-license.properties. No editar a mano.
    #ifndef ARGI_CONFIG_H
    #define ARGI_CONFIG_H

    #define ARGI_PEPPER "${argiPepper.replace("\\", "\\\\").replace("\"", "\\\"")}"
    #define ARGI_PUBLIC_KEY_HEX "${argiPublicKey.replace("\\", "\\\\").replace("\"", "\\\"")}"
    #define ARGI_SIGNATURE_SHA256 "${argiSignature.replace("\\", "\\\\").replace("\"", "\\\"")}"
    #define ARGI_TRIAL_MINUTES ${argiTrialMinutes.toIntOrNull() ?: 2880}

    #endif  // ARGI_CONFIG_H
    """.trimIndent() + "\n"
)
