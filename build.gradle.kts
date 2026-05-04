import java.util.zip.ZipInputStream

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.21"
    id("org.jetbrains.intellij.platform") version "2.14.0"
}

group = "com.github.ide-restarter"
version = (System.getenv("PLUGIN_VERSION")?.takeIf { it.isNotBlank() }) ?: "0.0.0-SNAPSHOT"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2024.2.3")
        pluginVerifier()
    }
}

kotlin {
    jvmToolchain(21)
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "242"
            untilBuild = "261.*"
        }
        System.getenv("CHANGELOG_FILE")?.takeIf { it.isNotBlank() }?.let { path ->
            val f = file(path)
            if (f.exists()) changeNotes = providers.provider { f.readText() }
        }
    }
    pluginVerification {
        ides {
            create(org.jetbrains.intellij.platform.gradle.IntelliJPlatformType.IntellijIdea, "2025.3")
        }
        failureLevel = listOf(
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS,
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.INTERNAL_API_USAGES,
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.INVALID_PLUGIN,
            org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask.FailureLevel.MISSING_DEPENDENCIES,
        )
    }
    buildSearchableOptions = false
}

tasks.register("deployToMainIde") {
    group = "deployment"
    description = "Builds the plugin ZIP and installs it into the running IDE's plugin directory."
    dependsOn("buildPlugin")
    doLast {
        val distDir = layout.buildDirectory.dir("distributions").get().asFile
        val latestZip = distDir.listFiles()
            ?.filter { it.extension == "zip" }
            ?.maxByOrNull { it.lastModified() }
            ?: error("No ZIP found in $distDir — build failed?")

        logger.lifecycle("📦 ZIP: ${latestZip.name}")

        val installDir = detectPluginInstallDir()
        logger.lifecycle("📂 Target: $installDir")
        if (installDir.exists()) installDir.deleteRecursively()
        ZipInputStream(latestZip.inputStream()).use { zis: ZipInputStream ->
            var entry = zis.nextEntry
            while (entry != null) {
                val dest = File(installDir.parentFile, entry.name)
                if (entry.isDirectory) dest.mkdirs()
                else {
                    dest.parentFile.mkdirs(); dest.outputStream().use { zis.copyTo(it) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        logger.lifecycle("✅ Plugin deployed to $installDir")
        logger.lifecycle("⚠️  Restart IntelliJ to apply the new version.")
    }
}

/** Finds (or creates) the plugin install directory for first-time and subsequent installs. */
fun detectPluginInstallDir(): File {
    val home = System.getProperty("user.home")
    val pluginName = "ide-restarter"

    fun ideaDirs(base: File): List<File> =
        (base.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it.name.startsWith("IntelliJIdea") }
            .sortedByDescending { it.name }

    // 1. Toolbox per-IDE data dir: ~/.local/share/JetBrains/IntelliJIdea*/<plugin>
    val dataBase = File(home, ".local/share/JetBrains")
    val dataDirs = if (dataBase.exists()) ideaDirs(dataBase) else emptyList()
    dataDirs.forEach { ideDir ->
        val candidate = ideDir.resolve(pluginName)
        if (candidate.exists()) return candidate
    }

    // 2. Toolbox app-level plugins: ~/.local/share/JetBrains/Toolbox/apps/.../plugins/<plugin>
    val toolboxBase = File(home, ".local/share/JetBrains/Toolbox/apps")
    if (toolboxBase.exists()) {
        toolboxBase.walkTopDown().maxDepth(3)
            .filter { it.isDirectory && it.name == "plugins" }
            .forEach { pluginsDir ->
                val candidate = File(pluginsDir, pluginName)
                if (candidate.exists()) return candidate
            }
    }

    // 3. ~/.config/JetBrains/IntelliJIdea*/plugins/<plugin>
    val configBase = File(home, ".config/JetBrains")
    val configDirs = if (configBase.exists()) ideaDirs(configBase) else emptyList()
    configDirs.forEach { ideDir ->
        val candidate = File(ideDir, "plugins/$pluginName")
        if (candidate.exists()) return candidate
    }

    // Nothing installed yet — create in the newest IDE dir we can find.
    // Prefer ~/.local/share/JetBrains/IntelliJIdea* (Toolbox per-IDE data),
    // fall back to ~/.config/JetBrains/IntelliJIdea*/plugins.
    val newInstallDir = dataDirs.firstOrNull()?.resolve(pluginName)
        ?: configDirs.firstOrNull()?.let { File(it, "plugins/$pluginName") }
        ?: error(
            "Cannot find any IntelliJIdea* directory to install into. Checked:\n" +
                    "  • ~/.local/share/JetBrains/IntelliJIdea*/\n" +
                    "  • ~/.config/JetBrains/IntelliJIdea*/plugins/\n" +
                    "Make sure IntelliJ IDEA is installed."
        )

    logger.lifecycle("📁 First install — creating $newInstallDir")
    return newInstallDir
}

tasks {
    wrapper {
        gradleVersion = "9.4.1"
    }
}
