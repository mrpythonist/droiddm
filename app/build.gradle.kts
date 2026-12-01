plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mrpythonist.droiddm"
    // compileSdk 36: the highest platform package Google has published
    // (checked 2026-11-30, repository2-1.xml lists android-36 as latest;
    // no android-37 platform exists yet). Compose UI 1.12.1+ requires
    // compileSdk 37, so the BOM is pinned to 2025.12.01 (UI 1.10.0,
    // minCompileSdk 35) until platform 37 ships. targetSdk stays 36
    // (Play requirement).
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mrpythonist.droiddm"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.10.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 + resource shrinking: Phase 1 baseline, audited in Phase 9.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Temporary: signed with the debug key so a baseline release APK
            // can be built and measured on this machine. Real release signing
            // is Aqib-only and lands in Phase 11. Never ship this to users.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 9 has built-in Kotlin support: kotlinOptions is gone.
    // jvmTarget is set through the kotlin compilerOptions extension.
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    // Unit-test workers are forked JVMs that also talk to Gradle over
    // loopback; without this they hit the same IPv6/localhost failure as
    // the daemon did (test executor connect timeout, 2026-11-30).
    tasks.withType<Test>().configureEach {
        jvmArgs("-Djava.net.preferIPv4Stack=true")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.ui)
    // ui-graphics removed in Phase 9: it arrives transitively through
    // androidx.compose.ui (ui 1.10.0 declares it), and only Color is
    // imported from it. The build verifies this.
    // ui-tooling-preview moved to debugImplementation in Phase 9: no
    // @Preview exists anywhere in the app, so the artifact only belongs
    // in debug builds. It was implementation before, for no reason.
    debugImplementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.foundation.pager)
    // Phase 4: the custom downloader. OkHttp 4.12.0 (5.5.1 is unusable:
    // its Android artifact needs compileSdk 37, not yet published).
    implementation(libs.okhttp)

    testImplementation(libs.junit)
}
