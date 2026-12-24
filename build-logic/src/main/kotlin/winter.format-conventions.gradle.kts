plugins {
    id("com.diffplug.spotless")
}

// Type-safe `libs` accessors are not generated inside precompiled script plugins.
val libs = versionCatalogs.named("libs")

repositories {
    mavenCentral()
}

spotless {
    java {
        // Files under src/main/resources/generated are templates with placeholders, which no Java formatter can parse.
        target("src/*/java/**/*.java")
        palantirJavaFormat(libs.findVersion("palantir-java-format").get().requiredVersion)
            .style("PALANTIR")
            .formatJavadoc(true)
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/*.gradle.kts", "build-logic/src/main/kotlin/*.gradle.kts")
        ktlint()
    }
}
