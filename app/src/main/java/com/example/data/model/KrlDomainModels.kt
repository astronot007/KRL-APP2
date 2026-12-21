package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class KrlLineInfo(
    val lineKey: String,
    val lineCode: String,
    val name: String,
    val colorHex: String
)

@JsonClass(generateAdapter = true)
data class KrlStation(
    val id: String,
    val code: String,
    val name: String,
    val officialName: String,
    val lines: List<String>,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val score: Int = 0
)

@JsonClass(generateAdapter = true)
data class FavoriteRoute(
    val originId: String,
    val originCode: String,
    val originName: String,
    val destinationId: String,
    val destinationCode: String,
    val destinationName: String,
    val lineCode: String = "B",
    val lineColorHex: String = "#EE3D43"
) {
    val key: String get() = "${originId}->${destinationId}"
}

@JsonClass(generateAdapter = true)
data class DepartureItem(
    val tripNumber: String,
    val departureTime: String,
    val etaDestinationTime: String?,
    val durationMinutes: Int?,
    val boundFor: String,
    val lineCode: String,
    val lineColorHex: String,
    val minutesUntil: Int,
    val isPassed: Boolean,
    val isExactMatch: Boolean,
    val platformCode: String? = null
)

@JsonClass(generateAdapter = true)
data class RouteStop(
    val id: String,
    val code: String,
    val name: String,
    val isOrigin: Boolean = false,
    val isDestination: Boolean = false,
    val isTransfer: Boolean = false
)

@JsonClass(generateAdapter = true)
data class RouteLegSummary(
    val type: String,
    val lineKey: String,
    val lineCode: String,
    val lineName: String,
    val lineColorHex: String,
    val fromName: String,
    val fromCode: String,
    val toName: String,
    val toCode: String,
    val headsign: String,
    val platformCode: String?,
    val stationCount: Int,
    val distanceM: Double,
    val stops: List<RouteStop>,
    val corridorLabel: String? = null
)

@JsonClass(generateAdapter = true)
data class TrainPositionEstimate(
    val tripNumber: String,
    val boundFor: String,
    val statusLabel: String,
    val detailLabel: String,
    /** Normalized [0f..1f] along the active leg's stops list (0 = origin, 1 = destination). Negative = approaching origin. */
    val progressFraction: Float,
    val currentStopName: String,
    val nextStopName: String,
    val isApproachingOrigin: Boolean,
    val departureTime: String,
    val etaTime: String?
)

@JsonClass(generateAdapter = true)
data class DensityPoint(
    val hour: Int,
    val minLevel: Int,
    val maxLevel: Int
)

enum class WidgetThemeMode(val storageKey: String, val label: String) {
    SYSTEM("SYSTEM", "Ikuti Sistem"),
    DARK("DARK", "Gelap"),
    LIGHT("LIGHT", "Terang");

    companion object {
        fun fromKey(key: String?): WidgetThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

@JsonClass(generateAdapter = true)
data class WidgetDepartureRow(
    val tripNumber: String,
    val departureTime: String,
    val etaTime: String?,
    val boundFor: String,
    val minutesUntil: Int
)

@JsonClass(generateAdapter = true)
data class WidgetSnapshot(
    val originId: String,
    val originCode: String,
    val originName: String,
    val destinationId: String,
    val destinationCode: String,
    val destinationName: String,
    val lineCode: String,
    val lineName: String,
    val lineColorHex: String,
    val headsign: String,
    val platformCode: String?,
    val totalFare: Int?,
    val transferCount: Int,
    val distanceM: Double,
    val stationCount: Int,
    val nextDepartureTime: String?,
    val nextMinutesUntil: Int?,
    val nextEtaTime: String?,
    val nextTripNumber: String?,
    val positionLabel: String,
    val positionFraction: Float,
    val upcoming: List<WidgetDepartureRow> = emptyList(),
    val updatedAtLabel: String,
    val dayCode: String,
    val errorMessage: String? = null
)

data class RouteJourneyData(
    val origin: KrlStation,
    val destination: KrlStation,
    val primaryLine: KrlLineInfo,
    val legs: List<RouteLegSummary>,
    val totalFare: Int?,
    val totalDistanceM: Double,
    val transferCount: Int,
    val platformCode: String?,
    val headwayMinutes: Int?,
    val upcomingDepartures: List<DepartureItem>,
    val inTransitDepartures: List<DepartureItem>,
    val positionEstimates: List<TrainPositionEstimate>,
    val densityHours: List<DensityPoint>,
    val dayCode: String,
    val updatedAtLabel: String,
    val widgetSnapshot: WidgetSnapshot
)

object DefaultKrlData {
    const val DEFAULT_ORIGIN_ID = "KCI-DP"
    const val DEFAULT_DEST_ID = "KCI-MRI"

    val defaultLines: Map<String, KrlLineInfo> = mapOf(
        "KCI:B" to KrlLineInfo("KCI:B", "B", "Lin Bogor", "#EE3D43"),
        "KCI:C" to KrlLineInfo("KCI:C", "C", "Lin Cikarang", "#25B8EB"),
        "KCI:R" to KrlLineInfo("KCI:R", "R", "Lin Rangkasbitung", "#96C83E"),
        "KCI:T" to KrlLineInfo("KCI:T", "T", "Lin Tangerang", "#C15F28"),
        "KCI:TP" to KrlLineInfo("KCI:TP", "TP", "Lin Tanjung Priok", "#ED4F98"),
        "KCI:A" to KrlLineInfo("KCI:A", "A", "Lin Soekarno-Hatta", "#262262")
    )

    val popularFavorites: List<FavoriteRoute> = listOf(
        FavoriteRoute("KCI-DP", "DP", "Depok", "KCI-MRI", "MRI", "Manggarai", "B", "#EE3D43"),
        FavoriteRoute("KCI-MRI", "MRI", "Manggarai", "KCI-BKS", "BKS", "Bekasi", "C", "#25B8EB"),
        FavoriteRoute("KCI-BOO", "BOO", "Bogor", "KCI-JAKK", "JAKK", "Jakarta Kota", "B", "#EE3D43"),
        FavoriteRoute("KCI-THB", "THB", "Tanah Abang", "KCI-SRP", "SRP", "Serpong", "R", "#96C83E")
    )

    fun lineColorHexFor(lineCode: String?): String = when (lineCode?.uppercase()) {
        "B" -> "#EE3D43"
        "C" -> "#25B8EB"
        "R" -> "#96C83E"
        "T" -> "#C15F28"
        "TP" -> "#ED4F98"
        "A" -> "#262262"
        else -> "#EE3D43"
    }

    fun lineNameFor(lineCode: String?): String = when (lineCode?.uppercase()) {
        "B" -> "Lin Bogor"
        "C" -> "Lin Cikarang"
        "R" -> "Lin Rangkasbitung"
        "T" -> "Lin Tangerang"
        "TP" -> "Lin Tanjung Priok"
        "A" -> "Lin Bandara Soetta"
        else -> "Commuter Line"
    }
}
