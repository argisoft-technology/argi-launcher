plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// El enlace de descarga del lanzador llega desde argi-config.gradle.kts cuando el proyecto lo aplica.
// Si este modulo se copia a otra app sin esa configuracion, la clave no existe: queda vacio y el
// boton de descarga no aparece. Nunca se inventa una direccion.
val downloadUrl: String =
    if (rootProject.extra.has("argiDownloadUrl")) rootProject.extra["argiDownloadUrl"] as String
    else ""

// El texto va dentro de una cadena de Java: se escapan comillas, barras y acentos.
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

android {
    namespace = "com.argisofttechnology.argisecurity.guard"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
        buildConfigField("String", "ARGI_DOWNLOAD_URL", lit(downloadUrl))
        externalNativeBuild {
            cmake {
                arguments += listOf("-DANDROID_STL=c++_static")
                cppFlags += listOf("-std=c++17", "-fno-exceptions", "-fno-rtti")
            }
        }
        ndk {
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
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
