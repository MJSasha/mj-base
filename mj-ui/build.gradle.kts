plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

group = "dev.mjbase"
version = providers.gradleProperty("mjUiVersion").get()

android {
    namespace = "dev.mjbase.ui"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    publishing { singleVariant("release") { withSourcesJar() } }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":mj-foundation"))
    api(platform("androidx.compose:compose-bom:${libs.versions.compose.get()}"))
    api("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:${libs.versions.activity.get()}")
    implementation("androidx.annotation:annotation-experimental:1.5.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "mj-ui"
            pom {
                name.set("MJ UI")
                description.set("Shared Kotlin and Compose components for the MJ Android apps")
                url.set("https://github.com/MJSasha/mj-base")
            }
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

afterEvaluate {
    publishing.publications.named<MavenPublication>("release") {
        from(components["release"])
    }
}
