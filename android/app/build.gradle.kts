plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // Chosen by Martin on 1 Jan 2027. Permanent from the first upload to Google Play.
    namespace = "uk.newbroman.phrasemaster"
    compileSdk = 36

    defaultConfig {
        applicationId = "uk.newbroman.phrasemaster"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The 14 Hollingham Apps languages; English (en-GB, res/resources.properties) is the master.
    // values-<lang> are written by tools/i18n.py from tools/i18n/strings.json.
    androidResources {
        generateLocaleConfig = true
        localeFilters += listOf("en", "bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pl", "pt-rBR", "vi", "b+zh+Hans")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // One fixed key for every test build, so that each installs over the last. CI writes it from the repository's
    // secrets; without it a debug build is signed with that machine's own debug key. It is not the Play upload key.
    val testKey = providers.environmentVariable("TEST_KEYSTORE_FILE").orNull?.takeIf { it.isNotBlank() }
    signingConfigs {
        if (testKey != null) create("testBuilds") {
            storeFile = file(testKey)
            storeType = "pkcs12"
            storePassword = providers.environmentVariable("TEST_KEYSTORE_PASSWORD").orNull
            keyAlias = "test"
            keyPassword = storePassword
        }
    }

    buildTypes {
        debug {
            if (testKey != null) signingConfig = signingConfigs.getByName("testBuilds")
            applicationIdSuffix = ".debug" // a side-loaded test build sits beside the Play build
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
        error += listOf("StringFormatInvalid", "StringFormatCount", "StringFormatMatches", "HardcodedText")
    }
}

dependencies {
    // the newest BOM whose libraries still compile against API 36 (2026.08 and later need compileSdk 37)
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.18.0")
    // Play Billing pulls in fragment 1.1.0, which Play reports as outdated: this lifts it
    implementation("androidx.fragment:fragment:1.9.2")
    implementation("com.android.billingclient:billing:8.3.0")
    testImplementation("junit:junit:4.13.2")
    // a real JSON parser for the unit tests (Android's stub returns nothing)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.06.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}
