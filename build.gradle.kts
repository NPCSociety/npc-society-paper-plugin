import com.google.protobuf.gradle.*

plugins {
    java
    id("com.google.protobuf") version "0.9.4"
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = property("group") as String
version = property("version") as String

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

val grpcVersion = property("grpcVersion") as String
val protobufVersion = property("protobufVersion") as String
val paperApiVersion = property("paperApiVersion") as String

dependencies {
    // Paper API
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")
    
    // gRPC
    implementation("io.grpc:grpc-netty-shaded:$grpcVersion")
    implementation("io.grpc:grpc-protobuf:$grpcVersion")
    implementation("io.grpc:grpc-stub:$grpcVersion")
    
    // Protobuf
    implementation("com.google.protobuf:protobuf-java:$protobufVersion")
    
    // Annotations for generated code
    compileOnly("org.apache.tomcat:annotations-api:6.0.53")
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:$protobufVersion"
    }
    plugins {
        id("grpc") {
            artifact = "io.grpc:protoc-gen-grpc-java:$grpcVersion"
        }
    }
    generateProtoTasks {
        all().forEach { task ->
            task.plugins {
                id("grpc")
            }
        }
    }
}

sourceSets {
    main {
        proto {
            srcDir("../npc-society-protocol/proto")
        }
    }
}

tasks {
    processResources {
        filesMatching("plugin.yml") {
            expand(
                "version" to project.version,
                "name" to project.name
            )
        }
    }
    
    shadowJar {
        archiveClassifier.set("")
        relocate("io.grpc", "com.npcsociety.shaded.grpc")
        relocate("com.google.protobuf", "com.npcsociety.shaded.protobuf")
        relocate("io.netty", "com.npcsociety.shaded.netty")
        
        dependencies {
            exclude(dependency("io.papermc.paper:.*"))
        }
    }
    
    build {
        dependsOn(shadowJar)
    }
    
    jar {
        enabled = false
    }
}

