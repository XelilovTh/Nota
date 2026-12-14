plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val releaseKeystorePath = providers.environmentVariable("NOTA_RELEASE_KEYSTORE_PATH").orNull
val releaseStorePassword = providers.environmentVariable("NOTA_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("NOTA_RELEASE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("NOTA_RELEASE_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(releaseKeystorePath, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { !it.isNullOrBlank() }

// "github" (default): APKs published on GitHub Releases, signed with our key; the app checks for
// updates and anonymous usage stats are on by default.
// "fdroid": built and signed by F-Droid (pass -Pnota.distribution=fdroid). No update notice (our
// GitHub APKs would not install over F-Droid's signature) and usage stats are opt-in.
val distribution = providers.gradleProperty("nota.distribution").orNull ?: "github"
require(distribution == "github" || distribution == "fdroid") {
    "Unknown nota.distribution '$distribution' (expected github or fdroid)"
}
val isFdroid = distribution == "fdroid"

gradle.taskGraph.whenReady {
    val requestsRelease = allTasks.any { it.name.contains("Release", ignoreCase = true) }
    if (requestsRelease && !hasReleaseSigning && !isFdroid) {
        throw org.gradle.api.GradleException(
            "Release APK signing is not configured. Provide the NOTA_RELEASE_* signing environment variables.",
        )
    }
}

android {
    namespace = "com.xelilovth.nota"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xelilovth.nota"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "0.4.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "DISTRIBUTION", "\"$distribution\"")
        buildConfigField("boolean", "UPDATE_CHECK_ENABLED", (!isFdroid).toString())
        buildConfigField("boolean", "USAGE_STATS_DEFAULT", (!isFdroid).toString())
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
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
            signingConfig = when {
                hasReleaseSigning -> signingConfigs.getByName("release")
                isFdroid -> null // F-Droid signs the APK itself
                else -> signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2"
            )
            it.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
            it.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.lottie.compose)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.haze)
    implementation(libs.snakeyaml)
    implementation(libs.newpipe.extractor)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
