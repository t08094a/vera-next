// Build of the VERA next backend (plan.md, research R1, R12, R17).
//
// `./gradlew check` bundles formatting, static analysis (Error Prone with NullAway, compiler
// warnings as errors), documentation lint (Checkstyle), all tests and the coverage check.

import net.ltgt.gradle.errorprone.CheckSeverity
import net.ltgt.gradle.errorprone.errorprone
import org.springframework.boot.gradle.tasks.bundling.BootJar
import org.springframework.boot.gradle.tasks.run.BootRun

// Build-time libraries of the CycloneDX plugin raised past known vulnerabilities
// (GHSA-xxph-c9ww-hj94 in Guava, GHSA-j288-q9x7-2f5v in Commons Lang; OSV-Scanner in CI).
buildscript {
    dependencies {
        constraints {
            classpath("com.google.guava:guava:33.8.0-jre")
            classpath("org.apache.commons:commons-lang3:3.22.0")
        }
    }
}

plugins {
    java
    checkstyle
    jacoco
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.errorprone)
    alias(libs.plugins.spotless)
    alias(libs.plugins.cyclonedx)
}

group = "de.vera.next"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Development-only code (test accounts, local password blocklist, secret generator). It is
// never part of bootJar or the production image (FR-059, research R17).
val localDev: SourceSet = sourceSets.create("localDev") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

configurations[localDev.implementationConfigurationName].extendsFrom(configurations.implementation.get())
configurations[localDev.runtimeOnlyConfigurationName].extendsFrom(configurations.runtimeOnly.get())
configurations[localDev.annotationProcessorConfigurationName].extendsFrom(configurations.annotationProcessor.get())

// Performance test of SC-004 with 1,000 mandates per trusted person; slow, so not part of check.
// It reuses the helpers and settings of the integration tests.
val performanceTest: SourceSet = sourceSets.create("performanceTest") {
    compileClasspath += sourceSets.main.get().output + sourceSets.test.get().output
    runtimeClasspath += sourceSets.main.get().output + sourceSets.test.get().output
}

configurations[performanceTest.implementationConfigurationName].extendsFrom(configurations.testImplementation.get())
configurations[performanceTest.runtimeOnlyConfigurationName].extendsFrom(configurations.testRuntimeOnly.get())
configurations[performanceTest.annotationProcessorConfigurationName].extendsFrom(configurations.testAnnotationProcessor.get())

dependencies {
    val bom = platform(libs.spring.boot.bom)
    implementation(bom)
    annotationProcessor(bom)
    testImplementation(bom)
    implementation(platform(libs.spring.modulith.bom))
    testImplementation(platform(libs.spring.modulith.bom))
    testImplementation(platform(libs.testcontainers.bom))

    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.data.mongodb)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.session)
    implementation(libs.spring.security.webauthn)
    implementation(libs.spring.modulith.starter.core)
    implementation(libs.mongodb.spring.session)
    implementation(libs.tink)
    implementation(libs.bouncycastle)
    implementation(libs.jspecify)
    // Feature 005: AES-256-verschlüsseltes ZIP (WinZip-AES), research R4, ADR 0011
    implementation(libs.zip4j)
    implementation(libs.pdfbox)
    // Feature 021 (research R1): the insurance certificate as PDF; core module only.
    implementation(libs.openpdf)
    // Feature 022 (research R1): SVG logos drawn into the PDF; no network, no scripting.
    implementation(libs.jsvg)

    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.spring.boot.starter.security.test)
    testImplementation(libs.spring.boot.starter.data.mongodb.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.spring.modulith.starter.test)
    testImplementation(libs.testcontainers.mongodb)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.webauthn4j.test)
    // Feature 005: Vertragstest des Exportformats gegen schema.json
    testImplementation(libs.json.schema.validator)
    testRuntimeOnly(libs.junit.platform.launcher)

    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)
}

springBoot {
    mainClass = "de.vera.next.VeraApplication"
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 25
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror", "-parameters"))
    options.errorprone {
        disableWarningsInGeneratedCode = true
        check("NullAway", CheckSeverity.ERROR)
        option("NullAway:AnnotatedPackages", "de.vera.next")
        option("NullAway:JSpecifyMode", "true")
    }
}

// Tests use mocks and assertions on values that may be null on purpose.
tasks.named<JavaCompile>("compileTestJava") {
    options.errorprone.check("NullAway", CheckSeverity.OFF)
}

// MongoTestSupport copies these scripts into the test database. Without this input Gradle would
// reuse old test results after a change of the scripts (up-to-date check, build cache).
tasks.withType<Test>().configureEach {
    inputs.dir("../deploy/mongodb")
        .withPropertyName("mongodbScripts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

tasks.test {
    useJUnitPlatform()
    // Test classes run in parallel processes, each with its own MongoDB container
    // (MongoTestSupport) and export directory (src/test/resources/config/application.yaml).
    maxParallelForks = (Runtime.getRuntime().availableProcessors() * 3 / 4).coerceIn(1, 3)
    // Mockito as agent instead of self-attaching (warning on current JDKs).
    val mockitoAgent = configurations.testRuntimeClasspath.get().find { it.name.startsWith("mockito-core") }
    if (mockitoAgent != null) {
        jvmArgs("-javaagent:$mockitoAgent")
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.register<Test>("performanceTest") {
    description = "Runs the performance test of SC-004 (1,000 mandates per trusted person)."
    group = "verification"
    testClassesDirs = performanceTest.output.classesDirs
    classpath = performanceTest.runtimeClasspath
    useJUnitPlatform()
    shouldRunAfter(tasks.test)
    val mockitoAgent = configurations.testRuntimeClasspath.get().find { it.name.startsWith("mockito-core") }
    if (mockitoAgent != null) {
        jvmArgs("-javaagent:$mockitoAgent")
    }
    testLogging {
        showStandardStreams = true
    }
}

spotless {
    java {
        target("src/*/java/**/*.java")
        googleJavaFormat(libs.versions.google.java.format.get())
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

checkstyle {
    toolVersion = libs.versions.checkstyle.get()
    configFile = file("config/checkstyle/checkstyle.xml")
    isIgnoreFailures = false
    maxWarnings = 0
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

// Dependencies as JAR files, so that the Sonar scan in CI can resolve types (sonar-project.properties).
tasks.register<Sync>("sonarLibraries") {
    group = "verification"
    description = "Copies the main and test dependencies to build/sonar-libraries."
    from(configurations.testCompileClasspath, configurations.testRuntimeClasspath)
    into(layout.buildDirectory.dir("sonar-libraries"))
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

// Production artifact contains only the main source set (FR-059).
tasks.bootJar {
    archiveFileName = "vera-next.jar"
}

tasks.jar {
    enabled = false
}

// Image target "local" only: main plus localDev (test accounts, local blocklist). Never used
// for the production target of the Dockerfile.
tasks.register<BootJar>("bootJarLocal") {
    group = "local development"
    description = "Builds vera-next-local.jar including the localDev source set."
    mainClass = "de.vera.next.VeraApplication"
    targetJavaVersion = JavaVersion.VERSION_25
    classpath(localDev.runtimeClasspath)
    archiveFileName = "vera-next-local.jar"
}

val repositoryRoot: File = rootDir.parentFile
val envFile: File = repositoryRoot.resolve(".env")

/** Reads KEY=VALUE lines of the local .env file; comments and blank lines are skipped. */
fun readEnvFile(file: File): Map<String, String> =
    if (!file.exists()) {
        emptyMap()
    } else {
        file.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate { it.substringBefore("=") to it.substringAfter("=") }
    }

tasks.register<JavaExec>("generateLocalSecrets") {
    group = "local development"
    description = "Writes ../.env with random database passwords, a Tink keyset and a start password."
    classpath = localDev.runtimeClasspath
    mainClass = "de.vera.next.localdev.LocalSecretsGenerator"
    args(envFile.absolutePath, if (project.hasProperty("overwrite")) "--overwrite" else "--keep")
}

tasks.register<JavaExec>("legacyBackupCheck") {
    group = "local development"
    description = "Checks a backup of the old system in memory and prints numbers only (024 research R4)."
    classpath = localDev.runtimeClasspath
    mainClass = "de.vera.next.mandate.localdev.LegacyBackupCheck"
    args(project.findProperty("dir")?.toString() ?: "")
    doFirst {
        environment(readEnvFile(envFile).filterKeys { it == "VERA_LEGACY_IMPORT_KEY" })
    }
}

tasks.register<BootRun>("bootRunLocal") {
    group = "local development"
    description = "Starts the application with profile 'local', test accounts and values from ../.env."
    mainClass = "de.vera.next.VeraApplication"
    classpath = localDev.runtimeClasspath
    doFirst {
        check(envFile.exists()) { "Missing ${envFile}: run ./gradlew generateLocalSecrets first." }
        environment(readEnvFile(envFile))
        environment("SPRING_PROFILES_ACTIVE", "local")
    }
}
