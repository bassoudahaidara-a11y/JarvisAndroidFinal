plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}
group = "com.bassouda.jarvis"
version = "1.0.0"
kotlin { jvmToolchain(17) }
dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.7.1")
    implementation("org.json:json:20240303")
    implementation("net.java.dev.jna:jna:5.15.0")
    implementation("net.java.dev.jna:jna-platform:5.15.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
}
compose.desktop {
    application {
        mainClass = "com.bassouda.jarvis.windows.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Exe)
            packageName = "Bassouda Jarvis"
            packageVersion = "1.0.0"
            description = "Assistant Bassouda - interface Windows"
            vendor = "Bassouda Haidara"
            windows { menu = true; shortcut = true }
        }
    }
}
