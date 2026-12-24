plugins {
    id("winter.java-conventions")
    id("winter.publish-conventions")
}

dependencies {
    // UI/UX
    compileOnlyApi(libs.adventure)
    compileOnlyApi(libs.minimessage)
    compileOnlyApi(libs.kyori.text)
    compileOnlyApi(libs.kyori.legacy)

    compileOnlyApi(libs.auto.service.annotations)
    annotationProcessor(libs.auto.service)

    // Dependency Injection
    api(libs.guice)

    // Common
    compileOnlyApi(libs.guava)

    // Logging
    compileOnlyApi(libs.slf4j.log4j12)

    // Expression Language
    implementation(libs.commons.jexl3)

    // Tests
    testImplementation(libs.adventure)
    testRuntimeOnly(libs.minimessage)
    testRuntimeOnly(libs.kyori.text)
    testRuntimeOnly(libs.kyori.legacy)
    testRuntimeOnly(libs.slf4j.api)
}
