plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

val signatureSha = rootProject.extra["argiSignature"] as String
val signatureShaDebug = rootProject.extra["argiSignatureDebug"] as String
val price = rootProject.extra["argiPrice"] as String
val wa1Number = rootProject.extra["argiWa1Number"] as String
val wa1Name = rootProject.extra["argiWa1Name"] as String
val wa1Subtitle = rootProject.extra["argiWa1Subtitle"] as String
val wa1Hours = rootProject.extra["argiWa1Hours"] as String
val wa2Number = rootProject.extra["argiWa2Number"] as String
val wa2Name = rootProject.extra["argiWa2Name"] as String
val wa2Subtitle = rootProject.extra["argiWa2Subtitle"] as String
val wa2Hours = rootProject.extra["argiWa2Hours"] as String

// Los valores van dentro de una cadena de Java. Se escapan las comillas, las barras y los
// acentos: asi el texto sale igual en cualquier equipo, sin depender de la codificacion con la
// que javac lea el archivo generado.
fun lit(texto: String): String {
    val sb = StringBuilder("\"")
    for (c in texto) {
        when {
            c == '\\' -> sb.append("\\\\")
            c == '"' -> sb.append("\\\"")
            c.code > 126 -> sb.append(String.format("\\u%04x", c.code))
            else -> sb.append(c)
        }
    }
    return sb.append("\"").toString()
}
val trialMinutes = (rootProject.extra["argiTrialMinutes"] as String).toIntOrNull() ?: 2880

android {
    namespace = "com.argisofttechnology.argisecurity"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
        buildConfigField("String", "ARGI_SIGNATURE_SHA256", "\"$signatureSha\"")
        buildConfigField("String", "ARGI_SIGNATURE_SHA256_DEBUG", "\"$signatureShaDebug\"")
        buildConfigField("String", "ARGI_PRICE_TEXT", lit(price))
        buildConfigField("String", "ARGI_WA1_NUMBER", lit(wa1Number))
        buildConfigField("String", "ARGI_WA1_NAME", lit(wa1Name))
        buildConfigField("String", "ARGI_WA1_SUBTITLE", lit(wa1Subtitle))
        buildConfigField("String", "ARGI_WA1_HOURS", lit(wa1Hours))
        buildConfigField("String", "ARGI_WA2_NUMBER", lit(wa2Number))
        buildConfigField("String", "ARGI_WA2_NAME", lit(wa2Name))
        buildConfigField("String", "ARGI_WA2_SUBTITLE", lit(wa2Subtitle))
        buildConfigField("String", "ARGI_WA2_HOURS", lit(wa2Hours))
        buildConfigField("int", "ARGI_TRIAL_MINUTES", "$trialMinutes")

        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_static")
                cppFlags += listOf("-std=c++17", "-fno-exceptions", "-fno-rtti")
            }
        }
        ndk {
            // Las dos arquitecturas que Raul exige: telefonos de 32 y de 64 bits.
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Los nombres de los contactos llevan acentos: sin esto, javac los lee mal.
        encoding = "UTF-8"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
