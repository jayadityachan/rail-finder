package com.railfinder.data

import com.railfinder.domain.model.StationStatus
import com.railfinder.domain.model.StationStop
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute

/**
 * In-memory mock repository providing realistic Indian Railways routes
 * across all four signature liveries for offline development and previews.
 */
object MockTrainRepository {

    /**
     * 10-station corridor for 22301 Howrah–New Jalpaiguri Vande Bharat Express.
     * Includes the 6 scheduled commercial halts plus 4 key junction/passing waypoints
     * along the Eastern / Northeast Frontier Railway line to represent a full 10-point strip.
     */
    val vandeBharat22301 = TrainRoute(
        trainNumber = "22301",
        trainName = "Howrah – New Jalpaiguri Vande Bharat Express",
        livery = TrainLivery.VANDE_BHARAT,
        originCode = "HWH",
        destinationCode = "NJP",
        operatingDays = "Except Wed",
        totalDuration = "7h 30m",
        avgSpeedKmph = 75,
        stops = listOf(
            StationStop(
                name = "Howrah Jn",
                code = "HWH",
                scheduledTime = "05:55",
                actualTime = "05:55",
                delayMinutes = 0,
                platform = "6",
                distanceKm = 0,
                status = StationStatus.DEPARTED,
                haltMinutes = 0,
                isCommercialHalt = true
            ),
            StationStop(
                name = "Barddhaman Jn",
                code = "BWN",
                scheduledTime = "06:48",
                actualTime = "06:49",
                delayMinutes = 1,
                platform = "2",
                distanceKm = 95,
                status = StationStatus.DEPARTED,
                haltMinutes = 0,
                isCommercialHalt = false
            ),
            StationStop(
                name = "Bolpur Shantiniketan",
                code = "BHP",
                scheduledTime = "07:25",
                actualTime = "07:27",
                delayMinutes = 2,
                platform = "1",
                distanceKm = 146,
                status = StationStatus.DEPARTED,
                haltMinutes = 2,
                isCommercialHalt = true
            ),
            StationStop(
                name = "Rampurhat Jn",
                code = "RPH",
                scheduledTime = "08:20",
                actualTime = "08:23",
                delayMinutes = 3,
                platform = "3",
                distanceKm = 207,
                status = StationStatus.DEPARTED,
                haltMinutes = 0,
                isCommercialHalt = false
            ),
            StationStop(
                name = "New Farakka Jn",
                code = "NFK",
                scheduledTime = "09:42",
                actualTime = "09:46",
                delayMinutes = 4,
                platform = "1",
                distanceKm = 293,
                status = StationStatus.DEPARTED,
                haltMinutes = 0,
                isCommercialHalt = false
            ),
            StationStop(
                name = "Malda Town",
                code = "MLDT",
                scheduledTime = "10:22",
                actualTime = "10:26",
                delayMinutes = 4,
                platform = "1",
                distanceKm = 329,
                status = StationStatus.CURRENT,
                haltMinutes = 3,
                isCommercialHalt = true
            ),
            StationStop(
                name = "Barsoi Jn",
                code = "BOE",
                scheduledTime = "11:28",
                actualTime = "11:34",
                delayMinutes = 6,
                platform = "1",
                distanceKm = 417,
                status = StationStatus.APPROACHING,
                haltMinutes = 2,
                isCommercialHalt = true
            ),
            StationStop(
                name = "Kishanganj",
                code = "KNE",
                scheduledTime = "12:15",
                actualTime = "12:20",
                delayMinutes = 5,
                platform = "2",
                distanceKm = 473,
                status = StationStatus.UPCOMING,
                haltMinutes = 2,
                isCommercialHalt = true
            ),
            StationStop(
                name = "Aluabari Road Jn",
                code = "AUB",
                scheduledTime = "12:41",
                actualTime = "12:45",
                delayMinutes = 4,
                platform = "1",
                distanceKm = 504,
                status = StationStatus.UPCOMING,
                haltMinutes = 0,
                isCommercialHalt = false
            ),
            StationStop(
                name = "New Jalpaiguri",
                code = "NJP",
                scheduledTime = "13:25",
                actualTime = "13:25",
                delayMinutes = 0,
                platform = "2",
                distanceKm = 561,
                status = StationStatus.UPCOMING,
                haltMinutes = 0,
                isCommercialHalt = true
            )
        )
    )

    /**
     * 12301 Howrah–New Delhi Rajdhani Express (Via Gaya) — Tejas Rajdhani livery sample.
     */
    val rajdhani12301 = TrainRoute(
        trainNumber = "12301",
        trainName = "Howrah – New Delhi Tejas Rajdhani",
        livery = TrainLivery.TEJAS_RAJDHANI,
        originCode = "HWH",
        destinationCode = "NDLS",
        operatingDays = "Except Sun",
        totalDuration = "17h 15m",
        avgSpeedKmph = 84,
        stops = listOf(
            StationStop("Howrah Jn", "HWH", "16:50", "16:50", 0, "9", 0, StationStatus.DEPARTED, day = 1, haltMinutes = 0),
            StationStop("Asansol Jn", "ASN", "18:55", "18:58", 3, "5", 200, StationStatus.DEPARTED, day = 1, haltMinutes = 2),
            StationStop("Dhanbad Jn", "DHN", "19:55", "20:02", 7, "2", 259, StationStatus.DEPARTED, day = 1, haltMinutes = 5),
            StationStop("Parasnath", "PNME", "20:30", "20:38", 8, "3", 306, StationStatus.DEPARTED, day = 1, haltMinutes = 2),
            StationStop("Gaya Jn", "GAYA", "22:31", "22:39", 8, "1", 458, StationStatus.CURRENT, day = 1, haltMinutes = 3),
            StationStop("Pt DD Upadhyaya Jn", "DDU", "00:45", "00:57", 12, "4", 662, StationStatus.APPROACHING, day = 2, haltMinutes = 10),
            StationStop("Prayagraj Jn", "PRYJ", "02:43", "02:51", 8, "2", 815, StationStatus.UPCOMING, day = 2, haltMinutes = 2),
            StationStop("Kanpur Central", "CNB", "04:50", "04:55", 5, "1", 1010, StationStatus.UPCOMING, day = 2, haltMinutes = 5),
            StationStop("New Delhi", "NDLS", "10:05", "10:05", 0, "4", 1451, StationStatus.UPCOMING, day = 2, haltMinutes = 0)
        )
    )

    /**
     * 12002 New Delhi–Rani Kamalapati (Bhopal) Shatabdi Express — Shatabdi livery sample.
     */
    val shatabdi12002 = TrainRoute(
        trainNumber = "12002",
        trainName = "New Delhi – Bhopal Shatabdi Express",
        livery = TrainLivery.SHATABDI,
        originCode = "NDLS",
        destinationCode = "RKMP",
        operatingDays = "Daily",
        totalDuration = "8h 40m",
        avgSpeedKmph = 82,
        stops = listOf(
            StationStop("New Delhi", "NDLS", "06:00", "06:00", 0, "1", 0, StationStatus.DEPARTED, haltMinutes = 0),
            StationStop("Mathura Jn", "MTJ", "07:19", "07:19", 0, "1", 141, StationStatus.DEPARTED, haltMinutes = 1),
            StationStop("Agra Cantt", "AGC", "07:50", "07:52", 2, "1", 195, StationStatus.DEPARTED, haltMinutes = 5),
            StationStop("Dholpur Jn", "DHO", "08:39", "08:42", 3, "4", 247, StationStatus.DEPARTED, haltMinutes = 1),
            StationStop("Morena", "MRA", "08:57", "09:00", 3, "1", 275, StationStatus.DEPARTED, haltMinutes = 1),
            StationStop("Gwalior Jn", "GWL", "09:23", "09:27", 4, "1", 313, StationStatus.CURRENT, haltMinutes = 5),
            StationStop("V Lakshmibai Jhansi", "VGLJ", "10:45", "10:52", 7, "1", 410, StationStatus.APPROACHING, haltMinutes = 5),
            StationStop("Lalitpur Jn", "LAR", "11:42", "11:47", 5, "2", 500, StationStatus.UPCOMING, haltMinutes = 1),
            StationStop("Bina Jn", "BINA", "12:40", "12:44", 4, "3", 563, StationStatus.UPCOMING, haltMinutes = 2),
            StationStop("Bhopal Jn", "BPL", "14:12", "14:14", 2, "1", 701, StationStatus.UPCOMING, haltMinutes = 3),
            StationStop("Rani Kamalapati", "RKMP", "14:40", "14:40", 0, "1", 707, StationStatus.UPCOMING, haltMinutes = 0)
        )
    )

    /**
     * Maharajas' Express — The Indian Panorama heritage itinerary sample.
     */
    val maharajasPanorama = TrainRoute(
        trainNumber = "MHX-01",
        trainName = "Maharajas' Express – Indian Panorama",
        livery = TrainLivery.MAHARAJAS_EXPRESS,
        originCode = "DSJ",
        destinationCode = "DSJ",
        operatingDays = "Sun (Oct–Apr)",
        totalDuration = "6N / 7D",
        avgSpeedKmph = 58,
        stops = listOf(
            StationStop("Delhi Safdarjung", "DSJ", "18:30", "18:30", 0, "1", 0, StationStatus.DEPARTED, day = 1, haltMinutes = 0),
            StationStop("Jaipur Jn", "JP", "07:00", "07:00", 0, "2", 308, StationStatus.DEPARTED, day = 2, haltMinutes = 480),
            StationStop("Sawai Madhopur (Ranthambore)", "SWM", "06:15", "06:20", 5, "1", 440, StationStatus.CURRENT, day = 3, haltMinutes = 360),
            StationStop("Fatehpur Sikri", "FTS", "14:30", "14:30", 0, "1", 615, StationStatus.APPROACHING, day = 3, haltMinutes = 180),
            StationStop("Agra Cantt", "AGC", "07:00", "07:00", 0, "4", 652, StationStatus.UPCOMING, day = 4, haltMinutes = 420),
            StationStop("Orchha", "ORC", "09:15", "09:15", 0, "1", 890, StationStatus.UPCOMING, day = 5, haltMinutes = 240),
            StationStop("Khajuraho", "KURJ", "14:40", "14:40", 0, "2", 1065, StationStatus.UPCOMING, day = 5, haltMinutes = 300),
            StationStop("Varanasi Jn", "BSB", "06:00", "06:00", 0, "1", 1425, StationStatus.UPCOMING, day = 6, haltMinutes = 540),
            StationStop("Delhi Safdarjung", "DSJ", "09:30", "09:30", 0, "1", 2180, StationStatus.UPCOMING, day = 7, haltMinutes = 0)
        )
    )

    fun getAllRoutes(): List<TrainRoute> = listOf(
        vandeBharat22301,
        rajdhani12301,
        shatabdi12002,
        maharajasPanorama
    )

    fun getRouteByNumber(trainNumber: String): TrainRoute? =
        getAllRoutes().firstOrNull { it.trainNumber.equals(trainNumber, ignoreCase = true) }

    fun getRoutesByLivery(livery: TrainLivery): List<TrainRoute> =
        getAllRoutes().filter { it.livery == livery }
}
