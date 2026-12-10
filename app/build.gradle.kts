plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}


// Keep generated build intermediates outside Dropbox/OneDrive synced project folders.
// Gradle 9 + Java 25 can fail while snapshotting packaged resources when sync clients
// lock or virtualize files under app/build. java.io.tmpdir is local and unsynchronised.
layout.buildDirectory.set(file("${System.getProperty("java.io.tmpdir")}/StoKaret_1.6.34_build/app"))

android {
    namespace = "cz.stokaret.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "cz.stokaret.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 79
        versionName = "1.6.34"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }



    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Android runtime variant; keep the JRE variant on the build-tool classpath.
    constraints {
        implementation("com.google.guava:guava:33.7.2-android") {
            because("CVE-2026-102554: patched Android variant")
        }
    }
    implementation("androidx.camera:camera-core:1.7.0")
    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")

    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    implementation("com.google.zxing:core:3.5.4")
}

// Report resolved build-tool versions and fail if a targeted dependency is
// differs from the configured security version. Inspect Android runtime separately.
tasks.register("verifyBuildSecurity") {
    group = "verification"
    description = "Inspect resolved Lint and buildscript dependencies"
    doLast {
        val floors = mapOf(
            "org.bouncycastle:bcprov-jdk18on" to "1.87",
            "org.bouncycastle:bcpkix-jdk18on" to "1.87",
            "org.bouncycastle:bcutil-jdk18on" to "1.87",
            "com.google.guava:guava" to "33.7.2-jre",
            "org.apache.commons:commons-lang3" to "3.18.0",
            "org.apache.httpcomponents:httpclient" to "4.5.14"
        )
        val inspected = listOfNotNull(rootProject.buildscript.configurations.findByName("classpath"),
            project.buildscript.configurations.findByName("classpath")) +
            project.configurations.filter { it.isCanBeResolved && it.name.contains("lint", ignoreCase = true) }
        val mismatches = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        inspected.filter { it.isCanBeResolved }.forEach { config ->
            println("Security inspection: ${config.name}")
            config.incoming.resolutionResult.allComponents.forEach { component ->
                val id = component.moduleVersion ?: return@forEach
                val key = "${id.group}:${id.name}"
                val expected = floors[key]
                if (expected != null) {
                    seen.add(key)
                    println("  $key:${id.version} (expected $expected)")
                    if (id.version != expected) mismatches.add("$key:${id.version} in ${config.name}")
                }
            }
            val unresolved = config.incoming.resolutionResult.allDependencies.filterIsInstance<org.gradle.api.artifacts.result.UnresolvedDependencyResult>()
            unresolved.forEach { mismatches.add("Unresolved: ${it.requested} in ${config.name}") }
        }
        println("Not observed in inspected build configurations: ${floors.keys - seen}")
        listOf("debugRuntimeClasspath", "releaseRuntimeClasspath").forEach { configName ->
            val config = project.configurations.getByName(configName)
            val result = config.incoming.resolutionResult
            val guava = result.allComponents.mapNotNull { it.moduleVersion }
                .filter { it.group == "com.google.guava" && it.name == "guava" }
            println("Security inspection: $configName Guava: $guava")
            if (guava.isEmpty() || guava.any { it.version != "33.7.2-android" }) {
                mismatches.add("Expected Guava 33.7.2-android in $configName; found $guava")
            }
            result.allDependencies.filterIsInstance<org.gradle.api.artifacts.result.UnresolvedDependencyResult>()
                .forEach { mismatches.add("Unresolved: ${it.requested} in $configName") }
        }
        check(mismatches.isEmpty()) { "Build security verification failed: ${mismatches.joinToString()}" }
    }
}
