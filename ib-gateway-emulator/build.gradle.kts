plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    jvm("desktop")
}

tasks.register<WriteRuntimeClasspath>("emulatorRuntimeClasspath") {
    runtimeClasspath.from(
        layout.buildDirectory.dir("classes/kotlin/desktop/main"),
        layout.buildDirectory.dir("processedResources/desktop/main"),
        configurations.named("desktopRuntimeClasspath"),
    )
    destination.set(layout.buildDirectory.file("tmp/ib-gateway-emulator.classpath"))
    dependsOn("desktopMainClasses", "desktopProcessResources")
}
