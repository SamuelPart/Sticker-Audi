plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
}

android {
    namespace = "com.samuelpart.stickeraudi"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.samuelpart.stickeraudi"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.core)
    implementation(libs.activity)
    implementation(libs.ui)
    implementation(libs.foundation)
    implementation(libs.animation)
    implementation(libs.material)
    implementation(libs.navigation)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.hilt.runtime)
    implementation(libs.hilt.navigation)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.video)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.tasks)
    implementation(libs.segmentation)
    debugImplementation(libs.tooling)
    ksp(libs.hilt.compiler)
    ksp(libs.room.compiler)
}
