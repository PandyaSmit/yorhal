import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Argon2id KDF only — intentionally never registered as a global JCA provider
    implementation(libs.bouncycastle.bcprov)
    implementation(libs.org.json)

    testImplementation(libs.junit)
}
