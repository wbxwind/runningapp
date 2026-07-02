pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        maven { url = uri("https://maven.google.com") }
        mavenCentral()
        // JetBrains androidx forks (lifecycle-viewmodel-compose KMP, navigation-compose KMP, etc.)
        maven { url = uri("https://maven.pkg.jetbrains.space/public/p/compose/dev") }

        // Node.js binaries — required by Kotlin/Wasm JS target (Ivy layout, not Maven)
        ivy {
            name = "Node.js"
            url  = uri("https://nodejs.org/dist")
            patternLayout {
                artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]")
            }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }

        // Yarn binaries — required by Kotlin/Wasm JS target
        ivy {
            name = "Yarn"
            url  = uri("https://github.com/yarnpkg/yarn/releases/download")
            patternLayout {
                artifact("v[revision]/[artifact](-v[revision]).[ext]")
            }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }
    }
}

rootProject.name = "RunningApp"
include(":app")          // original Android-only PoC — kept for reference
include(":composeApp")   // new KMP module
