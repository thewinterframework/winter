plugins {
    id("winter.java-conventions")
    id("winter.publish-conventions")
}

dependencies {
    // Core
    api(project(":core"))

    compileOnly(libs.auto.service.annotations)
    annotationProcessor(libs.auto.service)

    // Tests
    testImplementation(project(":paper"))
    testImplementation(libs.paper)
    testAnnotationProcessor(project(":core"))
    testAnnotationProcessor(project(":paper"))
}
