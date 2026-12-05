plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.nodus.app"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "dev.nodus.app"
        minSdk = 26
        targetSdk = 36
        // CI passes these from the release tag and run number; local builds use the defaults.
        versionCode = System.getenv("NODUS_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("NODUS_VERSION_NAME") ?: "0.1.0"
    }

    // Release signing comes only from environment variables (set by the GitHub Actions
    // workflow from repository secrets). Nothing secret is stored in the repo.
    val releaseKeystore = System.getenv("NODUS_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("NODUS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NODUS_KEY_ALIAS")
                keyPassword = System.getenv("NODUS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
