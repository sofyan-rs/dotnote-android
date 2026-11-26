pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Only for AndroidMath (LaTeX rendering), which is published on JitPack alone.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.gregcockroft") }
        }
    }
}

rootProject.name = "dotnote"
include(":core", ":app")
