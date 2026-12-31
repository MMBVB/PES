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
    }
}

rootProject.name = "PES"
include(":app")
include(":core:designsystem")
include(":feature:home")
include(":feature:settings")
include(":core:time")
include(":feature:chat")
include(":feature:profile")
include(":feature:life")
