package com.railfinder.data.remote

import com.railfinder.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Shared lenient Kotlinx Serialization [Json] instance configured so unknown,
 * malformed, or null fields in upstream RailCore responses never crash the app.
 */
val railCoreJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/**
 * Standard RailCore v1 response envelope wrapping either [data] or [error].
 */
@Serializable
data class RailCoreEnvelope(
    val success: Boolean = false,
    val data: LiveTrainData? = null,
    val error: RailCoreError? = null
)

@Serializable
data class RailCoreError(
    val code: String? = null,
    val message: String? = null
)

/**
 * Live train status payload returned by `GET /v1/trains/{trainNumber}/live`.
 * Every field is nullable and defaulted so partial or evolving payloads decode safely.
 */
@Serializable
data class LiveTrainData(
    @SerialName("train_number") val trainNumber: String? = null,
    @SerialName("train_name") val trainName: String? = null,
    @SerialName("journey_date") val journeyDate: String? = null,
    @SerialName("train_type") val trainType: String? = null,
    @SerialName("train_type_label") val trainTypeLabel: String? = null,
    @SerialName("source_station_code") val sourceStationCode: String? = null,
    @SerialName("destination_station_code") val destinationStationCode: String? = null,
    @SerialName("scheduled_duration_minutes") val scheduledDurationMinutes: Int? = null,
    val status: String? = null,
    @SerialName("status_text") val statusText: String? = null,
    @SerialName("current_station_code") val currentStationCode: String? = null,
    @SerialName("current_station_name") val currentStationName: String? = null,
    @SerialName("previous_station_code") val previousStationCode: String? = null,
    @SerialName("previous_station_name") val previousStationName: String? = null,
    @SerialName("next_station_code") val nextStationCode: String? = null,
    @SerialName("approaching_station_code") val approachingStationCode: String? = null,
    @SerialName("approaching_station_name") val approachingStationName: String? = null,
    @SerialName("distance_from_current_station_km") val distanceFromCurrentStationKm: Double? = null,
    @SerialName("distance_to_approaching_station_km") val distanceToApproachingStationKm: Double? = null,
    @SerialName("progress_percent") val progressPercent: Double? = null,
    @SerialName("distance_covered_km") val distanceCoveredKm: Double? = null,
    @SerialName("total_distance_km") val totalDistanceKm: Double? = null,
    @SerialName("speed_kmph") val speedKmph: Double? = null,
    @SerialName("speed_basis") val speedBasis: String? = null,
    @SerialName("delay_minutes") val delayMinutes: Int? = null,
    @SerialName("eta_destination_at") val etaDestinationAt: String? = null,
    @SerialName("last_reported_at") val lastReportedAt: String? = null,
    val confidence: String? = null,
    @SerialName("next_stop") val nextStop: RailCoreStation? = null,
    val freshness: RailCoreFreshness? = null,
    val stations: List<RailCoreStation>? = null
)

@Serializable
data class RailCoreFreshness(
    val state: String? = null,
    @SerialName("age_seconds") val ageSeconds: Int? = null,
    @SerialName("retrieved_at") val retrievedAt: String? = null,
    @SerialName("last_reported_at") val lastReportedAt: String? = null,
    @SerialName("railcore_cache") val railcoreCache: String? = null
)

@Serializable
data class RailCoreStation(
    val sequence: Int? = null,
    @SerialName("station_code") val stationCode: String? = null,
    @SerialName("station_name") val stationName: String? = null,
    @SerialName("stop_type") val stopType: String? = null,
    @SerialName("scheduled_arrival") val scheduledArrival: String? = null,
    @SerialName("scheduled_departure") val scheduledDeparture: String? = null,
    val eta: String? = null,
    val etd: String? = null,
    @SerialName("actual_arrival") val actualArrival: String? = null,
    @SerialName("actual_departure") val actualDeparture: String? = null,
    @SerialName("delay_arrival_minutes") val delayArrivalMinutes: Int? = null,
    @SerialName("delay_departure_minutes") val delayDepartureMinutes: Int? = null,
    @SerialName("platform_number") val platformNumber: String? = null,
    @SerialName("halt_minutes") val haltMinutes: Int? = null,
    val day: Int? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    @SerialName("is_stopping") val isStopping: Boolean? = null,
    @SerialName("is_diverted") val isDiverted: Boolean? = null,
    @SerialName("has_arrived") val hasArrived: Boolean? = null,
    @SerialName("has_departed") val hasDeparted: Boolean? = null,
    val travelled: Boolean? = null,
    @SerialName("timing_basis") val timingBasis: String? = null
)

/**
 * Retrofit service for the RailCore v1 Indian Railways API.
 * Base URL: `https://ir.railcore.tech/v1/`
 */
interface RailCoreApi {

    /**
     * Fetches the currently active run for [trainNumber].
     * The `date` query parameter is intentionally omitted so RailCore selects
     * the run currently on its way (or the next scheduled departure).
     */
    @GET("trains/{trainNumber}/live")
    suspend fun getLiveTrain(
        @Path("trainNumber") trainNumber: String
    ): Response<RailCoreEnvelope>
}

/**
 * Lazily constructed singleton HTTP client and Retrofit instance for RailCore v1.
 */
object RailCoreClient {

    const val BASE_URL: String = "https://ir.railcore.tech/v1/"
    private const val API_KEY_HEADER: String = "X-RailCore-Key"

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val apiKey = BuildConfig.RAILCORE_API_KEY.trim()
                val requestBuilder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                if (apiKey.isNotEmpty()) {
                    // Send a single auth header only to avoid 401 AMBIGUOUS_API_KEY.
                    requestBuilder.header(API_KEY_HEADER, apiKey)
                }
                chain.proceed(requestBuilder.build())
            }
            .build()
    }

    val api: RailCoreApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(railCoreJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(RailCoreApi::class.java)
    }

    fun parseErrorEnvelope(rawBody: String?): RailCoreError? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            railCoreJson.decodeFromString(RailCoreEnvelope.serializer(), rawBody).error
        }.getOrNull()
    }
}
