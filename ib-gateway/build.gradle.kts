plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    jvm("desktop")
    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(project(":gateway"))
                implementation(files("libs/TwsApi.jar"))
                implementation(libs.protobuf.java)
            }
        }
    }
}
