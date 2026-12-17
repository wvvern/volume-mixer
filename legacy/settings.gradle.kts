pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.architectury.dev/")
        maven("https://maven.fabricmc.net")
        maven("https://maven.minecraftforge.net/")
        maven("https://repo.spongepowered.org/maven/")
        maven("https://repo.essential.gg/repository/maven-releases/")
    }
    resolutionStrategy {
        eachPlugin {
            when (requested.id.id) {
                "gg.essential.loom" -> useModule("gg.essential:architectury-loom:${requested.version}")
            }
        }
    }
}

plugins {
    // Pinned to 0.8.0 for Gradle 8.8 (modern/ runs Gradle 9 with 1.0.0).
    id("org.gradle.toolchains.foojay-resolver-convention") version ("0.8.0")
}

rootProject.name = "volumemixer-legacy"

// Keep this as the first listOf in the file and on one line (parsed by tools/project.py).
for (mc in listOf("1.8.9", "1.12.2")) {
    include(mc)
    project(":$mc").apply {
        projectDir = file("versions/$mc")
        buildFileName = "../../version.gradle.kts"
    }
}

// Harness runs (-Pharness) compile harness-sources.txt into build-harness/
// alongside release outputs in build/, avoiding recompiles when switching modes.
val includeHarness = "harness" in gradle.startParameter.projectProperties
// With one cache for both, Gradle forgets which files in build/ are its own, and deleted classes stay there and ship.
if (includeHarness != (gradle.startParameter.projectCacheDir?.name == ".gradle-harness")) {
    throw GradleException("--project-cache-dir .gradle-harness goes with -Pharness, and only with it")
}
gradle.beforeProject {
    extra["includeHarness"] = includeHarness
    if (includeHarness && parent != null) layout.buildDirectory.set(file("build-harness"))
}
