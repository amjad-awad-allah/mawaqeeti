plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.amjad.mawaqeeti"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.amjad.mawaqeeti"
        minSdk = 24
        targetSdk = 36 // Google Play asks this of phone apps. TV apps may have 34
        versionCode = 2
        versionName = "1.0"
    }

    buildTypes {
        release {
            // Smaller, and it needs less memory: TVs close big apps in the background
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time needs API 26; desugaring makes it work on Android 7 TVs too
        isCoreLibraryDesugaringEnabled = true
    }

    // The app has its own language setting. Google Play would otherwise install only the
    // language of the TV, and the other one would be missing
    bundle {
        language {
            enableSplit = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true // the test lab is only in debug builds
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Annotations such as @ApplicationContext keep working as before, without a warning for each
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Hilt (using KSP instead of kapt)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Retrofit
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)

    // DataStore
    implementation(libs.datastore.preferences)

    // Audio focus for the adhan
    implementation(libs.androidx.media)

    // WorkManager
    implementation(libs.work.runtime.ktx)

    // Navigation
    implementation(libs.navigation.compose)

    // LavaLamp
    implementation(libs.lavalamp)

    testImplementation(libs.junit)
}
