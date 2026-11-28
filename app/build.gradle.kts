import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Supabase connection for "Get legal advice", from the git-ignored local.properties:
//   SUPABASE_URL=https://<project>.supabase.co
//   SUPABASE_PUBLISHABLE_KEY=sb_publishable_...   (publishable key only, never a secret key)
// Missing values leave the feature in its offline prototype mode.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localProp(name: String): String = (localProps.getProperty(name) ?: "").trim()
val supabaseKey = localProp("SUPABASE_PUBLISHABLE_KEY")
require(!supabaseKey.startsWith("sb_secret_")) { "local.properties: use the publishable key, never a secret key" }

android {
    namespace = "com.veila"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.veila"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.1"
        buildConfigField("String", "SUPABASE_URL", "\"${localProp("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$supabaseKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.osmdroid)
    implementation(libs.bcpkix)
    implementation(libs.bcprov)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
}
