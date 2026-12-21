package com.example.data.api

import com.example.data.model.ApiEnvelope
import com.example.data.model.DensityResultDto
import com.example.data.model.FareResultDto
import com.example.data.model.GroupedLineTimetableDto
import com.example.data.model.HeadwayRowDto
import com.example.data.model.LineDetailDto
import com.example.data.model.OperatorDto
import com.example.data.model.ScheduleItemDto
import com.example.data.model.StationDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface CommuteApiService {

    @GET("operators")
    suspend fun getOperators(): ApiEnvelope<List<OperatorDto>>

    @GET("stations/KCI")
    suspend fun getKciStations(): ApiEnvelope<List<StationDto>>

    @GET("stations/{operator}/{stationCode}/timetable")
    suspend fun getStationTimetable(
        @Path("operator") operator: String,
        @Path("stationCode") stationCode: String,
        @Query("day") day: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): ApiEnvelope<List<ScheduleItemDto>>

    @GET("stations/{operator}/{stationCode}/timetable/grouped")
    suspend fun getGroupedTimetable(
        @Path("operator") operator: String,
        @Path("stationCode") stationCode: String,
        @Query("day") day: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null
    ): ApiEnvelope<List<GroupedLineTimetableDto>>

    @GET("stations/{operator}/{stationCode}/density")
    suspend fun getStationDensity(
        @Path("operator") operator: String,
        @Path("stationCode") stationCode: String,
        @Query("day") day: String? = null
    ): ApiEnvelope<DensityResultDto>

    @GET("stations/{operator}/{stationCode}/headway")
    suspend fun getStationHeadway(
        @Path("operator") operator: String,
        @Path("stationCode") stationCode: String,
        @Query("day") day: String? = null,
        @Query("hour") hour: Int? = null
    ): ApiEnvelope<List<HeadwayRowDto>>

    @GET("fares/{from}/{to}")
    suspend fun getFareRoute(
        @Path("from") fromStationId: String,
        @Path("to") toStationId: String
    ): ApiEnvelope<FareResultDto>

    @GET("lines/{operator}/{lineCode}")
    suspend fun getLineDetail(
        @Path("operator") operator: String,
        @Path("lineCode") lineCode: String
    ): ApiEnvelope<LineDetailDto>
}

object CommuteApiClient {
    const val BASE_URL = "https://api.commute.shiorilabs.id/"

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "JadwalKRL-Android/1.0")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    val service: CommuteApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(CommuteApiService::class.java)
    }
}
