plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Reads a value from the environment first, then from local.properties (kept out of git).
fun prop(name: String): String {
    val f = rootProject.file("local.properties")
    val p = java.util.Properties()
    if (f.exists()) f.inputStream().use { p.load(it) }
    return System.getenv(name) ?: p.getProperty(name) ?: ""
}

android {
    namespace = "com.example.tutu"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.tutu"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        // CI passes -PappVersion=<tag without the v>, so the app knows its own version.
        versionName = (project.findProperty("appVersion") as String?) ?: "1.0.0"

        buildConfigField("String", "GITHUB_REPO", "\"${prop("GITHUB_REPO")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("KEYSTORE_PATH")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Use the real release key when available; otherwise fall back to the debug key for local builds.
            signingConfig = if (System.getenv("KEYSTORE_PATH") != null)
                signingConfigs.getByName("release")
            else
                signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // ONNX Runtime runs the openWakeWord models on the phone. No account or key needed.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.17.0")
}
