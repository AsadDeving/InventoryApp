import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.kotlinSerialization)
    // Swift interop (plan): StateFlow -> AsyncSequence, sealed classes -> Swift enums. Runs only when linking iOS.
    alias(libs.plugins.skie)
    // K4.1 offline database (NFT-1.5, NFT-2.5): typed SQL for Android and iOS.
    alias(libs.plugins.sqldelight)
    // DoD: measure and verify >= 70% commonMain unit test coverage.
    alias(libs.plugins.kover)
}

kotlin {
    // iOS: the iOS developer consumes this as the "Shared" XCFramework (built on macOS CI).
    // Only register iOS targets on macOS (or with -PenableIos=true) so `./gradlew build` on Windows/Linux
    // skips iOS metadata downloads and avoids Kotlin's MetadataDependencyTransformationTask config-cache issue.
    val enableIos = System.getProperty("os.name").startsWith("Mac", ignoreCase = true) ||
        providers.gradleProperty("enableIos").map(String::toBoolean).getOrElse(false)
    if (enableIos) {
        // K1.1: include iosX64 alongside iosArm64 and iosSimulatorArm64 for Intel Mac simulators.
        val xcf = XCFramework("Shared")
        listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { iosTarget ->
            iosTarget.binaries.framework {
                baseName = "Shared"
                isStatic = true
                xcf.add(this)
            }
        }
    }

    android {
        namespace = "uz.ttpu.inventar.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget = JvmTarget.JVM_11 }
        withHostTest { }   // JVM unit tests for commonTest + androidHostTest
    }

    compilerOptions {
        // kotlin.uuid.Uuid for client UUIDs / device IDs (outbox idempotency keys).
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api(libs.lifecycle.viewmodel)
            api(libs.koin.core)
            api(libs.koin.core.viewmodel)
            implementation(libs.napier)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.json)
            implementation(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime) // dates in domain rules (permit expiry, session dates)
            implementation(libs.sqldelight.coroutines)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.sqldelight.android.driver)
            // K4.1 / K6.1: the database file is encrypted with SQLCipher; the key lives in the Keystore-backed SecureStore.
            implementation(libs.sqlcipher.android)
            implementation(libs.androidx.sqlite)
        }
        if (enableIos) {
            iosMain.dependencies {
                implementation(libs.ktor.client.darwin)
                implementation(libs.sqldelight.native.driver)
                implementation(libs.multiplatform.settings)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
            implementation(libs.koin.test)
            implementation(libs.ktor.client.mock)
        }
        getByName("androidHostTest").dependencies {
            // Real SQLite on the JVM so DB tests run the same SQL as the phone.
            implementation(libs.sqldelight.sqlite.driver)
        }
    }
}

sqldelight {
    databases {
        create("InventarDatabase") {
            packageName.set("uz.ttpu.inventar.data.local.db")
            // Schema history for upgrades (NFT-2.5: data must survive app updates, not only reboots).
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
            verifyMigrations.set(true)
        }
    }
}

kover {
    reports {
        filters {
            excludes {
                packages("uz.ttpu.inventar.data.local.db")
                classes(
                    "*AndroidDatabase*",
                    "*KeystoreSecureStore*",
                    "*Platform_androidKt*",
                    "*PlatformEngine_androidKt*",
                )
            }
        }
        verify {
            rule("Shared commonMain coverage >= 70% (Plan DoD)") {
                minBound(70)
            }
        }
    }
}

// K1.1 (Intel Mac iosX64): org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0 (and 2.9.6 pulled
// transitively by koin-core-viewmodel:4.2.2) does not publish an iosx64 variant, whereas Google's
// androidx.lifecycle:lifecycle-viewmodel:2.9.4 does. Substitute only on iosX64 configurations so Android,
// iosArm64, and iosSimulatorArm64 stay untouched.
configurations.configureEach {
    if (name.contains("iosX64", ignoreCase = true)) {
        resolutionStrategy.dependencySubstitution {
            substitute(module("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel"))
                .using(module("androidx.lifecycle:lifecycle-viewmodel:2.9.4"))
                .because("JetBrains lifecycle-viewmodel 2.11.0 / 2.9.6 lacks an iosx64 variant; androidx.lifecycle:lifecycle-viewmodel:2.9.4 publishes iosx64")
        }
    }
}
