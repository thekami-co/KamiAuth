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

rootProject.name = "KamiAuth"

include(":app")
include(":core:crypto")
include(":otp")
include(":auth")
include(":auth")
include(":backup")
include(":storage")
