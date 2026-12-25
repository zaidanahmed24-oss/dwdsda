/*
 * TieredSMP build script.
 *
 *   ./gradlew build      compiles, runs the tests and creates build/libs/TieredSMP-<version>.jar
 *   ./gradlew assemble   creates the jar without running the tests
 */
plugins {
    java
    alias(libs.plugins.shadow)
}

group = "dev.tieredsmp"
version = providers.gradleProperty("pluginVersion").get()

val minecraftVersion = providers.gradleProperty("minecraftVersion").get()

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    maven("https://repo.extendedclip.com/releases/") {
        name = "placeholderapi"
        // Only ask this server for PlaceholderAPI, never for anything else.
        content { includeGroup("me.clip") }
    }
}

dependencies {
    // Provided by the server or by other plugins, so they are not packed into the jar.
    compileOnly(libs.paper.api)
    compileOnly(libs.placeholderapi) { isTransitive = false }
    compileOnly(libs.luckperms.api)

    // Packed into the jar and moved into our own package (see shadowJar below).
    implementation(libs.bstats.bukkit)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.sqlite.jdbc)
    testRuntimeOnly(libs.slf4j.simple)
    testRuntimeOnly(libs.junit.launcher)
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = Charsets.UTF_8.name()
        options.release = 21
        // Any use of a deprecated or removed API is printed as a warning during the build.
        options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal", "-Xlint:unchecked"))
    }

    processResources {
        // GITHUB_REPOSITORY is set by GitHub Actions ("owner/name"). It tells the update checker which
        // repository to look at, so a jar compiled on GitHub needs no extra configuration.
        val values = mapOf(
            "version" to project.version.toString(),
            "minecraftVersion" to minecraftVersion,
            "repository" to providers.environmentVariable("GITHUB_REPOSITORY").getOrElse(""),
            "commit" to providers.environmentVariable("GITHUB_SHA").getOrElse("local").take(7),
        )
        inputs.properties(values)
        filteringCharset = Charsets.UTF_8.name()
        filesMatching(listOf("plugin.yml", "build-info.properties")) {
            expand(values)
        }
    }

    jar {
        // This jar lacks the metrics library. It is kept out of build/libs, so nobody installs it by accident.
        destinationDirectory = layout.buildDirectory.dir("intermediates")
        manifest {
            // The plugin only uses the public API, so Paper does not have to convert the jar on the first start.
            attributes("paperweight-mappings-namespace" to "mojang")
        }
    }

    shadowJar {
        archiveClassifier = ""
        relocate("org.bstats", "dev.tieredsmp.libs.bstats")
        from("LICENSE") { into("META-INF") }
    }

    assemble {
        dependsOn(shadowJar)
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }

    wrapper {
        gradleVersion = "8.14.9"
        distributionType = Wrapper.DistributionType.BIN
        distributionSha256Sum = "a74b0d619ee5e00f660528209c00d653b176ff2bdd98f449573c5817c74cb8ff"
    }
}

// Reproducible jars: the same source always gives the same file.
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
