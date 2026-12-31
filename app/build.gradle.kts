import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Bildschirmfotos aller Ansichten (Paparazzi, ohne Gerät) nur auf Wunsch:
// ./gradlew recordPaparazziDebug -Pbilder  →  app/src/test/snapshots/images/
// Ohne -Pbilder wird Paparazzi gar nicht erst geladen (z. B. auf GitHub).
buildscript {
    if (project.hasProperty("bilder")) {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("app.cash.paparazzi:paparazzi-gradle-plugin:2.0.0-alpha05")
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val bilder = project.hasProperty("bilder")
if (bilder) apply(plugin = "app.cash.paparazzi")

// Signatur für Release-Builds: Datei keystore.properties im Projektordner (wird nicht eingecheckt).
// Fehlt sie, wird mit dem Debug-Schlüssel signiert.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "de.firstresponder.einsatzstatistik"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.firstresponder.einsatzstatistik"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "1.11.0"

        // Hier sucht die App nach neuen Versionen (GitHub-Releases mit angehängter APK).
        buildConfigField("String", "UPDATE_REPO", "\"superali99-tech/Einsatz-App\"")
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (keystorePropsFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }

    // Die Bildschirmfoto-Tests liegen getrennt und werden nur mit -Pbilder übersetzt.
    if (bilder) sourceSets.getByName("test").java.srcDir("src/testBilder/java")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
}
