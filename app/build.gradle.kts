plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)

    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}
description = "app"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":articles"))
    implementation(project(":contracts"))

    implementation(libs.spring.data.jpa)
    implementation(libs.spring.security)
    implementation(libs.spring.validation)
    implementation(libs.spring.webmvc)
    implementation(libs.kotlin.reflect)
    implementation(libs.jackson.kotlin)
    implementation(libs.spring.flyway)
    implementation(libs.spring.kafka)
    implementation(libs.grpc.netty)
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
