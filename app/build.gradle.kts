plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.unbothered"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.unbothered"
        minSdk = 29 // call-screening role (RoleManager) needs Android 10+
        targetSdk = 36
        versionCode = (System.getenv("UNBOTHERED_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("UNBOTHERED_VERSION_NAME") ?: "0.1.0"
    }

    signingConfigs {
        create("release") {
            // CI writes the keystore from a repository secret; local builds fall back to debug signing.
            val path = System.getenv("UNBOTHERED_KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("UNBOTHERED_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("UNBOTHERED_KEY_ALIAS")?.ifBlank { null } ?: "unbothered"
                keyPassword = System.getenv("UNBOTHERED_KEY_PASSWORD")?.ifBlank { null } ?: storePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (System.getenv("UNBOTHERED_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
}
