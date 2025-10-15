repositories {
    maven("https://nexus.dev.lipt-soft.ru/repository/maven-common/")
    mavenCentral()
}

plugins {
    kotlin("jvm") version "1.9.22"
    id("application")
    id("java")
    id("jacoco")
    id("org.sonarqube") version "3.3"
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
}

dependencies {
    val ktorVersion = "2.2.3"
    val koinVersion = "3.2.2"
    val camelVersion = "3.20.2"
    val exposedVersion = "0.48.0"
    val jacksonVersion = "2.14.2"

    implementation(kotlin("stdlib"))

    // Ktor
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-jackson:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging:$ktorVersion")
    implementation("io.ktor:ktor-server-cors:$ktorVersion")
    implementation("io.ktor:ktor-server-default-headers:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")

    // Koin
    implementation("io.insert-koin:koin-core:$koinVersion")
    implementation("io.insert-koin:koin-logger-slf4j:$koinVersion")
    implementation("io.insert-koin:koin-ktor:$koinVersion")

    // Logging
    implementation("ch.qos.logback:logback-classic:1.4.12")

    // Database
    implementation("com.oracle.ojdbc:ojdbc10:19.3.0.0")
    implementation("com.oracle.ojdbc:orai18n:19.3.0.0")
    implementation("org.liquibase:liquibase-core:4.19.0")
    implementation("com.zaxxer:HikariCP:5.0.1")

    // Jackson - правильные версии для JSON и XML
    implementation("com.fasterxml.jackson.core:jackson-databind:${jacksonVersion}")
    implementation("com.fasterxml.jackson.core:jackson-annotations:${jacksonVersion}")
    implementation("com.fasterxml.jackson.dataformat:jackson-dataformat-xml:${jacksonVersion}")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:${jacksonVersion}")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:${jacksonVersion}")

    // Apache Camel
    implementation("org.apache.camel:camel-core:$camelVersion")
    implementation("org.apache.camel:camel-main:$camelVersion")
    implementation("org.apache.camel:camel-sql:$camelVersion")
    implementation("org.apache.camel:camel-jdbc:$camelVersion")
    implementation("org.apache.camel:camel-http:$camelVersion")
    implementation("org.apache.camel:camel-kafka:$camelVersion")
    implementation("org.apache.camel:camel-jackson:$camelVersion")
    implementation("org.apache.camel:camel-direct:$camelVersion")
    implementation("org.apache.camel:camel-cxf-soap:$camelVersion")

    // SOAP API для Java 11+ с JAVAX namespace (для Camel 3.20.2)
    // Camel 3.20.2 еще использует javax.*, а не jakarta.*
    implementation("javax.xml.ws:jaxws-api:2.3.1")
    implementation("javax.xml.soap:javax.xml.soap-api:1.4.0")
    implementation("com.sun.xml.messaging.saaj:saaj-impl:1.5.3")
    implementation("javax.jws:javax.jws-api:1.1")
    implementation("javax.annotation:javax.annotation-api:1.3.2")

    // Kafka
    implementation("org.apache.kafka:kafka-clients:3.1.0")

    // Exposed
    implementation("org.jetbrains.exposed:exposed-core:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-java-time:$exposedVersion")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposedVersion")

    // Testing
    testImplementation("org.assertj:assertj-core:3.22.0")
    testImplementation("org.mockito.kotlin:mockito-kotlin:4.0.0")
    testImplementation("io.ktor:ktor-server-test-host:$ktorVersion")
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.8.2")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.8.2")
    testImplementation("com.h2database:h2:2.2.220")
    testImplementation("org.apache.camel:camel-test-junit5:$camelVersion")
}

configurations {
    all {
        exclude(module = "slf4j-log4j12")
    }
}

sourceSets {
    main {
        java.srcDir("src")
        resources.srcDir("resources")
    }
    test {
        java.srcDir("test")
        resources.srcDir("test")
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
    }
}