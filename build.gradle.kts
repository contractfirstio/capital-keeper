plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            implementation(project(":gateway"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(libs.compose.icons.core)
            implementation(libs.compose.icons.extended)
        }
        val desktopMain by getting {
            dependencies {
                implementation(project(":ib-gateway"))
                implementation(compose.desktop.currentOs)
                implementation(libs.sqlite.jdbc)
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(project(":ib-gateway-emulator"))
                implementation(libs.junit)
                implementation(libs.cucumber.java)
                implementation(libs.cucumber.junit)
                implementation(libs.compose.ui.test)
                runtimeOnly(libs.junit.vintage.engine)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
    }
}

tasks.named<Test>("desktopTest") {
    useJUnitPlatform()
    val scenario = System.getProperty("cucumber.filter.name")
    if (!scenario.isNullOrBlank()) {
        systemProperty("cucumber.filter.name", scenario)
    }
    filter {
        includeTestsMatching("capitalkeeper.e2e.CucumberTestSuite")
    }
    testLogging {
        events("passed", "failed")
        showExceptions = true
        showCauses = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.SHORT
    }
}

compose.desktop {
    application {
        mainClass = "MainKt"
    }
}

val emulatedGatewayPort = 4002
val emulatedGatewayUrl = "ib://127.0.0.1:$emulatedGatewayPort"

evaluationDependsOn(":ib-gateway-emulator")
val emulatorRuntimeClasspath = project(":ib-gateway-emulator")
    .tasks
    .named<WriteRuntimeClasspath>("emulatorRuntimeClasspath")

tasks.register<RunAgainstEmulator>("runEmulated") {
    group = "compose desktop"
    description = "Run Capital Keeper against the IB gateway emulator at $emulatedGatewayUrl"
    dependsOn(emulatorRuntimeClasspath, "prepareAppResources", "desktopMainClasses")
    emulatorClasspathFile.set(emulatorRuntimeClasspath.flatMap { it.destination })
    emulatorPort.set(emulatedGatewayPort)
    systemProperty("capitalkeeper.gateway", emulatedGatewayUrl)
    outputs.upToDateWhen { false }
}

gradle.projectsEvaluated {
    val app = tasks.named<JavaExec>("run").get()
    tasks.named<RunAgainstEmulator>("runEmulated").configure {
        mainClass.set(app.mainClass)
        setClasspath(app.classpath)
        workingDir = app.workingDir
        jvmArgs(app.jvmArgs.orEmpty())
        dependsOn(app.taskDependencies.getDependencies(app))
    }
}
