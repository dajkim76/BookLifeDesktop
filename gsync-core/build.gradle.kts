plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    jvmToolchain(17)
}

// BookLine 저장소의 순수 JVM :gsync-core 소스를 코드 수정 없이 직접 참조한다.
sourceSets {
    main {
        kotlin.srcDir("../../BookLine/gsync-core/src/main/kotlin")
    }
    test {
        kotlin.srcDir("../../BookLine/gsync-core/src/test/kotlin")
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqlite.jdbc)
}
