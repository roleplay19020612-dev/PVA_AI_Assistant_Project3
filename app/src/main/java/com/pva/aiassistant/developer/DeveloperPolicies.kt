package com.pva.aiassistant.developer

/** Strict command planner: produces fixed argument vectors; it does not launch processes. */
object TermuxCommandPolicy {
    enum class Action { INSPECT_PROJECT, GRADLE_ASSEMBLE_DEBUG, GRADLE_UNIT_TEST, GRADLE_LINT }
    data class Command(val executable: String, val arguments: List<String>, val workingDirectory: String, val requiresApproval: Boolean)

    fun plan(action: Action, projectDirectory: String): Command {
        require(projectDirectory.isNotBlank())
        val root = java.io.File(projectDirectory).canonicalFile
        require(root.isDirectory) { "Рабочая папка проекта не существует" }
        return when (action) {
            Action.INSPECT_PROJECT -> Command("/data/data/com.termux/files/usr/bin/find", listOf(".", "-maxdepth", "3", "-type", "f"), root.path, false)
            Action.GRADLE_ASSEMBLE_DEBUG -> Command("/system/bin/sh", listOf("./gradlew", "--no-daemon", ":app:assembleDebug"), root.path, true)
            Action.GRADLE_UNIT_TEST -> Command("/system/bin/sh", listOf("./gradlew", "--no-daemon", ":app:testDebugUnitTest"), root.path, true)
            Action.GRADLE_LINT -> Command("/system/bin/sh", listOf("./gradlew", "--no-daemon", ":app:lintDebug"), root.path, true)
        }
    }
}

/** Only a proposal gate; a future Termux bridge must enforce this again on-device. */
object DeveloperSafetyPolicy {
    fun mayModifyOriginalFiles(): Boolean = false
    fun mayRunUnknownShellText(): Boolean = false
    fun mayInstallArtifactsWithoutApproval(): Boolean = false
    fun requiresBackupBeforeWrite(): Boolean = true
    fun maxCommandOutputBytes(): Int = 256 * 1024
    fun maxCommandDurationSeconds(): Int = 300
}
