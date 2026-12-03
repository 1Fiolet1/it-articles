plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)

    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}
group = "ru.seleznev"
version = "0.0.1-SNAPSHOT"
description = "app"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":users"))
    implementation(project(":catalog"))
    implementation(project(":articles"))

    implementation(libs.spring.data.jpa)
    implementation(libs.spring.security)
    implementation(libs.spring.validation)
    implementation(libs.spring.webmvc)
    implementation(libs.kotlin.reflect)
    implementation(libs.jackson.kotlin)
    implementation(libs.spring.flyway)
    implementation(libs.flyway.postgresql)
    implementation(libs.springdoc.webmvc.ui)

    runtimeOnly(libs.postgresql)

    testImplementation(libs.spring.test.security)
    testImplementation(libs.spring.test.webmvc)
    testImplementation(libs.kotlin.junit5)

    testRuntimeOnly(libs.junit.launcher)
}

tasks.withType<Test> {
    useJUnitPlatform()
}
