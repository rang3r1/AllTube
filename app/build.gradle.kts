import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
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
        versionCode = 20704
        versionName = "2.7.4"
        missingDimensionStrategy("default", "ststable")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Signatur aus einer Datei außerhalb des Repos (-PalltubeKeystore=<pfad> oder ~/.android/alltube-keystore.properties)
    val keystoreDatei = file(providers.gradleProperty("alltubeKeystore").orNull ?: "${System.getProperty("user.home")}/.android/alltube-keystore.properties")
    val geheim = if (keystoreDatei.exists()) Properties().apply { keystoreDatei.inputStream().use { load(it) } } else null
    val signatur = geheim?.let { g ->
        signingConfigs.create("alltube") {
            storeFile = file(g.getProperty("storeFile"))
            storePassword = g.getProperty("storePassword")
            keyAlias = g.getProperty("keyAlias")
            keyPassword = g.getProperty("keyPassword")
        }
    }
    buildTypes {
        debug { ndk { abiFilters += listOf("arm64-v8a", "x86_64") } }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signatur
            ndk { abiFilters += "arm64-v8a" }
        }
        // Release-Abbild für den Emulator: prüft R8. Eigenes Paket, damit die Anmeldung der Debug-App bleibt
        create("messung") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".messung"
            signingConfig = signingConfigs.getByName("debug")
            ndk { abiFilters.clear(); abiFilters += "x86_64" }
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
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":youtubeapi"))
    implementation(project(":mediaserviceinterfaces"))
    implementation(project(":sharedutils"))
    implementation(project(":sabr"))
    implementation(libs.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation(libs.ktor.client.android)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.exoplayer.hls) // Livestreams
    implementation(libs.media3.ui)
    implementation(libs.media3.datasource)
    implementation(libs.media3.session)
    implementation(libs.work.runtime)
    implementation(libs.rxjava2) // Rückgabetyp der MediaServiceCore-Schnittstellen

    implementation("com.squareup.retrofit2:retrofit:2.5.0") // Rückgabetyp der Suche, Fassung wie in SharedModules

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.mockwebserver)
    testImplementation("com.google.code.gson:gson:2.8.2") // liest Testantworten, Fassung wie in SharedModules
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.ext.junit)
}
