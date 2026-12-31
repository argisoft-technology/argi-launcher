pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositories { google(); mavenCentral() }
}
rootProject.name = "LanzadorAccesible"
include(":app")
include(":argi-security")
include(":argi-guard")
