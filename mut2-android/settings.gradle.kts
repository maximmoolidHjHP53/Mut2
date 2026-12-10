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

rootProject.name = "mut2-android"

include(":app")
include(":core-ui")
include(":feature-feed")
include(":core-network")
include(":core-database")
include(":feature-auth")
include(":core-java-sys")
include(":feature-profile")
include(":feature-create")
