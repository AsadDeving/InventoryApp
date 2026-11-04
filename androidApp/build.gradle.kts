import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_11 }
}

android {
    namespace = "uz.ttpu.inventar.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "uz.ttpu.inventar"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
        // FT-4.2: QR labels link to this domain; codes for any other domain are rejected.
        // TODO(deploy): confirm with the backend developer (same placeholder as the release API URL).
        buildConfigField("String", "QR_DOMAINS", "\"inventar.ttpu.uz\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug {
            // Prism mock (tools/mock-api) on the laptop. Default 10.0.2.2 = the host as seen from the emulator.
            // Real phone over USB: `adb reverse tcp:4010 tcp:4010` and build with -PapiBaseUrl=http://localhost:4010/
            val debugApiUrl = providers.gradleProperty("apiBaseUrl").getOrElse("http://10.0.2.2:4010/")
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
        }
        release {
            // TODO(deploy): confirm the production domain with the backend developer.
            buildConfigField("String", "API_BASE_URL", "\"https://inventar.ttpu.uz/\"")
            // R8: smaller APK for cheap phones (TZ §14.2) and harder to reverse-engineer.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    // K2.1 camera scanning: CameraX + bundled ML Kit model (works without Google Play services).
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.camera.mlkit.vision)
    implementation(libs.mlkit.barcode.scanning)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.napier)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
}
