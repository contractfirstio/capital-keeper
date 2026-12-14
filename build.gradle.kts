plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
            }
        }
        val desktopTest by getting {
            dependencies {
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
