plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "de.ranger.alltube"
    compileSdk = 36
    // android.util.Log in JVM-Tests: ohne dies wirft jeder Log-Aufruf im Fehlerpfad
    testOptions.unitTests.isReturnDefaultValues = true

    defaultConfig {
        applicationId = "de.ranger.alltube"
        minSdk = 26
        targetSdk = 36
        versionCode = 20000
        versionName = "2.0.0-m0"
        missingDimensionStrategy("default", "ststable")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes { debug { ndk { abiFilters += listOf("arm64-v8a", "x86_64") } } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":youtubeapi"))
    implementation(project(":mediaserviceinterfaces"))
    implementation(project(":sharedutils"))
    implementation(project(":sabr"))
    implementation(libs.coroutines.android)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.datasource)
    implementation(libs.rxjava2) // Rückgabetyp der MediaServiceCore-Schnittstellen

    implementation("com.squareup.retrofit2:retrofit:2.5.0") // Rückgabetyp der Suche, Fassung wie in SharedModules

    testImplementation(libs.junit)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.ext.junit)
}
