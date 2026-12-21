package com.example.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.KrlPreferencesStore
import com.example.data.model.WidgetSnapshot
import com.example.data.model.WidgetThemeMode
import com.example.data.repository.KrlRepository
import com.example.ui.theme.parseHexColor
import com.example.util.JakartaTime

class KrlWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_COMPACT, SIZE_STANDARD, SIZE_TALL)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = KrlPreferencesStore(context)
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(id)
        val themeMode = prefs.getWidgetTheme()
        val isSystemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val useDark = when (themeMode) {
            WidgetThemeMode.DARK -> true
            WidgetThemeMode.LIGHT -> false
            WidgetThemeMode.SYSTEM -> isSystemDark
        }

        // Load cached snapshot fast, otherwise fetch once
        var snapshot = prefs.getWidgetSnapshotForId(appWidgetId)
        if (snapshot == null) {
            val (originId, destId) = prefs.getWidgetRoutePair(appWidgetId)
            val repo = KrlRepository(context, prefs = prefs)
            repo.fetchRouteJourney(originId, destId).onSuccess { journey ->
                snapshot = journey.widgetSnapshot
                prefs.saveWidgetSnapshotForId(appWidgetId, journey.widgetSnapshot)
            }.onFailure { err ->
                snapshot = WidgetSnapshot(
                    originId = originId,
                    originCode = originId.substringAfter("-", originId),
                    originName = originId.substringAfter("-", originId),
                    destinationId = destId,
                    destinationCode = destId.substringAfter("-", destId),
                    destinationName = destId.substringAfter("-", destId),
                    lineCode = "B",
                    lineName = "Commuter Line",
                    lineColorHex = "#EE3D43",
                    headsign = destId.substringAfter("-", destId),
                    platformCode = null,
                    totalFare = null,
                    transferCount = 0,
                    distanceM = 0.0,
                    stationCount = 0,
                    nextDepartureTime = null,
                    nextMinutesUntil = null,
                    nextEtaTime = null,
                    nextTripNumber = null,
                    positionLabel = "Ketuk muat ulang",
                    positionFraction = 0f,
                    upcoming = emptyList(),
                    updatedAtLabel = "--:--",
                    dayCode = JakartaTime.currentDayCode(),
                    errorMessage = err.message ?: "Gagal memuat jadwal"
                )
            }
        }

        provideContent {
            KrlWidgetContent(
                snapshot = snapshot,
                darkTheme = useDark
            )
        }
    }

    @Composable
    private fun KrlWidgetContent(
        snapshot: WidgetSnapshot?,
        darkTheme: Boolean
    ) {
        val size = LocalSize.current
        val isTall = size.height >= 165.dp
        val isWide = size.width >= 230.dp

        val bgColor = if (darkTheme) Color(0xFF0F172A) else Color(0xFFFFFFFF)
        val surfaceAlt = if (darkTheme) Color(0xFF1E293B) else Color(0xFFF1F5F9)
        val textPrimary = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        val textSecondary = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
        val dividerColor = if (darkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
        val lineColor = parseHexColor(snapshot?.lineColorHex, Color(0xFFEE3D43))
        val onLineColor = Color.White

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(bgColor))
                .cornerRadius(20.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top
        ) {
            // Top bar: Line pill + Route + Swap & Refresh actions
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Line badge
                Box(
                    modifier = GlanceModifier
                        .size(22.dp)
                        .background(ColorProvider(lineColor))
                        .cornerRadius(11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = snapshot?.lineCode ?: "K",
                        style = TextStyle(
                            color = ColorProvider(onLineColor),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.width(8.dp))

                // Origin -> Dest
                Column(modifier = GlanceModifier.defaultWeight()) {
                    val routeTitle = if (isWide) {
                        "${snapshot?.originName ?: "Depok"} → ${snapshot?.destinationName ?: "Manggarai"}"
                    } else {
                        "${snapshot?.originCode ?: "DP"} → ${snapshot?.destinationCode ?: "MRI"}"
                    }
                    Text(
                        text = routeTitle,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(textPrimary),
                            fontSize = if (isWide) 13.sp else 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (isWide) {
                        val sub = buildString {
                            snapshot?.platformCode?.let { append("Peron $it · ") }
                            append("Arah ${snapshot?.headsign ?: "-"}")
                        }
                        Text(
                            text = sub,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(textSecondary),
                                fontSize = 10.sp
                            )
                        )
                    }
                }

                // Swap button
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .background(ColorProvider(surfaceAlt))
                        .cornerRadius(14.dp)
                        .clickable(actionRunCallback<SwapRouteAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_swap),
                        contentDescription = "Tukar stasiun",
                        modifier = GlanceModifier.size(15.dp),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(ColorProvider(textPrimary))
                    )
                }

                Spacer(modifier = GlanceModifier.width(6.dp))

                // Refresh button
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .background(ColorProvider(surfaceAlt))
                        .cornerRadius(14.dp)
                        .clickable(actionRunCallback<RefreshWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Muat ulang",
                        modifier = GlanceModifier.size(15.dp),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(ColorProvider(textPrimary))
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (snapshot?.nextDepartureTime == null) {
                // Empty / Error state inside widget
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(ColorProvider(surfaceAlt))
                        .cornerRadius(12.dp)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = snapshot?.errorMessage ?: "Tidak ada jadwal aktif saat ini",
                        maxLines = 2,
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = 12.sp
                        )
                    )
                }
            } else {
                // Hero next departure panel
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(ColorProvider(surfaceAlt))
                        .cornerRadius(14.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = JakartaTime.formatCountdown(snapshot.nextMinutesUntil ?: 0),
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(lineColor),
                                fontSize = if (isWide) 20.sp else 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = snapshot.positionLabel,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(textSecondary),
                                fontSize = 10.sp
                            )
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = snapshot.nextDepartureTime,
                            style = TextStyle(
                                color = ColorProvider(textPrimary),
                                fontSize = if (isWide) 18.sp else 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        val etaInfo = buildString {
                            snapshot.nextEtaTime?.let { append("Tiba $it") }
                            if (isWide && snapshot.totalFare != null) {
                                if (isNotEmpty()) append(" · ")
                                append(JakartaTime.formatRupiah(snapshot.totalFare))
                            }
                        }
                        if (etaInfo.isNotEmpty()) {
                            Text(
                                text = etaInfo,
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(textSecondary),
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                // Upcoming rows for tall/wide layouts
                val rowsToShow = when {
                    isTall -> snapshot.upcoming.drop(1).take(4)
                    isWide -> snapshot.upcoming.drop(1).take(1)
                    else -> emptyList()
                }
                if (rowsToShow.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    rowsToShow.forEachIndexed { idx, row ->
                        if (idx > 0) {
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(ColorProvider(dividerColor))
                            ) {}
                            Spacer(modifier = GlanceModifier.height(3.dp))
                        }
                        Row(
                            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = row.departureTime,
                                style = TextStyle(
                                    color = ColorProvider(textPrimary),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = "KA ${row.tripNumber} · ${row.boundFor}",
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                                style = TextStyle(
                                    color = ColorProvider(textSecondary),
                                    fontSize = 11.sp
                                )
                            )
                            Text(
                                text = JakartaTime.formatCountdown(row.minutesUntil),
                                style = TextStyle(
                                    color = ColorProvider(lineColor),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Footer timestamp + source badge
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isWide) "Est. jadwal · ${JakartaTime.currentDayLabel(snapshot.dayCode)}" else "Est. jadwal",
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = 9.sp
                        )
                    )
                    Text(
                        text = "Update ${snapshot.updatedAtLabel} WIB",
                        style = TextStyle(
                            color = ColorProvider(textSecondary),
                            fontSize = 9.sp
                        )
                    )
                }
            }
        }
    }

    companion object {
        private val SIZE_COMPACT = DpSize(180.dp, 110.dp)
        private val SIZE_STANDARD = DpSize(250.dp, 110.dp)
        private val SIZE_TALL = DpSize(250.dp, 180.dp)
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(glanceId)
        val prefs = KrlPreferencesStore(context)
        val repo = KrlRepository(context, prefs = prefs)
        val (originId, destId) = prefs.getWidgetRoutePair(appWidgetId)

        repo.fetchRouteJourney(originId, destId).onSuccess { journey ->
            prefs.saveWidgetSnapshotForId(appWidgetId, journey.widgetSnapshot)
        }
        KrlWidget().update(context, glanceId)
    }
}

class SwapRouteAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val manager = GlanceAppWidgetManager(context)
        val appWidgetId = manager.getAppWidgetId(glanceId)
        val prefs = KrlPreferencesStore(context)
        val repo = KrlRepository(context, prefs = prefs)
        val (originId, destId) = prefs.getWidgetRoutePair(appWidgetId)

        prefs.setWidgetRoutePair(appWidgetId, destId, originId)
        repo.fetchRouteJourney(destId, originId).onSuccess { journey ->
            prefs.saveWidgetSnapshotForId(appWidgetId, journey.widgetSnapshot)
        }
        KrlWidget().update(context, glanceId)
    }
}
