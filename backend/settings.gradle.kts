// Backend build of VERA next. Plugins and dependencies come only from the official
// repositories; versions are fixed in gradle/libs.versions.toml and verified by checksum
// (gradle/verification-metadata.xml).
//
// First the mirror of Maven Central in Google Cloud Storage, then the originals: GitHub runners
// share addresses, and Maven Central answers 429 Too Many Requests when a build has to fetch many
// artifacts (for example after a dependency update). The mirror holds the same files; the
// checksums in gradle/verification-metadata.xml refuse any other content, whatever the source.

/** Mirror of Maven Central in Google Cloud Storage. */
val mavenCentralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

pluginManagement {
    repositories {
        // Plugin markers only from the Plugin Portal: Maven Central publishes them with other
        // content, and their checksums come from the portal.
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            name = "MavenCentralMirror"
            content { excludeModuleByRegex(".*", ".*\\.gradle\\.plugin") }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        maven(mavenCentralMirror) { name = "MavenCentralMirror" }
        mavenCentral()
    }
}

rootProject.name = "vera-next"
