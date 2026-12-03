plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.jpa) apply false

    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spring.dependency.management) apply false
    alias(libs.plugins.protobuf) apply false
    alias(libs.plugins.ktlint)
}

val applicationVersion = libs.versions.application.get()

allprojects {
    group = "ru.seleznev"
    version = applicationVersion
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
}

repositories {
    mavenCentral()
}
