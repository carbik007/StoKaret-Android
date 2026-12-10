pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "StoKaret"
include(":app")

// Apply before project evaluation, including AGP-created Lint configurations.
// Keep these overrides out of application runtime configurations.
val securityBuildVersions = listOf(
    "org.bouncycastle:bcprov-jdk18on:1.87",
    "org.bouncycastle:bcpkix-jdk18on:1.87",
    "org.bouncycastle:bcutil-jdk18on:1.87",
    "com.google.guava:guava:33.7.2-jre",
    "org.jdom:jdom2:2.0.6.1",
    "org.bitbucket.b_c:jose4j:0.9.6",
    "org.apache.commons:commons-lang3:3.18.0",
    "org.apache.httpcomponents:httpclient:4.5.14"
)

gradle.beforeProject {
    buildscript.configurations.configureEach {
        if (name == "classpath") {
            resolutionStrategy.force(*securityBuildVersions.toTypedArray())
        }
    }
    configurations.configureEach {
        if (name.contains("lint", ignoreCase = true)) {
            resolutionStrategy.force(*securityBuildVersions.toTypedArray())
        }
    }
}
