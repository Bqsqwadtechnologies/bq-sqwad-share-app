plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

extensions.configure<ApplicationExtension> {
    namespace = "com.bqsqwad.share"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bqsqwad.share"
        minSdk = 26
        // Do not raise to 37 without adding and requesting ACCESS_LOCAL_NETWORK (Android 17 local-network protection), or phone-to-phone sockets will be blocked.
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE")?.takeIf { it.isNotBlank() } ?: "4").toInt()
        versionName = System.getenv("VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        create("release") {
            val envFile = System.getenv("KEYSTORE_FILE")
            val propFile = rootProject.file("keystore.properties")
            val props = Properties()
            if (propFile.exists()) propFile.inputStream().use { props.load(it) }
            val store = envFile ?: props.getProperty("storeFile")
            if (!store.isNullOrBlank() && file(store).exists()) {
                storeFile = file(store)
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: props.getProperty("storePassword")
                keyAlias = System.getenv("KEY_ALIAS") ?: props.getProperty("keyAlias")
                keyPassword = System.getenv("KEY_PASSWORD") ?: props.getProperty("keyPassword")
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
            // Sign only with the configured private release keystore.
            // Release packaging fails closed if any signing credential is missing.
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
        debug {
            isMinifyEnabled = false
            // Debug builds install as a separate app ("BQ Share Debug") so they never
            // block the signed release build with a signature conflict.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Read the Android project signing configuration during configuration, not from
// the task's own extension container at execution time.
val releaseSigning = extensions.getByType<ApplicationExtension>().signingConfigs.getByName("release")
val releaseStoreFile = releaseSigning.storeFile
val releaseStorePassword = releaseSigning.storePassword
val releaseKeyAlias = releaseSigning.keyAlias
val releaseKeyPassword = releaseSigning.keyPassword

tasks.configureEach {
    if (name == "packageRelease" || name == "bundleRelease") {
        doFirst {
            val signingReady = releaseStoreFile?.isFile == true &&
                !releaseStorePassword.isNullOrBlank() &&
                !releaseKeyAlias.isNullOrBlank() &&
                !releaseKeyPassword.isNullOrBlank()
            check(signingReady) {
                "Release signing is required. Configure KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD before building a release APK or AAB."
            }
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:design"))
    implementation(project(":core:ads"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.navigation)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation)
    ksp(libs.hilt.compiler)
    // Keep Hilt's metadata reader aligned with Kotlin 2.3 class metadata.
    ksp(libs.kotlin.metadata.jvm)
    implementation(libs.datastore)
    implementation(libs.work)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.barcode)
    implementation(libs.google.code.scanner)
    implementation(libs.guava)
    implementation(libs.splash)
    implementation(libs.coil)
    implementation(libs.coil.video)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.ui)
    implementation(libs.zxing)
    implementation(libs.review)
    implementation(libs.app.update)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
