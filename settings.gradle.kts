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
        if (providers.gradleProperty("usePublishedMjUi").isPresent) {
            maven {
                url = uri("build/repository")
                content { includeGroup("dev.mjbase") }
            }
        }
    }
}
rootProject.name = "MJ Base"
include(":mj-foundation", ":mj-ui", ":sample")
