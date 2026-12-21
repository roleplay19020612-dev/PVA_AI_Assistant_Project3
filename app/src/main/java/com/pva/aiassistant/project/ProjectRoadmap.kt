package com.pva.aiassistant.project

/** Source-preparation roadmap. Phone-side AndroidIDE/Termux build and runtime checks are a separate gate. */
object ProjectRoadmap {
    const val TOTAL = 40
    const val SOURCE_PREPARED = 40
    const val REMAINING = TOTAL - SOURCE_PREPARED
    const val DEVICE_VERIFIED = false
    val completedStages = (1..SOURCE_PREPARED).toList()
    val remainingStages = emptyList<Int>()
    val nextBatch = emptyList<Pair<String, Boolean>>()
    const val NEXT_ACTION = "Start phone-side preflight and first AndroidIDE debug build"
}
