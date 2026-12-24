plugins {
    id("winter.java-conventions")
    id("winter.publish-conventions")
}

dependencies {
    // Platform
    compileOnlyApi(libs.paper)

    // Core
    api(project(":core"))
    annotationProcessor(project(":core"))

    compileOnlyApi(libs.auto.service.annotations)
    annotationProcessor(libs.auto.service)
}
