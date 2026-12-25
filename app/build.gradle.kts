plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "id.situs.omonomon"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.situs.omonomon"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        // Another server to try the app against: ./gradlew assembleDebug -PomonServer=http://10.0.2.2:3910
        val server = providers.gradleProperty("omonServer").orNull
        buildConfigField("String", "API_URL", "\"${server ?: "https://apimon.securhat.com"}\"")
        buildConfigField("String", "CHAT_URL", "\"${server ?: "https://geminimon.securhat.com"}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Signed with this machine's debug key, so the APK can be installed by hand. Google Play needs a real upload key.
            signingConfig = signingConfigs.getByName("debug")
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

    lint {
        warningsAsErrors = false
        abortOnError = true
        // Versions are chosen for the Android SDK 36 platform that is installed; update them on purpose, not from a warning.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)
    implementation(libs.core.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.json) // org.json is part of Android, but only an empty shell in unit tests
}
