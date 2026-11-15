import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

val appVersion = "1.0.0"
val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
val releaseBuildTime: String = if (isReleaseBuild) {
    ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
} else {
    ""
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)

    testImplementation(compose.desktop.uiTestJUnit4)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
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