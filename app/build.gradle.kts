import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    if (!file("google-services.json").readText().contains("\"com.taxipro.debug\"")) {
        tasks.configureEach {
            if (name == "processDebugGoogleServices") {
                enabled = false
            }
        }
    }
}

android {
    namespace = "com.taxipro"
    compileSdk = 35

    val mapsApiKey = providers.gradleProperty("MAPS_API_KEY")
        .orElse(providers.environmentVariable("MAPS_API_KEY"))
        .getOrElse(localProperties.getProperty("MAPS_API_KEY", ""))
    val geoapifyApiKey = providers.gradleProperty("GEOAPIFY_API_KEY")
        .orElse(providers.environmentVariable("GEOAPIFY_API_KEY"))
        .getOrElse(
            localProperties.getProperty(
                "GEOAPIFY_API_KEY",
                localProperties.getProperty("MAPS_API_KEY", ""),
            )
        )
    val admobAppId = providers.gradleProperty("ADMOB_APP_ID")
        .orElse(providers.environmentVariable("ADMOB_APP_ID"))
        .getOrElse(localProperties.getProperty("ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713"))

    defaultConfig {
        applicationId = "com.taxipro"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.2.0"
        manifestPlaceholders["appName"] = "TaxiPro"
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "GEOAPIFY_API_KEY", "\"$geoapifyApiKey\"")
        resValue("string", "admob_app_id", admobAppId)
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-test"
            manifestPlaceholders["appName"] = "TaxiPro Test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation(libs.androidx.profileinstaller)
    implementation("org.maplibre.gl:android-sdk:13.0.2")

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.location)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.kotlinx.coroutines.android)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("com.android.billingclient:billing-ktx:7.0.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-config")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
