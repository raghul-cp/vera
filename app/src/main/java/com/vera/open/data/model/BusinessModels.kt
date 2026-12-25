package com.vera.open.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ReviewStatus {
    PENDING,
    APPROVED,
    POSTED
}

@Serializable
enum class InquiryIntent {
    HOURS,
    PRICING,
    BOOKING,
    ESCALATION,
    GENERAL
}

@Serializable
enum class PostStatus {
    DRAFT,
    SCHEDULED,
    PUBLISHED
}

@Serializable
enum class ChatRole {
    USER,
    ASSISTANT,
    SYSTEM
}

@Serializable
data class CustomerReview(
    val id: String,
    val author: String,
    val rating: Int,
    val comment: String,
    val platform: String,
    val timestampLabel: String,
    val status: ReviewStatus = ReviewStatus.PENDING,
    val aiDraftReply: String = "",
    val postedReply: String = ""
)

@Serializable
data class CustomerInquiry(
    val id: String,
    val customerName: String,
    val channel: String,
    val message: String,
    val timestampLabel: String,
    val intent: InquiryIntent,
    val aiDraftReply: String,
    val resolved: Boolean = false,
    val needsEscalation: Boolean = false
)

@Serializable
data class CampaignPost(
    val id: String,
    val title: String,
    val caption: String,
    val offerTag: String,
    val status: PostStatus = PostStatus.DRAFT,
    val scheduledFor: String = "Today, 6:00 PM",
    val brightnessAdjust: Float = 0.08f,
    val contrastAdjust: Float = 1.12f,
    val saturationAdjust: Float = 1.10f,
    val photoUri: String? = null
)

@Serializable
data class OptimizationCheck(
    val id: String,
    val title: String,
    val detail: String,
    val points: Int,
    val completed: Boolean
)

@Serializable
data class BusinessProfile(
    val name: String,
    val category: String,
    val address: String,
    val hours: String,
    val phone: String,
    val description: String,
    val categories: List<String>,
    val checks: List<OptimizationCheck>
) {
    val aiSearchScore: Int
        get() {
            val total = checks.sumOf { it.points }.coerceAtLeast(1)
            val earned = checks.filter { it.completed }.sumOf { it.points }
            return ((earned * 100f) / total).toInt().coerceIn(0, 100)
        }
}

@Serializable
data class BusinessInsight(
    val id: String,
    val title: String,
    val metricValue: String,
    val deltaLabel: String,
    val detail: String,
    val actionLabel: String
)

@Serializable
data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val timestampLabel: String,
    val executedActions: List<String> = emptyList(),
    val providerLabel: String = "Local AI"
)
