plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

// التوقيع من متغيرات البيئة أو ملف خارج Git. عند غيابه يخرج إصدار المتجر غير موقّع.
val uploadStore = providers.environmentVariable("FARES_UPLOAD_STORE_FILE").orNull

android {
    namespace = "com.amahasheeruslab.hurooffares"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.amahasheeruslab.hurooffares"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    androidResources { localeFilters += "ar" }

    signingConfigs {
        if (uploadStore != null) create("upload") {
            storeFile = file(uploadStore)
            storePassword = providers.environmentVariable("FARES_UPLOAD_STORE_PASSWORD").orNull
            keyAlias = providers.environmentVariable("FARES_UPLOAD_KEY_ALIAS").orNull
            keyPassword = providers.environmentVariable("FARES_UPLOAD_KEY_PASSWORD").orNull
        }
    }

    flavorDimensions += "channel"
    productFlavors {
        create("demo") {
            dimension = "channel"
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
        }
        create("store") { dimension = "channel" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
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
        warningsAsErrors = true
        abortOnError = true
        // تنبيهات توفر إصدارات أحدث تتغير مع الوقت ولا تخص صحة الكود.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
    testOptions.unitTests {
        isIncludeAndroidResources = true
        all {
            it.maxParallelForks = 2
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            // المرآة الرسمية نفسها المستعملة في settings.gradle.kts.
            it.systemProperty("robolectric.dependency.repo.id", "central-mirror")
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            it.maxHeapSize = "3g"
        }
    }
    // أدوات لمس مشتركة بين اختبارات JVM والمحاكي.
    sourceSets {
        getByName("test").java.srcDir("src/sharedTest/java")
        getByName("androidTest").java.srcDir("src/sharedTest/java")
    }
    packaging.resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
}

kotlin { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }

dependencies {
    implementation(project(":engine"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.androidx.test.ext)
    debugImplementation(libs.compose.ui.test.manifest)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext)
    // أداة اختبار Compose تجلب 3.5.0 القديمة، وهذا إصدار المشغّل 1.7.0 نفسه.
    androidTestImplementation(libs.androidx.test.espresso)
}
