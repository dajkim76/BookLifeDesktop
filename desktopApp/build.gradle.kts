import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.security.MessageDigest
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
val proxyHmacSecret: String = run {
    val fromWriter = localProps.getProperty("PROXY_HMAC_SECRET")?.trim().orEmpty()
    if (fromWriter.isNotEmpty()) return@run fromWriter
    val fromEnv = System.getenv("PROXY_HMAC_SECRET")?.trim().orEmpty()
    if (fromEnv.isNotEmpty()) return@run fromEnv
    val bookLinePropsFile = rootProject.file("../BookLife/local.properties")
    if (bookLinePropsFile.exists()) {
        val blProps = Properties().apply { bookLinePropsFile.inputStream().use { load(it) } }
        blProps.getProperty("PROXY_HMAC_SECRET")?.trim().orEmpty()
    } else {
        ""
    }
}

val appVersion = "1.0.4"
val isReleaseBuild = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
val releaseBuildTime: String = if (isReleaseBuild) {
    ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
} else {
    ""
}
// Configuration cache 호환을 위해 providers.exec 사용, 릴리스 빌드이고 .git이 있을 때만 git 해시 8자리를 포함한다.
val releaseGitHash: String = if (isReleaseBuild && rootProject.file(".git").exists()) {
    runCatching {
        val execResult = providers.exec {
            workingDir = rootProject.projectDir
            commandLine("git", "rev-parse", "--short=8", "HEAD")
            isIgnoreExitValue = true
        }
        if (execResult.result.get().exitValue != 0) return@runCatching ""
        val hash = execResult.standardOutput.asText.get().trim()
        if (Regex("^[0-9a-f]{8}$").matches(hash)) hash else ""
    }.getOrDefault("")
} else {
    ""
}

val generatedConfigDir = layout.buildDirectory.dir("generated/source/booklifeConfig/main/kotlin")
val generateBookLifeConfig by tasks.registering {
    val outDir = generatedConfigDir
    val clientId = googleOAuthClientId
    val clientSecret = googleOAuthClientSecret
    val hmacSecret = proxyHmacSecret
    val releaseFlag = isReleaseBuild
    val currentAppVersion = appVersion
    val currentReleaseBuildTime = releaseBuildTime
    val currentReleaseGitHash = releaseGitHash
    inputs.property("clientId", clientId)
    inputs.property("clientSecret", clientSecret)
    inputs.property("hmacSecret", hmacSecret)
    inputs.property("isReleaseBuild", releaseFlag)
    inputs.property("appVersion", currentAppVersion)
    inputs.property("releaseBuildTime", currentReleaseBuildTime)
    inputs.property("releaseGitHash", currentReleaseGitHash)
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

        val appName = if (releaseFlag) "BookLife" else "BookLife(DEBUG)"
        val dataDirName = if (releaseFlag) "BookLife" else "BookLife-Debug"
        val keychainService = if (releaseFlag) "com.mdiwebma.booklife.desktop.oauth" else "com.mdiwebma.booklife.desktop.debug.oauth"
        val prefsNodeName = if (releaseFlag) "com.mdiwebma.booklife.desktop" else "com.mdiwebma.booklife.desktop.debug"
        val buildTimeStr = currentReleaseBuildTime.ifEmpty {
            ZonedDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z"))
        }
        dir.resolve("BookLifeBuildConfig.kt").writeText(
            """
            package com.mdiwebma.booklife.config

            internal object BookLifeBuildConfig {
                const val IS_RELEASE: Boolean = $releaseFlag
                const val APP_VERSION: String = "$currentAppVersion"
                const val BUILD_TIME: String = "${esc(buildTimeStr)}"
                const val GIT_HASH: String = "${esc(currentReleaseGitHash)}"
                const val APP_NAME: String = "$appName"
                const val DATA_DIR_NAME: String = "$dataDirName"
                const val KEYCHAIN_SERVICE: String = "$keychainService"
                const val PREFS_NODE_NAME: String = "$prefsNodeName"
            }
            """.trimIndent() + "\n"
        )

        val secretBytes = hmacSecret.toByteArray(Charsets.UTF_8)
        val maskBytes = MessageDigest.getInstance("SHA-256")
            .digest(("bookline-mask:$hmacSecret").toByteArray(Charsets.UTF_8))
            .copyOfRange(0, 16)
        val masked = ByteArray(secretBytes.size) { i ->
            (secretBytes[i].toInt() xor maskBytes[i % maskBytes.size].toInt()).toByte()
        }
        val splitIdx = masked.size / 2
        val partA = if (masked.isNotEmpty()) masked.copyOfRange(0, splitIdx) else ByteArray(0)
        val partB = if (masked.isNotEmpty()) masked.copyOfRange(splitIdx, masked.size) else ByteArray(0)
        fun formatBytes(arr: ByteArray): String = arr.joinToString(", ") { b ->
            val v = b.toInt() and 0xFF
            if (v <= 0x7F) "0x%02x".format(v) else "0x%02x.toByte()".format(v)
        }
        dir.resolve("BookLifeProxyAuthMaterial.kt").writeText(
            """
            package com.mdiwebma.booklife.config

            internal object BookLifeProxyAuthMaterial {
                private val partA = byteArrayOf(${formatBytes(partA)})
                private val partB = byteArrayOf(${formatBytes(partB)})
                private val mask = byteArrayOf(${formatBytes(maskBytes)})

                fun copyKeyBytes(): ByteArray {
                    val total = partA.size + partB.size
                    if (total == 0) return ByteArray(0)
                    val out = ByteArray(total)
                    partA.copyInto(out, 0)
                    partB.copyInto(out, partA.size)
                    for (i in out.indices) {
                        out[i] = (out[i].toInt() xor mask[i % mask.size].toInt()).toByte()
                    }
                    return out
                }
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
            // jdk.localedata: 패키징된 경량 JRE(jlink)에서 한국어 등 비영어권 요일/월 이름(CLDR)이
            // 영어로 폴백되지 않도록 포함 (예: 일기 목록/제목의 (화), 화요일)
            modules("java.sql", "jdk.httpserver", "java.naming", "jdk.crypto.ec", "jdk.localedata")
            packageName = if (isReleaseBuild) "BookLife" else "BookLife(DEBUG)"
            packageVersion = appVersion
            if (isReleaseBuild) {
                copyright = "Release · $releaseBuildTime"
            }

            macOS {
                bundleID = if (isReleaseBuild) "com.mdiwebma.booklife.desktop" else "com.mdiwebma.booklife.desktop.debug"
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
                // MSI 덮어쓰기(인플레이스 업그레이드)용 고정 UpgradeCode — 이후 절대 변경하지 말 것
                upgradeUuid = "7c6fcecd-a113-472f-8a42-73d8b7dff3a6"
                iconFile.set(project.file("src/main/resources/app_icon.ico"))
            }

            linux {
                iconFile.set(project.file("src/main/resources/app_icon.png"))
            }
        }
    }
}

val releaseOutputDir = rootProject.layout.projectDirectory.dir("output")
val releaseRepoUrl = "https://github.com/dajkim76/BookLifeDesktop"

data class ReleaseAppcastSpec(
    val taskName: String,
    val extension: String,
    val urlFieldName: String,
    val manifestFileName: String,
)

listOf(
    ReleaseAppcastSpec("packageReleaseDmg", "dmg", "dmgUrl", "appcast_mac.json"),
    ReleaseAppcastSpec("packageReleaseMsi", "msi", "msiUrl", "appcast_win.json"),
).forEach { spec ->
    val srcDirProvider = layout.buildDirectory.dir("compose/binaries/main-release/${spec.extension}")
    val outDir = releaseOutputDir.asFile
    val version = appVersion
    val repoUrl = releaseRepoUrl
    val ext = spec.extension
    val urlFieldName = spec.urlFieldName
    val manifestFileName = spec.manifestFileName
    tasks.matching { it.name == spec.taskName }.configureEach {
        doLast {
            val srcDir = srcDirProvider.get().asFile
            if (!srcDir.exists()) return@doLast
            outDir.mkdirs()
            val copied = srcDir.listFiles { file -> file.isFile && file.extension.equals(ext, ignoreCase = true) }
                ?.map { artifact ->
                    val dest = outDir.resolve(artifact.name)
                    artifact.copyTo(dest, overwrite = true)
                    dest
                }
                .orEmpty()
            val primary = copied.maxByOrNull { it.lastModified() } ?: return@doLast
            val digest = MessageDigest.getInstance("SHA-256")
            primary.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            fun escJson(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            val downloadUrl = "$repoUrl/releases/download/v$version/${primary.name}"
            outDir.resolve(manifestFileName).writeText(
                """
                {
                  "version": "${escJson(version)}",
                  "$urlFieldName": "${escJson(downloadUrl)}",
                  "sha256": "$sha256",
                  "notes": ""
                }
                """.trimIndent() + "\n"
            )
        }
    }
}