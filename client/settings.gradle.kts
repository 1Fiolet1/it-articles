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

rootProject.name = "it-articles-client"
include(":shared")
if (!providers.gradleProperty("iosOnly").getOrElse("false").toBoolean()) {
    include(":androidApp")
}
