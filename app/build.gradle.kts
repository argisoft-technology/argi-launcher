plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val price = rootProject.extra["argiPrice"] as String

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
    namespace = "com.argisofttechnology.argilauncher"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.argisofttechnology.argilauncher"
        minSdk = 23
        targetSdk = 36
        versionCode = 9
        versionName = "1.7.1"
        buildConfigField("String", "ARGI_PRICE_TEXT", lit(price))
        buildConfigField("int", "ARGI_TRIAL_MINUTES", "$trialMinutes")
        ndk {
            // Se fija aqui tambien para que el APK no arrastre otras arquitecturas que no
            // tengan sus .so y se rompa la instalacion en telefonos de 32 bits.
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    buildTypes {
        release {
            // Sin ofuscar: el codigo nativo ya va compilado y sin simbolos, y R8 sobre JNI y el
            // proveedor solo anade formas de romper algo que aqui no se puede probar en un telefono.
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "900m"
            it.jvmArgs("-XX:MaxMetaspaceSize=400m")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Los nombres de los contactos llevan acentos: sin esto, javac los lee mal.
        encoding = "UTF-8"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":argi-security"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
