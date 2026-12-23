package com.railfinder.data

import com.railfinder.BuildConfig
import com.railfinder.data.remote.LiveTrainData
import com.railfinder.data.remote.RailCoreApi
import com.railfinder.data.remote.RailCoreClient
import com.railfinder.data.remote.RailCoreFreshness
import com.railfinder.data.remote.RailCoreStation
import com.railfinder.domain.model.StationStatus
import com.railfinder.domain.model.StationStop
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

/**
 * Outcome returned by [LiveTrainRepository.fetchLiveTrain].
 */
sealed class LiveTrainResult {
    data class Live(
        val route: TrainRoute,
        val freshnessText: String,
        val retrievedAtEpochMs: Long
    ) : LiveTrainResult()

    data class OfflineFallback(
        val route: TrainRoute,
        val reason: String,
        val isApiKeyMissing: Boolean = false
    ) : LiveTrainResult()

    data class Error(
        val message: String,
        val errorCode: String? = null,
        val fallbackRoute: TrainRoute? = null
    ) : LiveTrainResult()
}

/**
 * Repository connecting live Indian Railways telemetry from RailCore v1 with
 * automatic fallback to [MockTrainRepository] when offline or when no API key is configured.
 */
class LiveTrainRepository(
    private val api: RailCoreApi = RailCoreClient.api,
    private val apiKeyProvider: () -> String = { BuildConfig.RAILCORE_API_KEY }
) {

    suspend fun fetchLiveTrain(trainNumber: String): LiveTrainResult {
        val cleanNumber = trainNumber.trim().uppercase(Locale.ROOT)
        val mockRoute = MockTrainRepository.getRouteByNumber(cleanNumber)

        if (cleanNumber.isEmpty() || !TRAIN_NUMBER_REGEX.matches(cleanNumber)) {
            if (mockRoute != null) {
                return LiveTrainResult.OfflineFallback(
                    route = mockRoute.copy(freshnessLabel = "Offline sample", isLive = false),
                    reason = "Showing offline heritage route sample"
                )
            }
            return LiveTrainResult.Error(
                message = "Enter a valid 4–6 character train number (e.g. 22301, 12951).",
                errorCode = "INVALID_INPUT"
            )
        }

        val apiKey = apiKeyProvider().trim()
        if (apiKey.isEmpty()) {
            return if (mockRoute != null) {
                LiveTrainResult.OfflineFallback(
                    route = mockRoute.copy(freshnessLabel = "Offline sample", isLive = false),
                    reason = "No RailCore API key — showing offline demo data",
                    isApiKeyMissing = true
                )
            } else {
                LiveTrainResult.Error(
                    message = "Add RAILCORE_API_KEY to fetch live data for train $cleanNumber.",
                    errorCode = "MISSING_API_KEY"
                )
            }
        }

        return try {
            val response = api.getLiveTrain(cleanNumber)
            if (response.isSuccessful) {
                val envelope = response.body()
                val payload = envelope?.data
                if (envelope?.success == true && payload != null) {
                    val mapped = mapLivePayloadToRoute(payload, cleanNumber)
                    LiveTrainResult.Live(
                        route = mapped,
                        freshnessText = mapped.freshnessLabel ?: "Updated just now",
                        retrievedAtEpochMs = System.currentTimeMillis()
                    )
                } else {
                    val apiError = envelope?.error
                    LiveTrainResult.Error(
                        message = friendlyErrorMessage(
                            code = apiError?.code,
                            serverMessage = apiError?.message,
                            httpCode = response.code(),
                            trainNumber = cleanNumber
                        ),
                        errorCode = apiError?.code,
                        fallbackRoute = mockRoute?.copy(freshnessLabel = "Offline sample", isLive = false)
                    )
                }
            } else {
                val parsedError = RailCoreClient.parseErrorEnvelope(response.errorBody()?.string())
                LiveTrainResult.Error(
                    message = friendlyErrorMessage(
                        code = parsedError?.code,
                        serverMessage = parsedError?.message,
                        httpCode = response.code(),
                        trainNumber = cleanNumber
                    ),
                    errorCode = parsedError?.code ?: "HTTP_${response.code()}",
                    fallbackRoute = mockRoute?.copy(freshnessLabel = "Offline sample", isLive = false)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            if (mockRoute != null) {
                LiveTrainResult.OfflineFallback(
                    route = mockRoute.copy(freshnessLabel = "Offline fallback", isLive = false),
                    reason = "Offline — showing cached sample for $cleanNumber"
                )
            } else {
                LiveTrainResult.Error(
                    message = "No internet connection. Unable to reach RailCore.",
                    errorCode = "NETWORK_ERROR"
                )
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unexpected response error"
            LiveTrainResult.Error(
                message = "Could not load live status: $msg",
                errorCode = "PARSE_OR_CLIENT_ERROR",
                fallbackRoute = mockRoute?.copy(freshnessLabel = "Offline sample", isLive = false)
            )
        }
    }

    internal fun mapLivePayloadToRoute(
        data: LiveTrainData,
        requestedTrainNumber: String
    ): TrainRoute {
        val trainNumber = data.trainNumber?.takeIf { it.isNotBlank() } ?: requestedTrainNumber
        val trainName = data.trainName?.takeIf { it.isNotBlank() } ?: "Train $trainNumber"
        val livery = detectLivery(
            trainName = trainName,
            trainType = data.trainType,
            trainTypeLabel = data.trainTypeLabel
        )

        val rawStations = data.stations.orEmpty()
        val mappedStops = mapStations(rawStations, data)

        val originCode = data.sourceStationCode?.takeIf { it.isNotBlank() }
            ?: mappedStops.firstOrNull()?.code
            ?: "---"
        val destinationCode = data.destinationStationCode?.takeIf { it.isNotBlank() }
            ?: mappedStops.lastOrNull()?.code
            ?: "---"

        val totalDistKm = data.totalDistanceKm
            ?: mappedStops.lastOrNull()?.distanceKm?.toDouble()
            ?: 0.0
        val durationMins = data.scheduledDurationMinutes
        val avgSpeedKmph = when {
            totalDistKm > 0.0 && durationMins != null && durationMins > 0 -> {
                (totalDistKm / (durationMins / 60.0)).roundToInt().coerceAtLeast(0)
            }
            data.speedKmph != null -> data.speedKmph.roundToInt().coerceAtLeast(0)
            else -> 0
        }

        val liveSpeedKmph = when {
            data.speedKmph != null -> data.speedKmph.toFloat().coerceAtLeast(0f)
            data.status.equals("AT_STATION", ignoreCase = true) ||
                data.status.equals("NOT_STARTED", ignoreCase = true) ||
                data.status.equals("COMPLETED", ignoreCase = true) -> 0f
            else -> null
        }

        val segmentProgress = computeSegmentProgress(data)
        val freshnessText = formatFreshnessLabel(data.freshness, data.lastReportedAt)
        val operatingInfo = data.journeyDate?.takeIf { it.isNotBlank() }?.let { "Run $it" }
            ?: data.trainTypeLabel?.replaceFirstChar { it.titlecase(Locale.ROOT) }
            ?: "Live Run"

        return TrainRoute(
            trainNumber = trainNumber,
            trainName = trainName,
            livery = livery,
            originCode = originCode,
            destinationCode = destinationCode,
            operatingDays = operatingInfo,
            totalDuration = formatDuration(data.scheduledDurationMinutes),
            avgSpeedKmph = avgSpeedKmph,
            stops = mappedStops,
            liveSpeedKmph = liveSpeedKmph,
            statusText = data.statusText?.takeIf { it.isNotBlank() },
            liveStatus = data.status?.takeIf { it.isNotBlank() },
            speedBasis = data.speedBasis?.takeIf { it.isNotBlank() },
            progressPercent = data.progressPercent?.toFloat()?.coerceIn(0f, 100f),
            segmentProgressFraction = segmentProgress,
            freshnessLabel = freshnessText,
            lastReportedAt = data.lastReportedAt ?: data.freshness?.lastReportedAt,
            isLive = true
        )
    }

    private fun mapStations(
        rawStations: List<RailCoreStation>,
        data: LiveTrainData
    ): List<StationStop> {
        if (rawStations.isEmpty()) return emptyList()

        val currentCode = data.currentStationCode?.trim()?.uppercase(Locale.ROOT)
        val approachingCode = data.approachingStationCode?.trim()?.uppercase(Locale.ROOT)
            ?: data.nextStop?.stationCode?.trim()?.uppercase(Locale.ROOT)

        val currentIdx = when {
            !currentCode.isNullOrEmpty() -> rawStations.indexOfFirst {
                it.stationCode?.trim()?.uppercase(Locale.ROOT) == currentCode
            }
            else -> -1
        }.takeIf { it >= 0 }
            ?: rawStations.indexOfLast { it.hasArrived == true || it.travelled == true }
                .takeIf { it >= 0 }
            ?: 0

        val approachingIdx = when {
            !approachingCode.isNullOrEmpty() -> rawStations.indexOfFirst {
                it.stationCode?.trim()?.uppercase(Locale.ROOT) == approachingCode
            }
            else -> -1
        }.takeIf { it >= 0 && it != currentIdx }
            ?: (currentIdx + 1).takeIf { it in rawStations.indices }
            ?: -1

        return rawStations.mapIndexed { index, station ->
            val status = when {
                index == currentIdx -> StationStatus.CURRENT
                index == approachingIdx -> StationStatus.APPROACHING
                index < currentIdx || station.hasDeparted == true || station.travelled == true ->
                    StationStatus.DEPARTED
                else -> StationStatus.UPCOMING
            }

            val scheduledRaw = station.scheduledArrival?.takeIf { it.isNotBlank() }
                ?: station.scheduledDeparture?.takeIf { it.isNotBlank() }
            val actualRaw = station.actualArrival?.takeIf { it.isNotBlank() }
                ?: station.eta?.takeIf { it.isNotBlank() }
                ?: station.actualDeparture?.takeIf { it.isNotBlank() }
                ?: station.etd?.takeIf { it.isNotBlank() }
                ?: scheduledRaw

            val delay = station.delayArrivalMinutes
                ?: station.delayDepartureMinutes
                ?: if (status == StationStatus.CURRENT) (data.delayMinutes ?: 0) else 0

            val code = station.stationCode?.trim()?.takeIf { it.isNotEmpty() } ?: "---"
            val name = station.stationName?.trim()?.takeIf { it.isNotEmpty() } ?: code
            val platform = station.platformNumber?.trim()?.takeIf { it.isNotEmpty() } ?: "--"
            val isCommercial = station.isStopping
                ?: !station.stopType.equals("PASSING", ignoreCase = true)

            StationStop(
                name = name,
                code = code,
                scheduledTime = formatTimeHm(scheduledRaw),
                actualTime = formatTimeHm(actualRaw),
                delayMinutes = delay,
                platform = platform,
                distanceKm = station.distanceKm?.roundToInt()?.coerceAtLeast(0) ?: 0,
                status = status,
                day = (station.day ?: 1).coerceAtLeast(1),
                haltMinutes = (station.haltMinutes ?: 0).coerceAtLeast(0),
                isCommercialHalt = isCommercial
            )
        }
    }

    private fun computeSegmentProgress(data: LiveTrainData): Float {
        if (data.status.equals("AT_STATION", ignoreCase = true) ||
            data.status.equals("NOT_STARTED", ignoreCase = true) ||
            data.status.equals("COMPLETED", ignoreCase = true)
        ) {
            return 0f
        }
        val fromCurrent = data.distanceFromCurrentStationKm
        val toApproaching = data.distanceToApproachingStationKm
        if (fromCurrent != null && toApproaching != null) {
            val totalSpan = fromCurrent + toApproaching
            if (totalSpan > 0.0) {
                return (fromCurrent / totalSpan).toFloat().coerceIn(0f, 0.95f)
            }
        }
        return 0f
    }

    private fun friendlyErrorMessage(
        code: String?,
        serverMessage: String?,
        httpCode: Int,
        trainNumber: String
    ): String {
        return when (code?.uppercase(Locale.ROOT)) {
            "MISSING_API_KEY", "INVALID_API_KEY", "API_KEY_DISABLED", "API_KEY_EXPIRED" ->
                "Invalid or missing RailCore API key."
            "CREDITS_EXHAUSTED" ->
                "RailCore monthly quota exhausted — showing offline data."
            "RATE_LIMITED" ->
                "Rate limited by RailCore — try again shortly."
            "NOT_FOUND" ->
                "No active run found for train $trainNumber today."
            "VALIDATION_ERROR" ->
                serverMessage?.takeIf { it.isNotBlank() }
                    ?: "Train $trainNumber could not be validated."
            "UPSTREAM_UNAVAILABLE", "UPSTREAM_TIMEOUT", "METERING_UNAVAILABLE" ->
                "RailCore live feed is temporarily unavailable."
            else -> serverMessage?.takeIf { it.isNotBlank() }
                ?: "RailCore request failed (HTTP $httpCode)."
        }
    }

    companion object {
        private val TRAIN_NUMBER_REGEX = Regex("^[A-Z0-9]{4,6}$")
        private val TIME_HM_REGEX = Regex("(\\d{2}:\\d{2})")

        /**
         * Auto-detects the authentic Indian Railways livery from the train's name/category.
         */
        fun detectLivery(
            trainName: String?,
            trainType: String? = null,
            trainTypeLabel: String? = null
        ): TrainLivery {
            val normalized = listOfNotNull(trainName, trainType, trainTypeLabel)
                .joinToString(" ")
                .lowercase(Locale.ROOT)
            return when {
                "vande bharat" in normalized ||
                    trainType?.trim().equals("VB", ignoreCase = true) -> TrainLivery.VANDE_BHARAT
                "rajdhani" in normalized || "tejas" in normalized -> TrainLivery.TEJAS_RAJDHANI
                "shatabdi" in normalized -> TrainLivery.SHATABDI
                "maharaja" in normalized -> TrainLivery.MAHARAJAS_EXPRESS
                else -> TrainLivery.VANDE_BHARAT
            }
        }

        /**
         * Extracts `HH:mm` cleanly from ISO-8601 IST timestamps or plain time strings.
         */
        fun formatTimeHm(raw: String?): String {
            if (raw.isNullOrBlank()) return "--"
            val trimmed = raw.trim()
            val tIndex = trimmed.indexOf('T')
            if (tIndex >= 0 && tIndex + 6 <= trimmed.length) {
                val candidate = trimmed.substring(tIndex + 1, tIndex + 6)
                if (TIME_HM_REGEX.matches(candidate)) return candidate
            }
            return TIME_HM_REGEX.find(trimmed)?.value ?: trimmed
        }

        fun formatDuration(minutes: Int?): String {
            if (minutes == null || minutes <= 0) return "--"
            val h = minutes / 60
            val m = minutes % 60
            return "${h}h ${m.toString().padStart(2, '0')}m"
        }

        fun formatFreshnessLabel(
            freshness: RailCoreFreshness?,
            lastReportedAt: String?
        ): String {
            val age = freshness?.ageSeconds
            val timePart = formatTimeHm(lastReportedAt ?: freshness?.lastReportedAt ?: freshness?.retrievedAt)
                .takeIf { it != "--" }
            return when {
                age != null && age < 15 -> if (timePart != null) "Live · $timePart IST" else "Just now"
                age != null && age < 60 -> "${age}s ago"
                age != null && age < 3600 -> "${age / 60}m ago"
                timePart != null -> "Reported $timePart"
                else -> "Live"
            }
        }
    }
}
