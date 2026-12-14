plugins {
    alias(libs.plugins.android.library)
    `maven-publish`
}

group = "dev.mjbase"
version = providers.gradleProperty("mjUiVersion").get()

android {
    namespace = "dev.mjbase.foundation"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    publishing { singleVariant("release") { withSourcesJar() } }
}

publishing {
    publications {
        register<MavenPublication>("release")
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

afterEvaluate {
    publishing.publications.named<MavenPublication>("release") {
        from(components["release"])
    }
}
