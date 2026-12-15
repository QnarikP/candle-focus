import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

// Release ad IDs come from gradle.properties (or ~/.gradle/gradle.properties) so they are not hard-coded.
fun prop(name: String): String = (project.findProperty(name) as String?) ?: ""

android {
    namespace = "com.candlefocus.app"
    compileSdk = 36

    defaultConfig {
        // GUESS: change before the first upload; it can never change after publishing.
        applicationId = "com.candlefocus.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Google's public TEST ids: safe to click, never earn money, never get your account flagged.
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "AD_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            manifestPlaceholders["admobAppId"] = prop("ADMOB_APP_ID")
            buildConfigField("String", "AD_BANNER_ID", "\"${prop("ADMOB_BANNER_ID")}\"")
            // Signing: create an upload key in Android Studio (Build > Generate Signed App Bundle).
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.dependsOn(copyRobolectricJars)
            it.systemProperty("robolectric.offline", "true")
            it.systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-jars").get().asFile.absolutePath)
            it.maxHeapSize = "2g"
            it.testLogging { events("started", "passed", "failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

// Robolectric's own downloader fails on some CI networks; let Gradle fetch the Android jar instead.
val robolectricJars14: Configuration by configurations.creating
val robolectricJars15: Configuration by configurations.creating
val copyRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricJars14)
    from(robolectricJars15)
    into(layout.buildDirectory.dir("robolectric-jars"))
}

dependencies {
    robolectricJars14("org.robolectric:android-all-instrumented:14-robolectric-10818077-i7")
    robolectricJars15("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7")
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
    implementation(libs.play.ads)
    implementation(libs.ump)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    debugImplementation(libs.compose.ui.test.manifest)

    // On-device smoke test (emulator workflow, docs/TESTING.md layer 5).
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
