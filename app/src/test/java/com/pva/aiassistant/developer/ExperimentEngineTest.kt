package com.pva.aiassistant.developer

import org.junit.Assert.*
import org.junit.Test

class ExperimentEngineTest {
    @Test fun selectsHighestUtilityVariant() {
        val result = ExperimentEngine.chooseNext(listOf(
            ExperimentEngine.Variant("a", "safe", .7),
            ExperimentEngine.Variant("b", "better", .9)
        ), emptyList(), emptySet())
        assertEquals("b", result.next?.id)
    }
    @Test fun skipsAlreadyTriedVariants() {
        val result = ExperimentEngine.chooseNext(listOf(
            ExperimentEngine.Variant("a", "tried", .99), ExperimentEngine.Variant("b", "new", .5)
        ), listOf(ExperimentEngine.Trial("a", ExperimentEngine.Outcome.FAILURE)), emptySet())
        assertEquals("b", result.next?.id)
    }
    @Test fun rejectsRiskyAndExpensiveVariants() {
        val result = ExperimentEngine.chooseNext(listOf(
            ExperimentEngine.Variant("r", "risk", .99, risk = .9),
            ExperimentEngine.Variant("c", "cost", .99, estimatedCost = .9)
        ), emptyList(), emptySet())
        assertNull(result.next)
    }
    @Test fun respectsPrerequisites() {
        val variant = ExperimentEngine.Variant("a", "needs", .8, prerequisites = setOf("backup"))
        assertNull(ExperimentEngine.chooseNext(listOf(variant), emptyList(), emptySet()).next)
        assertEquals("a", ExperimentEngine.chooseNext(listOf(variant), emptyList(), setOf("backup")).next?.id)
    }
    @Test fun stopsAfterSuccess() {
        val result = ExperimentEngine.chooseNext(listOf(ExperimentEngine.Variant("b", "next", .9)),
            listOf(ExperimentEngine.Trial("a", ExperimentEngine.Outcome.SUCCESS, .9)), emptySet())
        assertNull(result.next)
        assertEquals("Достигнут критерий успеха", result.stopReason)
    }
    @Test fun stopsAfterConsecutiveFailures() {
        val trials = listOf(ExperimentEngine.Trial("a", ExperimentEngine.Outcome.FAILURE), ExperimentEngine.Trial("b", ExperimentEngine.Outcome.FAILURE))
        assertNull(ExperimentEngine.chooseNext(listOf(ExperimentEngine.Variant("c", "next", .9)), trials, emptySet()).next)
    }
    @Test fun requiresHumanApprovalWhenConfigured() {
        val result = ExperimentEngine.chooseNext(listOf(ExperimentEngine.Variant("a", "x", .9)), emptyList(), emptySet(),
            ExperimentEngine.Policy(requireHumanApproval = true))
        assertNull(result.next)
        assertTrue(result.stopReason!!.contains("подтверждение"))
    }
}
