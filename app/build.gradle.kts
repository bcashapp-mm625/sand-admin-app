import java.util.Properties

val keysProps = Properties().also { p ->
    val f = rootProject.file("keys/signing.properties")
    if (f.exists()) f.inputStream().use { p.load(it) }
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.sandstore.admin"
    compileSdk = 34

    signingConfigs {
        create("rel") {
            if (keysProps.isNotEmpty()) {
                storeFile = rootProject.file("keys/" + keysProps.getProperty("storeFile"))
                storePassword = keysProps.getProperty("storePassword")
                keyAlias = keysProps.getProperty("alias")
                keyPassword = keysProps.getProperty("keyPassword")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    defaultConfig {
        applicationId = "com.sandstore.admin"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "API_BASE_URL", "\"https://sand-api-bcashapp-mm625.vercel.app\"")
        buildConfigField("String", "UPDATE_REPO", "\"bcashapp-mm625/sand-admin-app\"")
        resourceConfigurations += listOf("ar", "en")
    }

    buildTypes {
        release {
            signingConfig = if (keysProps.isNotEmpty()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug")
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false; checkReleaseBuilds = false }
    packaging { resources.excludes += setOf("META-INF/*.kotlin_module") }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.webkit:webkit:1.11.0")
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-messaging")
}
