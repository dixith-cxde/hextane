import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.hextane.app"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "dev.hextane.app"
        minSdk = 26
        targetSdk = 36
        // CI passes these from the release tag and run number; local builds use the defaults.
        versionCode = System.getenv("HEXTANE_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("HEXTANE_VERSION_NAME") ?: "0.1.0"
    }

    // Release signing. Locally it comes from keystore.properties (created by
    // scripts/setup-signing.sh, gitignored); in CI from environment variables the
    // workflow fills from repository secrets. Nothing secret is stored in the repo.
    val signingProps = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    fun signingValue(prop: String, env: String): String? =
        signingProps.getProperty(prop)?.takeIf { it.isNotBlank() } ?: System.getenv(env)

    val releaseKeystore = signingValue("storeFile", "HEXTANE_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = signingValue("storePassword", "HEXTANE_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "HEXTANE_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "HEXTANE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // android.os.Build fields read as defaults (SUPPORTED_ABIS is set in the tests).
        unitTests.isReturnDefaultValues = true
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
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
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
    implementation(libs.androidx.work)
    implementation(libs.google.material)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json) // the real org.json; Android's is a stub in unit tests
}
