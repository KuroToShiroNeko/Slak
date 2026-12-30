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

rootProject.name = "Slak"

include(
    ":app",
    ":core:ledger",
    ":core:split-graph",
    ":core:budget-engine",
    ":feature:capture",
    ":feature:trips",
)
