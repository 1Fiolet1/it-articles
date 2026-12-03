plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.kotlin.jpa)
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

    implementation(libs.spring.data.jpa)
    implementation(libs.spring.validation)
    implementation(libs.spring.webmvc)
    implementation(libs.spring.kafka)
    implementation(libs.kotlin.reflect)
    compileOnly(libs.swagger.annotations)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.mockito)
}

dependencyManagement {
    imports {
        val bom =
            libs.spring.boot.bom
                .get()
        mavenBom("${bom.module}:${bom.versionConstraint.requiredVersion}")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
