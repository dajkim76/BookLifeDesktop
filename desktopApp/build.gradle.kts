import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val googleOAuthClientId = (localProps.getProperty("google.oauth.clientId")
    ?: System.getenv("BOOKLIFE_GOOGLE_OAUTH_CLIENT_ID")
    ?: "").trim()
val googleOAuthClientSecret = (localProps.getProperty("google.oauth.clientSecret")
    ?: System.getenv("BOOKLIFE_GOOGLE_OAUTH_CLIENT_SECRET")
    ?: "").trim()

val generatedConfigDir = layout.buildDirectory.dir("generated/source/booklifeConfig/main/kotlin")
val generateBookLifeConfig by tasks.registering {
    val outDir = generatedConfigDir
    val clientId = googleOAuthClientId
    val clientSecret = googleOAuthClientSecret
    inputs.property("clientId", clientId)
    inputs.property("clientSecret", clientSecret)
    outputs.dir(outDir)
    doLast {
        val dir = outDir.get().asFile.resolve("com/mdiwebma/booklife/config")
        dir.mkdirs()
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        dir.resolve("BookLifeOAuthConfig.kt").writeText(
            """
            package com.mdiwebma.booklife.config

            internal object BookLifeOAuthConfig {
                const val GOOGLE_CLIENT_ID: String = "${esc(clientId)}"
                const val GOOGLE_CLIENT_SECRET: String = "${esc(clientSecret)}"
            }
            """.trimIndent() + "\n"
        )
    }
}

sourceSets {
    main {
        kotlin.srcDir(generateBookLifeConfig.map { generatedConfigDir.get() })
    }
}

val appVersion = "1.0.2"
val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
val releaseBuildTime: String = if (isReleaseBuild) {
    ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
} else {
    ""
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":gsync-core"))

    implementation(compose.desktop.currentOs)
    implementation(libs.compose.material3)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.kotlinx.coroutinesSwing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.sqlite.jdbc)

    implementation(libs.compose.uiToolingPreview)

    testImplementation(compose.desktop.uiTestJUnit4)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.multiplatform.settings.test)
}

compose.desktop {
    application {
        mainClass = "com.mdiwebma.writer.MainKt"

        buildTypes.release.proguard {
            configurationFiles.from(project.file("proguard-rules.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            modules("java.sql", "jdk.httpserver", "java.naming", "jdk.crypto.ec")
            packageName = "BookLife Desktop"
            packageVersion = appVersion
            if (isReleaseBuild) {
                copyright = "Release · $releaseBuildTime"
            }

            macOS {
                bundleID = "com.mdiwebma.booklife.desktop"
                iconFile.set(project.file("src/main/resources/app_icon.icns"))
                infoPlist {
                    extraKeysRawXml = """
                        <key>CFBundleDocumentTypes</key>
                        <array>
                            <dict>
                                <key>CFBundleTypeExtensions</key>
                                <array>
                                    <string>md</string>
                                    <string>markdown</string>
                                </array>
                                <key>CFBundleTypeName</key>
                                <string>Markdown Document</string>
                                <key>CFBundleTypeRole</key>
                                <string>Editor</string>
                                <key>LSHandlerRank</key>
                                <string>Alternate</string>
                            </dict>
                        </array>
                    """.trimIndent()
                }
            }

            windows {
                menu = true
                shortcut = true
                dirChooser = true
                iconFile.set(project.file("src/main/resources/app_icon.ico"))
            }

            linux {
                iconFile.set(project.file("src/main/resources/app_icon.png"))
            }
        }
    }
}