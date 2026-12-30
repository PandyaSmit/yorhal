plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.pandyasmit.yorhal.qylak"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.pandyasmit.yorhal.qylak"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 10
        versionName = "1.1.5"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        resourceConfigurations += listOf("en")
    }

    val releaseStorePath = System.getenv("YORHAL_KEYSTORE_PATH")
    val releaseStorePassword = System.getenv("YORHAL_KEYSTORE_PASSWORD")
    val releaseKeyAlias = System.getenv("YORHAL_QYLAK_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("YORHAL_QYLAK_KEY_PASSWORD")
    val hasReleaseKey = !releaseStorePath.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseStorePath).exists()
    val requireReleaseSigning = System.getenv("REQUIRE_RELEASE_SIGNING").equals("true", ignoreCase = true)
    if (requireReleaseSigning && !hasReleaseKey) {
        val projectPath = project.path
        gradle.taskGraph.whenReady {
            val buildingThisRelease = allTasks.any {
                it.path.startsWith("$projectPath:") &&
                    (it.name == "assembleRelease" || it.name == "bundleRelease" || it.name == "validateSigningRelease")
            }
            if (buildingThisRelease) {
                error("REQUIRE_RELEASE_SIGNING=true but YORHAL Qylak release keystore env vars are missing or keystore file does not exist.")
            }
        }
    }

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Uses release keystore when env vars exist; falls back to debug signing for local dev sideloads only.
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/androidx/**/LICENSE.txt"
            excludes += "META-INF/*.version"
            // Unused BouncyCastle tables (Qylak uses Argon2id only).
            excludes += "org/bouncycastle/pqc/**"
            excludes += "org/bouncycastle/x509/**"
        }
    }
}

dependencies {
    implementation(project(":core:design"))
    implementation(project(":core:crypto"))
    implementation(project(":core:crypto-android"))
    implementation(project(":core:storage"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.org.json)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
