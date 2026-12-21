package com.example.data.repository

import android.content.Context
import com.example.data.api.CommuteApiClient
import com.example.data.api.CommuteApiService
import com.example.data.local.KrlPreferencesStore
import com.example.data.model.DefaultKrlData
import com.example.data.model.DensityPoint
import com.example.data.model.DepartureItem
import com.example.data.model.FavoriteRoute
import com.example.data.model.GroupedLineTimetableDto
import com.example.data.model.KrlLineInfo
import com.example.data.model.KrlStation
import com.example.data.model.RouteJourneyData
import com.example.data.model.RouteLegSummary
import com.example.data.model.RouteStop
import com.example.data.model.ScheduleItemDto
import com.example.data.model.TrainPositionEstimate
import com.example.data.model.WidgetDepartureRow
import com.example.data.model.WidgetSnapshot
import com.example.util.JakartaTime
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

class KrlRepository(
    context: Context,
    private val api: CommuteApiService = CommuteApiClient.service,
    val prefs: KrlPreferencesStore = KrlPreferencesStore(context.applicationContext)
) {

    @Volatile
    private var memoryStations: List<KrlStation> = emptyList()

    @Volatile
    private var memoryLines: Map<String, KrlLineInfo> = DefaultKrlData.defaultLines

    suspend fun loadStationsAndLines(forceRefresh: Boolean = false): Pair<List<KrlStation>, Map<String, KrlLineInfo>> {
        if (!forceRefresh && memoryStations.isNotEmpty()) {
            return memoryStations to memoryLines
        }
        val cachedStations = prefs.getCachedStations()
        val cachedLines = prefs.getCachedLines()
        if (!forceRefresh && cachedStations.isNotEmpty()) {
            memoryStations = cachedStations
            memoryLines = cachedLines
            return cachedStations to cachedLines
        }

        return coroutineScope {
            val operatorsDeferred = async { runCatching { api.getOperators() }.getOrNull() }
            val stationsDeferred = async { runCatching { api.getKciStations() }.getOrNull() }

            val operatorsResp = operatorsDeferred.await()
            val stationsResp = stationsDeferred.await()

            val lineInfos = operatorsResp?.data
                ?.firstOrNull { it.code.equals("KCI", ignoreCase = true) }
                ?.lines
                ?.map { dto ->
                    KrlLineInfo(
                        lineKey = "KCI:${dto.lineCode}",
                        lineCode = dto.lineCode,
                        name = dto.name,
                        colorHex = dto.colorCode ?: DefaultKrlData.lineColorHexFor(dto.lineCode)
                    )
                }.orEmpty()

            val resolvedLines = if (lineInfos.isNotEmpty()) {
                prefs.saveLines(lineInfos)
                lineInfos.associateBy { it.lineKey }
            } else {
                cachedLines
            }

            val parsedStations = stationsResp?.data
                ?.filter { it.searchable }
                ?.map { dto ->
                    KrlStation(
                        id = dto.id,
                        code = dto.code,
                        name = dto.name,
                        officialName = dto.officialName ?: dto.name,
                        lines = dto.lines,
                        latitude = dto.latitude,
                        longitude = dto.longitude,
                        score = dto.score ?: 0
                    )
                }
                ?.sortedBy { it.name }
                .orEmpty()

            val resolvedStations = if (parsedStations.isNotEmpty()) {
                prefs.saveStations(parsedStations)
                parsedStations
            } else {
                cachedStations
            }

            memoryStations = resolvedStations
            memoryLines = resolvedLines
            resolvedStations to resolvedLines
        }
    }

    suspend fun fetchRouteJourney(originId: String, destinationId: String): Result<RouteJourneyData> = runCatching {
        if (originId == destinationId) {
            throw IllegalArgumentException("Stasiun asal dan tujuan tidak boleh sama.")
        }

        val (stations, linesMap) = loadStationsAndLines(forceRefresh = false)
        val stationById = stations.associateBy { it.id }

        val originStation = stationById[originId]
            ?: createFallbackStation(originId)
        val destStation = stationById[destinationId]
            ?: createFallbackStation(destinationId)

        val cal = JakartaTime.nowCalendar()
        val dayCode = JakartaTime.currentDayCode(cal)
        val nowSeconds = JakartaTime.currentSecondsOfDay(cal)
        val nowHour = JakartaTime.currentHour(cal)
        val fromWindow = JakartaTime.formatHourWindow(nowHour - 1)
        val toWindow = JakartaTime.formatHourWindow(nowHour + 3)

        val fareResp = api.getFareRoute(originId, destinationId)
        val fareData = fareResp.data
            ?: throw IllegalStateException(fareResp.error?.message ?: "Rute tidak ditemukan.")

        val rideLegs = fareData.legs.filter { it.type.equals("RIDE", ignoreCase = true) }
        val primaryLegDto = rideLegs.firstOrNull()
            ?: throw IllegalStateException("Tidak ada jalur KRL aktif untuk rute ini.")

        val legFromCode = extractCode(primaryLegDto.from.id)
        val legToCode = extractCode(primaryLegDto.to.id)
        val legOperator = primaryLegDto.operator ?: "KCI"
        val primaryLineKey = primaryLegDto.line ?: "KCI:B"
        val primaryLineCode = primaryLineKey.substringAfter(":", "B")
        val primaryLineInfo = linesMap[primaryLineKey]
            ?: KrlLineInfo(
                lineKey = primaryLineKey,
                lineCode = primaryLineCode,
                name = DefaultKrlData.lineNameFor(primaryLineCode),
                colorHex = DefaultKrlData.lineColorHexFor(primaryLineCode)
            )

        // Fetch timetables, headway, and density concurrently
        val (originTable, destTable, groupedTable, headwayRows, densityResult) = coroutineScope {
            val originDef = async {
                runCatching {
                    api.getStationTimetable(legOperator, legFromCode, dayCode, fromWindow, toWindow).data.orEmpty()
                }.getOrDefault(emptyList())
            }
            val destDef = async {
                runCatching {
                    api.getStationTimetable(legOperator, legToCode, dayCode, fromWindow, JakartaTime.formatHourWindow(nowHour + 4)).data.orEmpty()
                }.getOrDefault(emptyList())
            }
            val groupedDef = async {
                runCatching {
                    api.getGroupedTimetable(legOperator, legFromCode, dayCode, fromWindow, toWindow).data.orEmpty()
                }.getOrDefault(emptyList())
            }
            val headwayDef = async {
                runCatching {
                    api.getStationHeadway(legOperator, legFromCode, dayCode, nowHour).data.orEmpty()
                }.getOrDefault(emptyList())
            }
            val densityDef = async {
                runCatching {
                    api.getStationDensity(legOperator, legFromCode, dayCode).data
                }.getOrNull()
            }
            Tuple5(
                originDef.await(),
                destDef.await(),
                groupedDef.await(),
                headwayDef.await(),
                densityDef.await()
            )
        }

        // Build full leg summaries for app display
        val legSummaries = fareData.legs.mapIndexed { idx, leg ->
            val lk = leg.line ?: ""
            val lc = lk.substringAfter(":", "")
            val lInfo = linesMap[lk]
            val stopsList = leg.stops.mapIndexed { sIdx, st ->
                RouteStop(
                    id = st.id,
                    code = extractCode(st.id),
                    name = st.name,
                    isOrigin = idx == 0 && sIdx == 0,
                    isDestination = idx == fareData.legs.lastIndex && sIdx == leg.stops.lastIndex,
                    isTransfer = sIdx == leg.stops.lastIndex && idx < fareData.legs.lastIndex
                )
            }
            RouteLegSummary(
                type = leg.type,
                lineKey = lk,
                lineCode = lc,
                lineName = lInfo?.name ?: DefaultKrlData.lineNameFor(lc),
                lineColorHex = lInfo?.colorHex ?: DefaultKrlData.lineColorHexFor(lc),
                fromName = leg.from.name,
                fromCode = extractCode(leg.from.id),
                toName = leg.to.name,
                toCode = extractCode(leg.to.id),
                headsign = leg.headsign ?: leg.to.name,
                platformCode = leg.platformCode,
                stationCount = leg.stationCount ?: stopsList.size,
                distanceM = leg.distanceM,
                stops = stopsList,
                corridorLabel = leg.corridorLabel
            )
        }

        val primaryLegSummary = legSummaries.first { it.type.equals("RIDE", ignoreCase = true) }
        val resolvedPlatform = primaryLegDto.platformCode
            ?: findPlatformFromGrouped(groupedTable, primaryLineKey, primaryLegDto.headsign, primaryLegDto.to.name)

        // Build accurate destination-matched departures
        val departures = matchDeparturesForLeg(
            originTable = originTable,
            destTable = destTable,
            groupedTable = groupedTable,
            lineKey = primaryLineKey,
            lineCode = primaryLineCode,
            lineColorHex = primaryLineInfo.colorHex,
            headsign = primaryLegDto.headsign ?: primaryLegDto.to.name,
            legDestName = primaryLegDto.to.name,
            stopNames = primaryLegDto.stops.map { it.name },
            stationCount = primaryLegDto.stationCount ?: primaryLegDto.stops.size,
            nowSeconds = nowSeconds,
            platformCode = resolvedPlatform
        )

        val upcoming = departures.filter { !it.isPassed }.take(12)
        val inTransit = departures.filter { it.isPassed }.sortedByDescending { it.minutesUntil }.take(4)

        val headwaySeconds = headwayRows
            .firstOrNull { it.line.equals(primaryLineKey, ignoreCase = true) }
            ?.headwayS
        val headwayMinutes = headwaySeconds?.let { (it / 60.0).roundToInt().coerceAtLeast(1) }

        val positionEstimates = buildPositionEstimates(
            leg = primaryLegSummary,
            upcoming = upcoming,
            inTransit = inTransit,
            headwayMinutes = headwayMinutes ?: 8,
            nowSeconds = nowSeconds
        )

        val densityPoints = densityResult?.hours
            ?.filter { it.level != null }
            ?.map { DensityPoint(it.hour, it.level!!.min, it.level.max) }
            .orEmpty()

        val updatedLabel = JakartaTime.formatHHMM(cal)
        val totalFareInt = fareData.totalFare?.roundToInt()

        val nextTrain = upcoming.firstOrNull()
        val heroPos = positionEstimates.firstOrNull()
        val widgetSnapshot = WidgetSnapshot(
            originId = originStation.id,
            originCode = originStation.code,
            originName = originStation.name,
            destinationId = destStation.id,
            destinationCode = destStation.code,
            destinationName = destStation.name,
            lineCode = primaryLineInfo.lineCode,
            lineName = primaryLineInfo.name,
            lineColorHex = primaryLineInfo.colorHex,
            headsign = primaryLegDto.headsign ?: destStation.name,
            platformCode = resolvedPlatform,
            totalFare = totalFareInt,
            transferCount = fareData.transferCount,
            distanceM = fareData.totalDistanceM,
            stationCount = fareData.legs.sumOf { (it.stationCount ?: 1) }.coerceAtLeast(1),
            nextDepartureTime = nextTrain?.departureTime,
            nextMinutesUntil = nextTrain?.minutesUntil,
            nextEtaTime = nextTrain?.etaDestinationTime,
            nextTripNumber = nextTrain?.tripNumber,
            positionLabel = heroPos?.statusLabel ?: "Mengikuti jadwal resmi",
            positionFraction = heroPos?.progressFraction?.coerceIn(0f, 1f) ?: 0f,
            upcoming = upcoming.take(4).map {
                WidgetDepartureRow(
                    tripNumber = it.tripNumber,
                    departureTime = it.departureTime,
                    etaTime = it.etaDestinationTime,
                    boundFor = it.boundFor,
                    minutesUntil = it.minutesUntil
                )
            },
            updatedAtLabel = updatedLabel,
            dayCode = dayCode,
            errorMessage = null
        )

        prefs.saveWidgetSnapshot(widgetSnapshot)

        RouteJourneyData(
            origin = originStation,
            destination = destStation,
            primaryLine = primaryLineInfo,
            legs = legSummaries,
            totalFare = totalFareInt,
            totalDistanceM = fareData.totalDistanceM,
            transferCount = fareData.transferCount,
            platformCode = resolvedPlatform,
            headwayMinutes = headwayMinutes,
            upcomingDepartures = upcoming,
            inTransitDepartures = inTransit,
            positionEstimates = positionEstimates,
            densityHours = densityPoints,
            dayCode = dayCode,
            updatedAtLabel = updatedLabel,
            widgetSnapshot = widgetSnapshot
        )
    }

    private fun matchDeparturesForLeg(
        originTable: List<ScheduleItemDto>,
        destTable: List<ScheduleItemDto>,
        groupedTable: List<GroupedLineTimetableDto>,
        lineKey: String,
        lineCode: String,
        lineColorHex: String,
        headsign: String,
        legDestName: String,
        stopNames: List<String>,
        stationCount: Int,
        nowSeconds: Int,
        platformCode: String?
    ): List<DepartureItem> {
        val destByTrip = destTable
            .filter { !it.tripNumber.isNullOrBlank() }
            .associateBy { it.tripNumber!! }

        // Find direction group's allowed boundFor destinations (catches trains terminating at intermediate hubs like Bekasi/Depok!)
        val directionGroup = groupedTable
            .firstOrNull { it.line.equals(lineKey, ignoreCase = true) }
            ?.timetable
            ?.firstOrNull { group ->
                val labelsLower = group.label.map { it.lowercase() }
                val destMatch = labelsLower.any { it == legDestName.lowercase() }
                val headsignMatch = group.destinations.any { it.boundFor.equals(headsign, ignoreCase = true) }
                val stopMatch = stopNames.drop(1).any { stName -> labelsLower.contains(stName.lowercase()) }
                val tripMatch = group.destinations.any { dest ->
                    dest.schedules.any { sch -> sch.tripNumber != null && destByTrip.containsKey(sch.tripNumber) }
                }
                destMatch || headsignMatch || stopMatch || tripMatch
            }

        val allowedBoundFor = directionGroup?.destinations
            ?.map { it.boundFor.lowercase() }
            ?.toSet()
            .orEmpty()

        val estimatedAvgMinutes = (stationCount.coerceAtLeast(2) - 1) * 3

        val results = mutableListOf<DepartureItem>()
        for (item in originTable) {
            if (!item.lineCode.equals(lineCode, ignoreCase = true)) continue
            val depSec = JakartaTime.parseTimeToSeconds(item.estimatedDeparture) ?: continue
            val tripNum = item.tripNumber ?: continue
            val boundFor = item.boundFor ?: headsign

            val destMatchItem = destByTrip[tripNum]
            val destSecFromMatch = destMatchItem?.let { JakartaTime.parseTimeToSeconds(it.estimatedDeparture) }
            val isPassThroughMatch = destSecFromMatch != null && JakartaTime.secondsDelta(depSec, destSecFromMatch) > 0
            val isTerminatingAtDest = boundFor.equals(legDestName, ignoreCase = true)
            val isSameHeadsign = boundFor.equals(headsign, ignoreCase = true)
            val isInDirectionGroup = allowedBoundFor.isNotEmpty() && boundFor.lowercase() in allowedBoundFor

            if (!isPassThroughMatch && !isTerminatingAtDest && !isSameHeadsign && !isInDirectionGroup) {
                continue
            }

            // Compute exact or estimated arrival time at leg destination
            val etaStr: String?
            val durationMin: Int?
            when {
                isPassThroughMatch && destSecFromMatch != null -> {
                    etaStr = JakartaTime.shortTime(destMatchItem.estimatedDeparture)
                    durationMin = (JakartaTime.secondsDelta(depSec, destSecFromMatch) / 60).coerceAtLeast(1)
                }
                isTerminatingAtDest && !item.estimatedArrival.isNullOrBlank() -> {
                    val arrSec = JakartaTime.parseTimeToSeconds(item.estimatedArrival)
                    etaStr = JakartaTime.shortTime(item.estimatedArrival)
                    durationMin = arrSec?.let { (JakartaTime.secondsDelta(depSec, it) / 60).coerceAtLeast(1) }
                        ?: estimatedAvgMinutes
                }
                else -> {
                    val estArrSec = (depSec + estimatedAvgMinutes * 60) % 86400
                    etaStr = String.format("%02d:%02d", estArrSec / 3600, (estArrSec % 3600) / 60)
                    durationMin = estimatedAvgMinutes
                }
            }

            val deltaSec = JakartaTime.secondsDelta(nowSeconds, depSec)
            val minutesUntil = (deltaSec / 60.0).roundToInt()

            // Keep upcoming (up to +3h) and recently departed (still in transit or within last 45m)
            val isPassed = deltaSec < -30
            if (isPassed) {
                val passedMinutes = -deltaSec / 60
                val maxTrackMinutes = (durationMin ?: estimatedAvgMinutes).coerceIn(10, 60)
                if (passedMinutes > maxTrackMinutes) continue
            } else if (minutesUntil > 240) {
                continue
            }

            results.add(
                DepartureItem(
                    tripNumber = tripNum,
                    departureTime = JakartaTime.shortTime(item.estimatedDeparture),
                    etaDestinationTime = etaStr,
                    durationMinutes = durationMin,
                    boundFor = boundFor,
                    lineCode = lineCode,
                    lineColorHex = lineColorHex,
                    minutesUntil = minutesUntil,
                    isPassed = isPassed,
                    isExactMatch = isPassThroughMatch || isTerminatingAtDest,
                    platformCode = platformCode
                )
            )
        }

        // Deduplicate by tripNumber + departureTime and sort chronologically relative to now
        return results
            .distinctBy { "${it.tripNumber}_${it.departureTime}" }
            .sortedBy { JakartaTime.secondsDelta(nowSeconds, JakartaTime.parseTimeToSeconds(it.departureTime) ?: nowSeconds) }
    }

    private fun buildPositionEstimates(
        leg: RouteLegSummary,
        upcoming: List<DepartureItem>,
        inTransit: List<DepartureItem>,
        headwayMinutes: Int,
        nowSeconds: Int
    ): List<TrainPositionEstimate> {
        val stops = leg.stops
        if (stops.size < 2) return emptyList()
        val estimates = mutableListOf<TrainPositionEstimate>()

        // Next approaching train to origin
        val next = upcoming.firstOrNull()
        if (next != null) {
            val mins = next.minutesUntil.coerceAtLeast(0)
            val status = when {
                mins <= 1 -> "Tiba di ${leg.fromName}"
                mins <= 4 -> "Mendekati ${leg.fromName} ($mins mnt)"
                else -> "Est. berangkat $mins mnt lagi"
            }
            val detail = "KA ${next.tripNumber} tujuan ${next.boundFor} · Berangkat ${next.departureTime} WIB"
            val approachingProgress = if (headwayMinutes > 0) {
                (-mins.toFloat() / headwayMinutes.toFloat()).coerceIn(-1f, 0f)
            } else {
                0f
            }
            estimates.add(
                TrainPositionEstimate(
                    tripNumber = next.tripNumber,
                    boundFor = next.boundFor,
                    statusLabel = status,
                    detailLabel = detail,
                    progressFraction = approachingProgress,
                    currentStopName = if (mins <= 1) leg.fromName else "Menuju ${leg.fromName}",
                    nextStopName = if (mins <= 1) stops.getOrNull(1)?.name ?: leg.toName else leg.fromName,
                    isApproachingOrigin = true,
                    departureTime = next.departureTime,
                    etaTime = next.etaDestinationTime
                )
            )
        }

        // Active in-transit trains that departed origin and are en route to destination
        inTransit.forEach { trip ->
            val depSec = JakartaTime.parseTimeToSeconds(trip.departureTime) ?: return@forEach
            val elapsedMin = (JakartaTime.secondsDelta(depSec, nowSeconds) / 60f).coerceAtLeast(0f)
            val totalMin = (trip.durationMinutes ?: ((stops.size - 1) * 3)).coerceAtLeast(2).toFloat()
            val fraction = (elapsedMin / totalMin).coerceIn(0f, 0.99f)
            val segmentFloat = fraction * (stops.size - 1)
            val idx = segmentFloat.toInt().coerceIn(0, stops.lastIndex - 1)
            val currentStop = stops[idx]
            val nextStop = stops[(idx + 1).coerceAtMost(stops.lastIndex)]
            estimates.add(
                TrainPositionEstimate(
                    tripNumber = trip.tripNumber,
                    boundFor = trip.boundFor,
                    statusLabel = "Est. di ${currentStop.name} → ${nextStop.name}",
                    detailLabel = "Berangkat ${trip.departureTime} · Est. tiba ${trip.etaDestinationTime ?: "--:--"} WIB",
                    progressFraction = fraction,
                    currentStopName = currentStop.name,
                    nextStopName = nextStop.name,
                    isApproachingOrigin = false,
                    departureTime = trip.departureTime,
                    etaTime = trip.etaDestinationTime
                )
            )
        }

        return estimates
    }

    private fun findPlatformFromGrouped(
        groupedTable: List<GroupedLineTimetableDto>,
        lineKey: String,
        headsign: String?,
        legDestName: String
    ): String? {
        val group = groupedTable
            .firstOrNull { it.line.equals(lineKey, ignoreCase = true) }
            ?.timetable
            ?.firstOrNull { g ->
                g.label.any { it.equals(legDestName, ignoreCase = true) } ||
                    (headsign != null && g.destinations.any { it.boundFor.equals(headsign, ignoreCase = true) })
            }
        return group?.platformCode
    }

    suspend fun toggleFavorite(route: FavoriteRoute): List<FavoriteRoute> {
        val current = getFavoritesList()
        val updated = if (current.any { it.key == route.key }) {
            current.filterNot { it.key == route.key }
        } else {
            listOf(route) + current
        }
        prefs.saveFavorites(updated)
        return updated
    }

    suspend fun removeFavorite(key: String): List<FavoriteRoute> {
        val updated = getFavoritesList().filterNot { it.key == key }
        prefs.saveFavorites(updated)
        return updated
    }

    private suspend fun getFavoritesList(): List<FavoriteRoute> {
        return prefs.favoritesFlow.first()
    }

    private fun createFallbackStation(id: String): KrlStation {
        val code = extractCode(id)
        return KrlStation(
            id = id,
            code = code,
            name = code,
            officialName = code,
            lines = emptyList()
        )
    }

    private fun extractCode(stationId: String): String =
        stationId.substringAfter("-", stationId)

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )
}
