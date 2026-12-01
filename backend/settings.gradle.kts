// Backend build of VERA next. Plugins and dependencies come only from the official
// repositories; versions are fixed in gradle/libs.versions.toml and verified by checksum
// (gradle/verification-metadata.xml).

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "vera-next"
