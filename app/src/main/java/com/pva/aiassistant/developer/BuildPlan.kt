package com.pva.aiassistant.developer

/** Build/test task catalog. Actual execution is delegated to an explicitly approved device bridge. */
object BuildPlan {
    data class Step(val gradleTask: String, val purpose: String, val requiresApproval: Boolean = true)
    fun standardDebugPipeline(): List<Step> = listOf(
        Step(":app:lintDebug", "Статический анализ Android"),
        Step(":app:testDebugUnitTest", "Модульные тесты"),
        Step(":app:assembleDebug", "Сборка отладочного APK")
    )
    fun isAllowedTask(task: String): Boolean = standardDebugPipeline().any { it.gradleTask == task }
}
