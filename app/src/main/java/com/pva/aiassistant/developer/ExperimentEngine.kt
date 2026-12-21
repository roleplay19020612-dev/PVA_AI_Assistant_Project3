package com.pva.aiassistant.developer

/** Plans bounded experiments. It never executes commands or edits files. */
object ExperimentEngine {
    enum class Outcome { SUCCESS, FAILURE, INCONCLUSIVE, BLOCKED }
    data class Variant(
        val id: String,
        val description: String,
        val expectedBenefit: Double,
        val risk: Double = 0.0,
        val estimatedCost: Double = 0.0,
        val prerequisites: Set<String> = emptySet()
    )
    data class Trial(val variantId: String, val outcome: Outcome, val score: Double? = null)
    data class Policy(
        val maxTrials: Int = 5,
        val maxRisk: Double = 0.35,
        val maxCost: Double = 0.60,
        val stopAfterFailures: Int = 2,
        val requireHumanApproval: Boolean = false,
        val successThreshold: Double = 0.80
    )
    data class Decision(val next: Variant?, val stopReason: String?)

    fun chooseNext(
        variants: List<Variant>, trials: List<Trial>, availablePrerequisites: Set<String>, policy: Policy = Policy()
    ): Decision {
        require(policy.maxTrials > 0 && policy.stopAfterFailures > 0)
        require(policy.maxRisk in 0.0..1.0 && policy.maxCost in 0.0..1.0)
        require(policy.successThreshold in 0.0..1.0)
        if (policy.requireHumanApproval) return Decision(null, "Требуется подтверждение пользователя")
        if (trials.any { it.outcome == Outcome.SUCCESS && (it.score ?: 1.0) >= policy.successThreshold })
            return Decision(null, "Достигнут критерий успеха")
        if (trials.size >= policy.maxTrials) return Decision(null, "Достигнут лимит попыток")
        var failures = 0
        for (trial in trials.asReversed()) {
            if (trial.outcome != Outcome.FAILURE) break
            failures++
        }
        if (failures >= policy.stopAfterFailures) return Decision(null, "Слишком много последовательных неудач")
        val tried = trials.mapTo(mutableSetOf()) { it.variantId }
        val next = variants.asSequence()
            .filter { it.id.isNotBlank() && it.id !in tried }
            .filter { it.risk in 0.0..policy.maxRisk && it.estimatedCost in 0.0..policy.maxCost }
            .filter { availablePrerequisites.containsAll(it.prerequisites) }
            .maxByOrNull { it.expectedBenefit - it.risk * 0.7 - it.estimatedCost * 0.3 }
        return if (next == null) Decision(null, "Нет безопасных и доступных вариантов") else Decision(next, null)
    }

    fun summarize(trials: List<Trial>): Map<Outcome, Int> = Outcome.values().associateWith { outcome ->
        trials.count { it.outcome == outcome }
    }
}
