plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(21) }

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// بيانات الحروف مصدرها الوحيد مجلد content في جذر المستودع.
tasks.processResources {
    from(rootProject.file("content")) {
        include("letters.csv", "lessons.csv", "strokes.csv")
        into("content")
    }
}

dependencies {
    testImplementation(libs.junit)
}
