package com.railfinder.domain.model

/**
 * Pure Kotlin domain models for Rail Finder.
 * Zero Android/Compose UI dependencies are allowed in this package.
 */

enum class StationStatus {
    DEPARTED,
    CURRENT,
    APPROACHING,
    UPCOMING
}

/**
 * Exact color tokens for the four supported Indian Railways liveries.
 * Colors are stored as 0xAARRGGBB Long values to keep domain pure Kotlin.
 */
enum class TrainLivery(
    val displayName: String,
    val primaryColorHex: Long,
    val secondaryColorHex: Long,
    val accentColorHex: Long?,
    val surfaceColorHex: Long,
    val glassColorHex: Long?,
    val roofColorHex: Long?,
    val nightGlowHex: Long,
    val primaryHexLabel: String,
    val secondaryHexLabel: String,
    val nightGlowHexLabel: String
) {
    /**
     * White #F5F7FA, Royal Blue #123B8A, Glass #181E26, Night Glow #E8F4FF
     */
    VANDE_BHARAT(
        displayName = "Vande Bharat",
        primaryColorHex = 0xFF123B8A,
        secondaryColorHex = 0xFFF5F7FA,
        accentColorHex = null,
        surfaceColorHex = 0xFFF5F7FA,
        glassColorHex = 0xFF181E26,
        roofColorHex = null,
        nightGlowHex = 0xFFE8F4FF,
        primaryHexLabel = "#123B8A",
        secondaryHexLabel = "#F5F7FA",
        nightGlowHexLabel = "#E8F4FF"
    ),

    /**
     * Saffron #F28C18, Gold #F9C53A, Burnt Orange #C85A0E, Roof #E6E8EB, Night Glow #FFE4B5
     */
    TEJAS_RAJDHANI(
        displayName = "Tejas Rajdhani",
        primaryColorHex = 0xFFF28C18,
        secondaryColorHex = 0xFFF9C53A,
        accentColorHex = 0xFFC85A0E,
        surfaceColorHex = 0xFFE6E8EB,
        glassColorHex = null,
        roofColorHex = 0xFFE6E8EB,
        nightGlowHex = 0xFFFFE4B5,
        primaryHexLabel = "#F28C18",
        secondaryHexLabel = "#F9C53A",
        nightGlowHexLabel = "#FFE4B5"
    ),

    /**
     * Sky Blue #3A9AD9, Metallic Grey #9AA3AC, Roof #B4BCC4, Night Glow #DCEEFF
     */
    SHATABDI(
        displayName = "Shatabdi",
        primaryColorHex = 0xFF3A9AD9,
        secondaryColorHex = 0xFF9AA3AC,
        accentColorHex = null,
        surfaceColorHex = 0xFFB4BCC4,
        glassColorHex = null,
        roofColorHex = 0xFFB4BCC4,
        nightGlowHex = 0xFFDCEEFF,
        primaryHexLabel = "#3A9AD9",
        secondaryHexLabel = "#9AA3AC",
        nightGlowHexLabel = "#DCEEFF"
    ),

    /**
     * Royal Maroon #63101B, Gold #E6C567, Roof #C8C3B8, Night Glow #FFD97D
     */
    MAHARAJAS_EXPRESS(
        displayName = "Maharajas' Express",
        primaryColorHex = 0xFF63101B,
        secondaryColorHex = 0xFFE6C567,
        accentColorHex = null,
        surfaceColorHex = 0xFFC8C3B8,
        glassColorHex = null,
        roofColorHex = 0xFFC8C3B8,
        nightGlowHex = 0xFFFFD97D,
        primaryHexLabel = "#63101B",
        secondaryHexLabel = "#E6C567",
        nightGlowHexLabel = "#FFD97D"
    )
}

/**
 * Single station stop or corridor waypoint along a [TrainRoute].
 */
data class StationStop(
    val name: String,
    val code: String,
    val scheduledTime: String,
    val actualTime: String,
    val delayMinutes: Int,
    val platform: String,
    val distanceKm: Int,
    val status: StationStatus,
    val day: Int = 1,
    val haltMinutes: Int = 0,
    val isCommercialHalt: Boolean = true
)

/**
 * Complete route metadata and live stop list for a tracked train.
 */
data class TrainRoute(
    val trainNumber: String,
    val trainName: String,
    val livery: TrainLivery,
    val originCode: String,
    val destinationCode: String,
    val operatingDays: String,
    val totalDuration: String,
    val avgSpeedKmph: Int,
    val stops: List<StationStop>,
    val liveSpeedKmph: Float? = null,
    val statusText: String? = null,
    val liveStatus: String? = null,
    val speedBasis: String? = null,
    val progressPercent: Float? = null,
    val segmentProgressFraction: Float? = null,
    val freshnessLabel: String? = null,
    val lastReportedAt: String? = null,
    val isLive: Boolean = false
) {
    val totalDistanceKm: Int
        get() = stops.lastOrNull()?.distanceKm ?: 0

    val effectiveSpeedKmph: Float
        get() = (liveSpeedKmph ?: avgSpeedKmph.toFloat()).coerceAtLeast(0f)

    val currentStopIndex: Int
        get() = stops.indexOfFirst { it.status == StationStatus.CURRENT }
            .takeIf { it >= 0 }
            ?: stops.indexOfFirst { it.status == StationStatus.APPROACHING }
                .takeIf { it >= 0 }
            ?: 0

    val previousStop: StationStop?
        get() = stops.getOrNull(currentStopIndex - 1)

    val currentStop: StationStop?
        get() = stops.getOrNull(currentStopIndex)

    val approachingStop: StationStop?
        get() = stops.firstOrNull { it.status == StationStatus.APPROACHING }
            ?: stops.getOrNull(currentStopIndex + 1)

    val progressFraction: Float
        get() {
            progressPercent?.let { return (it / 100f).coerceIn(0f, 1f) }
            val total = totalDistanceKm.takeIf { it > 0 } ?: return 0f
            val current = currentStop?.distanceKm ?: 0
            return (current.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
}
