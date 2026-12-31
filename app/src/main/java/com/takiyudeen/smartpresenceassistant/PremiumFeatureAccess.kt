package com.takiyudeen.smartpresenceassistant

/**
 * Central catalogue for optional Premium enhancements.
 * The current app-first phase has no trusted entitlement source yet.
 * Never use a locally stored flag to grant real Premium access.
 * The backend phase must supply a server-verified membership snapshot.
 */
enum class PremiumFeature {
    ADVANCED_SCHEDULING,
    EXTENDED_ACTIVITY_HISTORY,
    MULTIPLE_MESSAGE_TEMPLATES,
    PRODUCTIVITY_INSIGHTS,
    CALL_ASSISTANCE,
    SMS_ASSISTANCE,
    CALL_SMS_REPORTS,
    ADVANCED_TASK_MANAGER,
    EXPANDED_TASK_CAPACITY,
    ADVANCED_REMINDER_SEQUENCES,
    MISSED_TASK_RECOVERY,
    TASK_BREAKDOWN,
    TASK_FOCUS_TOOLS,
    WORKLOAD_INSIGHTS
}

enum class MembershipAccessStatus {
    FREE,
    TRIAL,
    ACTIVE,
    EXPIRED,
    UNVERIFIED
}

data class PremiumAccessSnapshot(
    val status: MembershipAccessStatus = MembershipAccessStatus.UNVERIFIED,
    val verifiedByServer: Boolean = false
) {
    fun canAccess(feature: PremiumFeature): Boolean {
        // Premium features remain locked unless an active/trial entitlement
        // has been verified by the trusted backend.
        return verifiedByServer &&
            (status == MembershipAccessStatus.TRIAL || status == MembershipAccessStatus.ACTIVE)
    }
}

data class PremiumFeatureInfo(
    val feature: PremiumFeature,
    val title: String,
    val description: String
)

object PremiumFeatureCatalogue {
    val plannedFeatures = listOf(
        PremiumFeatureInfo(
            PremiumFeature.ADVANCED_SCHEDULING,
            "Advanced scheduling",
            "More flexible schedule controls and advanced recurring options."
        ),
        PremiumFeatureInfo(
            PremiumFeature.EXTENDED_ACTIVITY_HISTORY,
            "Extended activity history",
            "Keep a longer history of presence and call-assistant activity."
        ),
        PremiumFeatureInfo(
            PremiumFeature.MULTIPLE_MESSAGE_TEMPLATES,
            "Multiple message templates",
            "Save and switch between different follow-up message templates."
        ),
        PremiumFeatureInfo(
            PremiumFeature.PRODUCTIVITY_INSIGHTS,
            "Productivity insights",
            "Review useful summaries of focus sessions and daily availability."
        ),
        PremiumFeatureInfo(
            PremiumFeature.CALL_ASSISTANCE,
            "Call assistance",
            "Use supported call-screening assistance while your availability mode is active."
        ),
        PremiumFeatureInfo(
            PremiumFeature.SMS_ASSISTANCE,
            "SMS assistance",
            "Access supported follow-up message assistance and advanced message preferences."
        ),
        PremiumFeatureInfo(
            PremiumFeature.CALL_SMS_REPORTS,
            "Call and message reports",
            "Review extended call-screening and message-assistance activity history."
        ),
        PremiumFeatureInfo(
            PremiumFeature.ADVANCED_TASK_MANAGER,
            "Full Smart Task Manager",
            "Unlock advanced planning tools and expanded task-management capabilities."
        ),
        PremiumFeatureInfo(
            PremiumFeature.EXPANDED_TASK_CAPACITY,
            "Expanded task capacity",
            "Manage more than the Free plan's three active tasks."
        ),
        PremiumFeatureInfo(
            PremiumFeature.ADVANCED_REMINDER_SEQUENCES,
            "Advanced reminder sequences",
            "Schedule multiple reminders before a task deadline."
        ),
        PremiumFeatureInfo(
            PremiumFeature.MISSED_TASK_RECOVERY,
            "Advanced missed-task recovery",
            "Use additional recovery options to reorganise missed work."
        ),
        PremiumFeatureInfo(
            PremiumFeature.TASK_BREAKDOWN,
            "Task breakdown",
            "Break large tasks into individually checkable steps."
        ),
        PremiumFeatureInfo(
            PremiumFeature.TASK_FOCUS_TOOLS,
            "Advanced task-to-Focus tools",
            "Connect tasks with richer focus-session planning and tracking."
        ),
        PremiumFeatureInfo(
            PremiumFeature.WORKLOAD_INSIGHTS,
            "Workload insights",
            "Review workload patterns and extended planning insights."
        )
    )
}
