import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.aboutlibraries)
}

android {
    namespace = "org.kurodev.dotnote"
    compileSdk = 37

    defaultConfig {
        applicationId = "org.kurodev.dotnote"
        minSdk = 26
        targetSdk = 36
        versionCode = 13
        versionName = "1.6.4"

        // ARM only. AndroidMath's prebuilt x86_64 library has 4 KB pages, which Google Play
        // rejects (16 KB pages are required for 64-bit ABIs); its arm64 one is 64 KB-aligned.
        // x86 devices (some Chromebooks, PC emulators) still run the app through ARM translation.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // Release signing comes from keystore.properties (git-ignored, see CONTRIBUTION §2).
    // Without that file, release builds are unsigned.
    val keystoreFile = rootProject.file("keystore.properties")
    val releaseSigning =
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            signingConfigs.create("release") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        } else {
            null
        }

    // Where the app is shipped. Same applicationId for both, but installs can't update each other:
    // the APKs carry our key, while Google Play re-signs the .aab with its own (Play App Signing).
    // Switching means uninstalling, which loses the app's data.
    // - github: APKs on GitHub Releases; updates itself from them (REQUEST_INSTALL_PACKAGES) and
    //   links to Ko-fi. The default (first) flavor.
    // - play: the .aab for Google Play; updates through Play's in-app updates, no install
    //   permission, no outside payment link (Play policies). See org.kurodev.dotnote.distribution.Distribution in each flavor.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            isDefault = true
        }
        create("play") {
            dimension = "store"
        }
    }

    buildTypes {
        release {
            signingConfig = releaseSigning
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    // AndroidMath ships three math fonts; it draws with Latin Modern Math (its default), so the
    // other two (about 1 MB) stay out of the app. Latin Modern's license and readme stay in.
    androidResources {
        ignoreAssetsPatterns += listOf("xits-math.otf", "texgyretermes-math.otf", "README-TeX-Gyre-Termes-Math.txt")
    }

    buildFeatures {
        compose = true
        // BuildConfig.VERSION_NAME is shown under the credit on the Vaults tab.
        buildConfig = true
    }

    // One APK per CPU type (smaller downloads for GitHub releases), plus a universal APK that
    // runs everywhere. The Play Store uses the .aab instead, which splits by itself.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = true
        }
    }

    // GitHub releases: one APK per CPU type (smaller downloads), plus a universal APK. ARM only,
    // like ndk.abiFilters above. The Play Store uses the .aab instead, which splits by itself.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = true
        }
    }

    // The app has its own language picker (AppLocale), so every install needs all translations:
    // without this, Play would only deliver the phone's language from the .aab.
    bundle {
        language {
            enableSplit = false
        }
    }

    testOptions {
        // JVM unit tests run on JUnit 5 (Jupiter), like `:core`.
        unitTests.all { it.useJUnitPlatform() }
        // JVM unit tests: Android framework calls return defaults instead of throwing.
        unitTests.isReturnDefaultValues = true
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
    }
}

// The "Open source licenses" list (About): generated from the release dependencies into
// res/raw/aboutlibraries.json. What the POMs don't tell (AndroidMath's license, the FreeType and
// libc++ inside its native library, its math font) is added from app/aboutlibraries/.
aboutLibraries {
    collect {
        configPath = file("aboutlibraries")
        filterVariants.add("release")
        // BOMs only pin versions; they aren't code in the app.
        includePlatform = false
    }
    export {
        excludeFields.addAll("funding")
    }
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.commonmark)
    implementation(libs.commonmark.gfm.tables)
    implementation(libs.commonmark.gfm.strikethrough)
    implementation(libs.commonmark.task.list.items)
    implementation(libs.aboutlibraries.core)
    implementation(libs.androidmath) {
        // Its POM drags in the pre-AndroidX support library and test libraries, none of which its
        // code uses (they would clash with AndroidX). Its only real need, the Kotlin stdlib, is here already.
        isTransitive = false
    }

    // Only the Play build may ask Google Play for updates.
    "playImplementation"(libs.play.app.update)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.jgit) // spike screen creates a bare repo directly

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.launcher)
}
