plugins {
    id("winter.java-conventions")
    id("winter.publish-conventions")
}

dependencies {
    // Provided by the proxy. Keep the SNAPSHOT API out of release publication metadata.
    compileOnly(libs.velocity)

    api(project(":core"))
    annotationProcessor(project(":core"))

    // Velocity generates velocity-plugin.json from the consumer's @Plugin declaration.
    annotationProcessor(libs.velocity)

    testImplementation(libs.velocity)
    testAnnotationProcessor(project(":core"))
    testAnnotationProcessor(libs.velocity)
}
