package com.pva.aiassistant.developer

/** A lesson is reusable only after a reproducible successful verification. */
data class VerifiedExperience(
    val id: String,
    val problemFingerprint: String,
    val environment: String,
    val solution: String,
    val verification: String,
    val evidenceSha256: String,
    val verifiedAt: Long,
    val successCount: Int = 1
) {
    fun isReusable(): Boolean = id.isNotBlank() && problemFingerprint.isNotBlank() &&
        environment.isNotBlank() && solution.isNotBlank() && verification.isNotBlank() &&
        evidenceSha256.matches(Regex("[a-fA-F0-9]{64}")) && successCount >= 1
}
