package com.pva.aiassistant.runtime

/** Conservative resource policy for mid-range Android devices; values are guidance, not a benchmark. */
object ModelResourcePolicy {
    data class DeviceSnapshot(val availableMemoryMb: Long, val freeStorageMb: Long, val thermalStatus: Int?)
    data class Decision(val maxContextTokens: Int, val recommendedThreads: Int, val allowLoad: Boolean, val reason: String)

    fun evaluate(snapshot: DeviceSnapshot, cpuCores: Int): Decision {
        val cores = cpuCores.coerceIn(2, 8)
        if (snapshot.availableMemoryMb < 900) return Decision(512, 2, false, "Мало свободной оперативной памяти; освободите память и повторите проверку")
        if (snapshot.freeStorageMb < 1_024) return Decision(512, 2, false, "Нужно не менее 1 ГБ свободного места для безопасной подготовки модели")
        if (snapshot.thermalStatus != null && snapshot.thermalStatus >= 4) return Decision(512, 2, false, "Устройство перегрето; загрузка модели временно отложена")
        val context = when {
            snapshot.availableMemoryMb >= 3_500 -> 2_048
            snapshot.availableMemoryMb >= 2_000 -> 1_024
            else -> 512
        }
        return Decision(context, (cores - 1).coerceIn(2, 4), true, "Режим ограниченных ресурсов; фактическая скорость зависит от модели и квантования")
    }
}
