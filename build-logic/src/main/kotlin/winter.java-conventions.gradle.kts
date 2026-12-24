plugins {
    `java-library`
    id("winter.format-conventions")
}

// Type-safe `libs` accessors are not generated inside precompiled script plugins.
val libs = versionCatalogs.named("libs")

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

java {
    toolchain {
        languageVersion =
            JavaLanguageVersion.of(
                libs
                    .findVersion("java")
                    .get()
                    .requiredVersion
                    .toInt(),
            )
    }
    withJavadocJar()
    withSourcesJar()
}

dependencies {
    compileOnly(libs.findLibrary("jetbrains-annotations").get())
    testCompileOnly(libs.findLibrary("jetbrains-annotations").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-launcher").get())
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.withType<Javadoc>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
