plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.protobuf)
}

val javaVersion = libs.versions.java.get()

kotlin {
    jvmToolchain(javaVersion.toInt())
}

repositories {
    mavenCentral()
}

ktlint {
    filter {
        exclude { it.file.invariantSeparatorsPath.contains("/build/generated/") }
    }
}

dependencies {
    api(libs.grpc.kotlin.stub)
    api(libs.grpc.stub)
    api(libs.grpc.protobuf)
    api(libs.protobuf.java)
    api(libs.coroutines.core)
}

protobuf {
    protoc {
        artifact = libs.protoc.get().toString()
    }
    plugins {
        create("grpc") {
            artifact =
                libs.grpc.java.generator
                    .get()
                    .toString()
        }
        create("grpckt") {
            artifact = libs.grpc.kotlin.generator
                .get()
                .toString() + ":jdk8@jar"
        }
    }
    generateProtoTasks {
        all().forEach { task ->
            task.plugins {
                create("grpc")
                create("grpckt")
            }
        }
    }
}
