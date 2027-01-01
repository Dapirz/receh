import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Sandi dan lokasi kunci rilis ada di kunci/kunci.properties (tidak ikut git). Tanpa kunci yang sama, versi baru tidak bisa
// dipasang di atas versi lama tanpa menghapus datanya.
val kunci = Properties().apply {
    val f = rootProject.file("kunci/kunci.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "id.receh.app"
    compileSdk = 37
    defaultConfig {
        applicationId = "id.receh.app"
        minSdk = 31
        targetSdk = 37
        versionCode = 36
        versionName = "0.10.14"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        if (kunci.isNotEmpty()) create("rilis") {
            storeFile = rootProject.file(kunci.getProperty("berkas") ?: "kunci/receh.p12")
            storeType = "PKCS12"
            storePassword = kunci.getProperty("sandi")
            keyAlias = "receh"
            keyPassword = kunci.getProperty("sandi")
        }
    }
    buildTypes {
        // ID berbeda supaya uji coba tidak pernah menyentuh data aplikasi yang asli
        debug { applicationIdSuffix = ".uji" }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("rilis")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":backdrop"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext)
}
