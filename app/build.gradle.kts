plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.professorengineergit.tentako"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.professorengineergit.tentako"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"${providers.gradleProperty("tentako.githubClientId").getOrElse("")}\"")
    }

    flavorDimensions += "store"
    productFlavors {
        // fdroid stays free of proprietary libraries. Play-only additions go into the play flavor.
        create("fdroid") { dimension = "store" }
        create("play") { dimension = "store" }
    }

    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    dependenciesInfo {
        // Keeps the Google-encrypted dependency blob out of APKs (F-Droid).
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime)
    implementation(libs.browser)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.coil.svg)
    implementation(libs.markdown.m3)
    implementation(libs.markdown.coil)
    implementation(libs.compose.icons.core)
    // LaTeX math in Markdown, drawn offline without a WebView.
    implementation(libs.jlatexmath)
    implementation(libs.serialization.json)
    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    testImplementation(libs.junit)
}
