package com.github.iderestarter

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import java.io.File

/**
 * Starts the restart endpoint when the first project opens and writes a port file
 * so external tools know which port to call.
 */
class RestartEndpointStartupActivity : ProjectActivity {

    private val log = logger<RestartEndpointStartupActivity>()

    override suspend fun execute(project: Project) {
        val service = ApplicationManager.getApplication().getService(RestartEndpointService::class.java)
        service.start()
        writePortFile(service.port)
    }

    private fun writePortFile(port: Int) {
        try {
            val dir = File(System.getProperty("user.home"), ".ide-restarter")
            dir.mkdirs()
            val portFile = File(dir, "port")
            portFile.writeText(port.toString())
            log.info("Wrote port file: $portFile ($port)")
        } catch (e: Exception) {
            log.warn("Failed to write port file", e)
        }
    }
}
