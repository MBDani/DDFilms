package com.merino.ddfilms.model

object ReviewReport {

    const val COLLECTION_REPORTS = "reports"
    const val MAX_REASON_LENGTH = 300

    fun buildReportPayload(
        reporterUid: String,
        reviewId: String,
        authorUid: String,
        reason: String?,
        timestamp: Any
    ): Map<String, Any> {
        require(reporterUid.isNotBlank()) { "reporterUid must not be blank" }
        require(reviewId.isNotBlank()) { "reviewId must not be blank" }
        require(authorUid.isNotBlank()) { "authorUid must not be blank" }
        require(reporterUid != authorUid) { "Users cannot report their own reviews" }

        val sanitizedReason = reason?.trim()?.take(MAX_REASON_LENGTH) ?: ""
        return mapOf(
            "reporterUid" to reporterUid,
            "reviewId" to reviewId,
            "authorUid" to authorUid,
            "reason" to sanitizedReason,
            "createdAt" to timestamp
        )
    }
}
