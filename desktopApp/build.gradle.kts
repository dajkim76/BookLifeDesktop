import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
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
            packageVersion = "1.0.0"

            macOS {
                bundleID = "com.mdiwebma.booklife.desktop"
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
            }
        }
    }
}