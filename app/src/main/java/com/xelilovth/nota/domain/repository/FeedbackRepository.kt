package com.xelilovth.nota.domain.repository

enum class FeedbackCategory(val apiValue: String) {
    IDEA("idea"),
    COMPLAINT("complaint"),
    BUG("bug"),
    OTHER("other"),
}

enum class FeedbackResult {
    SENT,
    RATE_LIMITED,
    FAILED,
}

interface FeedbackRepository {
    /** Sends a message to the developer (nota-web /api/feedback, forwarded to Telegram). */
    suspend fun send(category: FeedbackCategory, message: String, contact: String): FeedbackResult
}
