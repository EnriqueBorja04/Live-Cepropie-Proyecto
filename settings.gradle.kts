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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // AQUÍ ESTÁ EL REPOSITORIO PARA LA CÁMARA
        maven { url = uri("https://jitpack.io") }
    }
}

// Asegúrate de que este sea el nombre real de tu proyecto
rootProject.name = "pruebafinal"
include(":app")