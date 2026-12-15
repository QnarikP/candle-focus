import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin logic (melting, sessions, points, analytics): no Android dependencies, so it is fast to unit test
// on any computer (Windows, Linux, macOS) with `gradlew :core:test`.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
