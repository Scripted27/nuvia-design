pluginManagement {
    repositories {
        google()
        exclusiveContent {
            forRepository { gradlePluginPortal() }
            filter {
                includeGroup("org.jetbrains.kotlin.jvm")
                includeGroup("org.jetbrains.kotlin.plugin.compose")
            }
        }
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "nuvia-design-engine"
include(":engine-core", ":engine-ui", ":demo-android", ":demo-tv")
