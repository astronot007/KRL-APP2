package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiEnvelope<T>(
    val status: Int = 200,
    val data: T? = null,
    val error: ApiErrorDto? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorDto(
    val code: String? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class OperatorDto(
    val code: String,
    val name: String,
    val timezone: String? = null,
    val lines: List<LineDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LineDto(
    val lineCode: String,
    val name: String,
    val colorCode: String? = null,
    val mode: String? = null,
    val searchable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class StationDto(
    val id: String,
    val name: String,
    val officialName: String? = null,
    val code: String,
    val regionCode: String? = null,
    val operator: String = "KCI",
    val lines: List<String> = emptyList(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val score: Int? = null,
    val searchable: Boolean = true
)

@JsonClass(generateAdapter = true)
data class ScheduleItemDto(
    val id: String? = null,
    val stationId: String? = null,
    val tripNumber: String? = null,
    val estimatedDeparture: String? = null,
    val estimatedArrival: String? = null,
    val boundFor: String? = null,
    val lineCode: String? = null,
    val dayMask: Int? = null
)

@JsonClass(generateAdapter = true)
data class GroupedLineTimetableDto(
    val line: String,
    val timetable: List<DirectionGroupDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DirectionGroupDto(
    val key: String,
    val label: List<String> = emptyList(),
    val platformCode: String? = null,
    val destinations: List<DestinationGroupDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DestinationGroupDto(
    val boundFor: String,
    val via: String? = null,
    val schedules: List<GroupedScheduleDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GroupedScheduleDto(
    val tripNumber: String? = null,
    val estimatedDeparture: String,
    val boundFor: String,
    val lineCode: String
)

@JsonClass(generateAdapter = true)
data class FareResultDto(
    val from: FareStationDto,
    val to: FareStationDto,
    val legs: List<FareLegDto> = emptyList(),
    val segments: List<FareSegmentDto> = emptyList(),
    val totalFare: Double? = null,
    val totalDistanceM: Double = 0.0,
    val transferCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class FareStationDto(
    val id: String,
    val name: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@JsonClass(generateAdapter = true)
data class FareLegDto(
    val type: String,
    val line: String? = null,
    val operator: String? = null,
    val from: FareStationDto,
    val to: FareStationDto,
    val stationCount: Int? = null,
    val stops: List<FareStationDto> = emptyList(),
    val headsign: String? = null,
    val distanceM: Double = 0.0,
    val platformCode: String? = null,
    val corridorLabel: String? = null
)

@JsonClass(generateAdapter = true)
data class FareSegmentDto(
    val operator: String? = null,
    val from: FareStationDto? = null,
    val to: FareStationDto? = null,
    val fare: Double? = null
)

@JsonClass(generateAdapter = true)
data class DensityResultDto(
    val day: String? = null,
    val hours: List<DensityHourDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DensityHourDto(
    val hour: Int,
    val level: DensityRangeDto? = null
)

@JsonClass(generateAdapter = true)
data class DensityRangeDto(
    val min: Int = 0,
    val max: Int = 0
)

@JsonClass(generateAdapter = true)
data class HeadwayRowDto(
    val line: String? = null,
    val headwayS: Int? = null,
    val source: String? = null
)

@JsonClass(generateAdapter = true)
data class LineDetailDto(
    val operator: OperatorDto? = null,
    val line: LineDto? = null,
    val segments: List<LineSegmentDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LineSegmentDto(
    val kind: String? = null,
    val stations: List<LineStationDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LineStationDto(
    val id: String,
    val code: String,
    val name: String,
    val stationNumber: String? = null,
    val isInterchange: Boolean = false
)
