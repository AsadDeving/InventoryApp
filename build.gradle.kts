plugins {
    // Declared once here so every module shares one classloader for these plugins.
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.skie) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.kover) apply false
}
