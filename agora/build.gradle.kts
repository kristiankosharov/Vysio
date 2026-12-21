import java.util.Properties

// Agora's voice quickstart (Day 21), kept as Agora wrote it: its own module, its own package.
// Vysio's side (the phone bridge and the approval rules) stays in :app.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

// The voice server's address. In local.properties, never committed: the repo is public.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "com.androidengineers.agent_quickstart_android"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 28
        val server = localProperties.getProperty("QUICKSTART_SERVER_URL").orEmpty()
        buildConfigField("String", "QUICKSTART_SERVER_URL", "\"$server\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.agora.rtc)
    implementation(libs.agora.rtm)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}
