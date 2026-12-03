import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_11 }
}

composeCompiler {
    // Avoids ProduceMappingFileTask config-cache serialization error in Kotlin 2.4.20 + Gradle 9.
    includeComposeMappingFile.set(false)
}

val useBackendApi = providers.gradleProperty("backendApi").map(String::toBooleanStrict).getOrElse(false)

android {
    namespace = "uz.ttpu.inventar.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "uz.ttpu.inventar"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // K7.2: CI passes -PversionCode=<run number> so every Play upload is higher than the last.
        versionCode = providers.gradleProperty("versionCode").getOrElse("1").toInt()
        versionName = providers.gradleProperty("versionName").getOrElse("0.1.0")
        // FT-4.2: QR labels link to this domain; codes for any other domain are rejected.
        // TODO(deploy): confirm with the backend developer (same placeholder as the release API URL).
        buildConfigField("String", "QR_DOMAINS", "\"inventar.ttpu.uz\"")
        buildConfigField("boolean", "USE_BACKEND_API", useBackendApi.toString())
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // K3.6 push (FCM). No google-services.json in the repo: the Firebase app is created in code from
        // these values (gradle.properties / CI secrets). Empty = push disabled, the app works without it.
        fun prop(name: String) = providers.gradleProperty(name).getOrElse("")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${prop("firebaseAppId")}\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"${prop("firebaseApiKey")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${prop("firebaseProjectId")}\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"${prop("firebaseSenderId")}\"")
    }
    // K7.2: release signing from Gradle properties / CI secrets (never in git). Without them the release
    // build stays unsigned (CI still checks that it builds and shrinks). Play App Signing holds the app key;
    // this is the *upload* key (docs/release.md).
    val releaseStore = providers.gradleProperty("releaseStoreFile").orNull
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = providers.gradleProperty("releaseStorePassword").get()
                keyAlias = providers.gradleProperty("releaseKeyAlias").get()
                keyPassword = providers.gradleProperty("releaseKeyPassword").get()
            }
        }
    }
    buildTypes {
        debug {
            // Prism mock (tools/mock-api) on the laptop. Default 10.0.2.2 = the host as seen from the emulator.
            // Real phone over USB: `adb reverse tcp:4010 tcp:4010` and build with -PapiBaseUrl=http://localhost:4010/
            val defaultPort = if (useBackendApi) 8080 else 4010
            val debugApiUrl = providers.gradleProperty("apiBaseUrl").getOrElse("http://10.0.2.2:$defaultPort/")
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
            buildConfigField("String", "CERT_PINS", "\"\"")
        }
        release {
            // TODO(deploy): confirm the production domain with the backend developer.
            buildConfigField("String", "API_BASE_URL", "\"https://inventar.ttpu.uz/\"")
            // K6.1: SPKI pins of the production certificate (current + backup), comma-separated,
            // from gradle.properties / CI secret `certPins`. Empty = no pinning (until the server cert exists).
            buildConfigField("String", "CERT_PINS", "\"${providers.gradleProperty("certPins").getOrElse("")}\"")
            // R8: smaller APK for cheap phones (TZ §14.2) and harder to reverse-engineer.
            if (releaseStore != null) signingConfig = signingConfigs.getByName("release")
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
    lint {
        // CLAUDE.md: `:androidApp:lintDebug` must stay at 0 issues.
        warningsAsErrors = true
    }
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    // K1.3 / FT-14.6: real biometric unlock prompt on Android devices.
    implementation(libs.androidx.biometric)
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
    // K4.3: background upload of the outbox when the app is closed.
    implementation(libs.androidx.work.runtime)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso.core)
}
