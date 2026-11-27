import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.room")
}

room {
    schemaDirectory("$projectDir/schemas")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val hasReleaseSigning = keystorePropertiesFile.isFile

android {
    namespace = "com.ritikqrscanner.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ritikqrscanner.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 10
        versionName = "1.4.0"

        for (key in listOf("firebase_app_id", "firebase_project_id", "firebase_api_key", "google_web_client_id")) {
            val value = providers.gradleProperty("qrious_$key").orElse("").get()
            require(value.matches(Regex("[A-Za-z0-9_.:-]*"))) { "Invalid value for qrious_$key" }
            resValue("string", "qrious_$key", if (value.isEmpty()) "\"\"" else value)
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                val keystoreProperties = Properties()
                FileInputStream(keystorePropertiesFile).use { input ->
                    keystoreProperties.load(input)
                }
                val uploadKey = file(keystoreProperties.getProperty("storeFile"))
                val fingerprint = MessageDigest.getInstance("SHA-256").digest(uploadKey.readBytes())
                    .joinToString("") { "%02x".format(it) }
                require(fingerprint != "4c87907cec49093bd0747e64eca89d44b39e38f21c7f4620c69fb52ed1e5ef8e") {
                    "This keystore was exposed in Git history. Configure a new upload key."
                }
                storeFile = uploadKey
                fun signingPassword(name: String): String =
                    keystoreProperties.getProperty("${name}File")?.let { file(it).readText().trimEnd() }
                        ?: keystoreProperties.getProperty(name)
                        ?: error("Configure $name or ${name}File in keystore.properties")
                storePassword = signingPassword("storePassword")
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = signingPassword("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
    lint {
        lintConfig = file("lint.xml")
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
    }
    testOptions {
        animationsDisabled = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("com.google.firebase:firebase-auth:24.0.1")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // ZXing for QR Code scanning and generation
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.01.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test:core-ktx:1.5.0")
    androidTestImplementation("androidx.test:runner:1.5.2")
    androidTestImplementation("androidx.test:rules:1.5.0")
    androidTestImplementation("androidx.arch.core:core-testing:2.2.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // Room
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    androidTestImplementation("androidx.room:room-testing:2.8.5")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.0.0")

}
