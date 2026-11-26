import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localOrchProps = Properties().apply {
    val propsFile = rootProject.file("orchestrator.local.properties")
    if (propsFile.isFile) {
        propsFile.inputStream().use { load(it) }
    }
}

fun escapeBuildConfig(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.example.orchestrator"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.orchestrator"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "DEFAULT_API_TOKEN",
            escapeBuildConfig(localOrchProps.getProperty("ORCH_API_TOKEN", "")),
        )
        buildConfigField(
            "String",
            "DEFAULT_LAN_URL",
            escapeBuildConfig(localOrchProps.getProperty("ORCH_LAN_URL", "http://192.168.1.100:8787")),
        )
        buildConfigField(
            "String",
            "DEFAULT_TAILSCALE_URL",
            escapeBuildConfig(localOrchProps.getProperty("ORCH_TAILSCALE_URL", "")),
        )
        buildConfigField(
            "String",
            "DEFAULT_FUNNEL_URL",
            escapeBuildConfig(localOrchProps.getProperty("ORCH_FUNNEL_URL", "")),
        )
        buildConfigField(
            "String",
            "DEFAULT_RELAY_URL",
            escapeBuildConfig(localOrchProps.getProperty("ORCH_RELAY_URL", "")),
        )
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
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
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}