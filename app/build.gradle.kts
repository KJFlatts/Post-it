import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Release signing comes from keystore.properties in the project root.
// That file and the keystore itself are git-ignored; see SIGNING.md.
val keystorePropsFile: File = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

val snapshots = project.hasProperty("snapshots")

android {
    namespace = "com.kjflatts.stickies"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kjflatts.stickies"
        minSdk = 31
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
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
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true // Glance widgets are written as composables
        buildConfig = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependenciesInfo {
        // Don't embed the Play dependency-metadata block; this APK is sideloaded.
        includeInApk = false
        includeInBundle = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        if (snapshots) {
            unitTests.isIncludeAndroidResources = true
            unitTests.all { it.systemProperty("snapshotDir", rootProject.file("docs/screenshots").absolutePath) }
        }
    }

    // Widget snapshots render PNGs with Robolectric and are only built on demand:
    // ./gradlew testDebugUnitTest -Psnapshots --tests '*WidgetSnapshotTest*'
    sourceSets["test"].java.srcDirs(*listOfNotNull("src/snapshotTest/java".takeIf { snapshots }).toTypedArray())

    lint {
        // Version-freshness checks need network access to Gradle's servers; skip them.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.glance.appwidget)
    implementation(libs.datastore.preferences)
    implementation(libs.activity.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.glance.appwidget.testing)
    if (snapshots) testImplementation(libs.robolectric)
}
