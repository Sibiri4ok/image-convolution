plugins {
    kotlin("jvm") version "2.1.21"
    application
    id("me.champeau.jmh") version "0.7.3"
    id("org.jlleitschuh.gradle.ktlint") version "12.3.0"
}

group = "com.imageconvolution"
version = "1.0.0"
description = "High-performance image convolution library with parallel processing support"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-cli:0.3.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.openjdk.jmh:jmh-core:1.37")

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
}

sourceSets {
    main {
        kotlin {
            srcDirs("app/src/main/kotlin")
        }
        resources {
            srcDirs("app/src/main/images")
        }
    }
    test {
        kotlin {
            srcDirs("app/src/test/kotlin")
        }
    }
}

application {
    mainClass = "app.AppKt"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
    withSourcesJar()
    withJavadocJar()
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xjvm-default=all")
    }
}

jmh {
    jvmArgs = listOf("-DrootProjectDir=${projectDir.absolutePath}")
}

tasks.withType<JavaExec> {
    systemProperty("rootProjectDir", projectDir.absolutePath)
}

tasks.register<JavaExec>("simpleBenchmark") {
    group = "benchmark"
    description = "Run simple benchmark without JMH"
    dependsOn("compileKotlin")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("BenchmarkKt")
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    maxParallelForks =
        Runtime
            .getRuntime()
            .availableProcessors()
            .div(2)
            .coerceAtLeast(1)
}

ktlint {
    version.set("1.3.1")
    debug.set(false)
    verbose.set(true)
    android.set(false)
    outputToConsole.set(true)
    outputColorName.set("RED")
    ignoreFailures.set(false)
    enableExperimentalRules.set(true)
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xjvm-default=all")
    }
}
