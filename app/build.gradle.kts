import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appVersionName = "1.23"

android {
    namespace = "com.dsh.junli"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.dsh.junli"
        minSdk = 24
        targetSdk = 34
        versionCode = 24
        versionName = appVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Personal sideload build: use the local debug keystore so the
            // release APK is installable without extra signing setup.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation("androidx.compose.ui:ui:1.11.4")
    implementation("androidx.compose.foundation:foundation:1.11.4")
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("io.github.feice11:mochi-compose:0.7.0")
    implementation("io.github.feice11:mochi-ios:0.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.11.4")
}

// 每次 release 构建后，把最终 APK 同步到 publish/（Gitee 发布仓库的内容）。
tasks.register<Copy>("syncPublishApk") {
    from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    into(rootProject.layout.projectDirectory.dir("publish"))
    rename { "军理刷题-$appVersionName.apk" }
    doFirst {
        val dir = rootProject.layout.projectDirectory.dir("publish").asFile
        dir.listFiles { file ->
            file.isFile && file.name.startsWith("军理刷题-") && file.name.endsWith(".apk")
        }?.forEach { it.delete() }
    }
}

afterEvaluate {
    tasks.named("assembleRelease") {
        finalizedBy("syncPublishApk")
    }
}
