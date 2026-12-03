plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.versions.java.get())
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":contracts"))
    implementation(libs.grpc.netty)
    implementation(libs.spring.data.jpa)
    implementation(libs.spring.crypto)
    implementation(libs.spring.flyway)
    implementation(libs.flyway.postgresql)
    implementation(libs.kotlin.reflect)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.mockito)
}

tasks.withType<Test> {
    useJUnitPlatform()
}
