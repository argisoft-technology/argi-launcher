plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
}

// Lee argi-license.properties y deja las constantes y el encabezado C++ de la licencia.
apply(from = "argi-config.gradle.kts")
