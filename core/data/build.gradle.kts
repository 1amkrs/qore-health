plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
}

kotlin {
    jvmToolchain(17)
}

sqldelight {
    databases {
        create("QoreDatabase") {
            packageName.set("com.qorehealth.core.data.db")
        }
    }
}

dependencies {
    api(project(":core:domain"))
    api(libs.sqldelight.runtime)
    api(libs.sqldelight.coroutines)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqldelight.jvm.driver)
}
