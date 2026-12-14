plugins {
    `java-library`
    `maven-publish`
}

group = "dev.mjbase"
version = providers.gradleProperty("mjUiVersion").get()

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    withSourcesJar()
}

publishing {
    publications {
        register<MavenPublication>("release") {
            from(components["java"])
        }
    }
    repositories {
        maven {
            name = "localBuild"
            url = rootProject.layout.buildDirectory.dir("repository").get().asFile.toURI()
        }
        maven {
            name = "githubPackages"
            url = uri("https://maven.pkg.github.com/MJSasha/mj-base")
            credentials {
                username = providers.environmentVariable("GITHUB_ACTOR").orNull
                password = providers.environmentVariable("GITHUB_TOKEN").orNull
            }
        }
    }
}
