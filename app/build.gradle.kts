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

android {
    namespace = "com.argisofttechnology.argilauncher"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.argisofttechnology.argilauncher"
        minSdk = 23
        targetSdk = 36
        versionCode = 8
        versionName = "1.7"

        buildConfigField("String", "ARGI_PRICE_TEXT", lit(price))
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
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
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation(project(":argi-security"))

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
