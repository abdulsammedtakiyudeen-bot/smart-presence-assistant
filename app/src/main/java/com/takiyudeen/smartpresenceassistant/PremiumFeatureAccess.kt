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
    PRODUCTIVITY_INSIGHTS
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
        )
    )
}
