package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.TransferWithinAStation
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DepartureItem
import com.example.data.model.RouteJourneyData
import com.example.data.model.RouteLegSummary
import com.example.data.model.TrainPositionEstimate
import com.example.ui.JourneyUiState
import com.example.ui.KrlAppUiState
import com.example.ui.PickerTarget
import com.example.ui.components.InfoPill
import com.example.ui.components.LineBadge
import com.example.ui.components.StationCodeChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.parseHexColor
import com.example.util.JakartaTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: KrlAppUiState,
    onOpenPicker: (PickerTarget) -> Unit,
    onSwapStations: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPinWidget: () -> Unit,
    onOpenPositionTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero header banner
                item {
                    HeroHeaderBanner(
                        uiState = uiState,
                        onToggleFavorite = onToggleFavorite,
                        onRefresh = onRefresh,
                        onPinWidget = onPinWidget
                    )
                }

                // Interactive Origin <-> Destination selector card
                item {
                    RouteSelectorCard(
                        uiState = uiState,
                        onOpenPicker = onOpenPicker,
                        onSwapStations = onSwapStations,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                when (val state = uiState.journeyState) {
                    is JourneyUiState.Loading -> {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 44.dp, horizontal = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator()
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Mengambil jadwal terbaru…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "api.commute.shiorilabs.id",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is JourneyUiState.Error -> {
                        item {
                            ErrorBannerCard(
                                message = state.message,
                                onRetry = onRefresh,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    is JourneyUiState.Success -> {
                        val journey = state.data

                        if (uiState.isRefreshing) {
                            item {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        // Quick metadata pills (fare, platform, headway, distance, stops)
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val accent = parseHexColor(journey.primaryLine.colorHex)
                                item {
                                    InfoPill(
                                        label = "Tarif",
                                        value = JakartaTime.formatRupiah(journey.totalFare),
                                        accentColor = accent
                                    )
                                }
                                journey.platformCode?.let { plat ->
                                    item {
                                        InfoPill(
                                            label = "Peron",
                                            value = plat,
                                            accentColor = accent
                                        )
                                    }
                                }
                                journey.headwayMinutes?.let { hw ->
                                    item {
                                        InfoPill(
                                            label = "Interval",
                                            value = "~$hw mnt",
                                            accentColor = accent
                                        )
                                    }
                                }
                                item {
                                    InfoPill(
                                        label = "Jarak",
                                        value = JakartaTime.formatDistanceKm(journey.totalDistanceM),
                                        accentColor = accent
                                    )
                                }
                                if (journey.transferCount > 0) {
                                    item {
                                        InfoPill(
                                            label = "Transit",
                                            value = "${journey.transferCount}×",
                                            accentColor = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }

                        // Hero Next Departure Card + mini position strip
                        item {
                            NextDepartureHeroCard(
                                journey = journey,
                                onOpenPositionTab = onOpenPositionTab,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        // Multi-leg transfer breakdown if route needs transit
                        if (journey.legs.size > 1) {
                            item {
                                TransferNoticeCard(
                                    legs = journey.legs,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        // Section header: Upcoming departures
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Keberangkatan Berikutnya",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${JakartaTime.currentDayLabel(journey.dayCode)} · ${journey.updatedAtLabel} WIB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (journey.upcomingDepartures.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Belum ada keberangkatan dalam 3 jam ke depan",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Coba cek lagi pada jam operasional KRL atau tukar arah stasiun.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(
                                items = journey.upcomingDepartures,
                                key = { "${it.tripNumber}_${it.departureTime}" }
                            ) { item ->
                                DepartureRowCard(
                                    departure = item,
                                    isNext = item == journey.upcomingDepartures.firstOrNull(),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }

                        // Source attribution footer
                        item {
                            Text(
                                text = stringResource(R.string.attribution_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroHeaderBanner(
    uiState: KrlAppUiState,
    onToggleFavorite: () -> Unit,
    onRefresh: () -> Unit,
    onPinWidget: () -> Unit
) {
    val journey = (uiState.journeyState as? JourneyUiState.Success)?.data
    val lineColor = parseHexColor(journey?.primaryLine?.colorHex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_krl_hero_1797876994792),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xCC0B1120),
                            Color(0x880B1120),
                            Color(0xEE0B1120)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = lineColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Train,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = journey?.primaryLine?.name ?: "Commuter Line",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onToggleFavorite,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("favorite_route_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isCurrentRouteFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = stringResource(R.string.cd_favorite_route),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onPinWidget,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("pin_widget_header_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = stringResource(R.string.cd_pin_widget),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onRefresh,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("refresh_schedule_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column {
                Text(
                    text = "Jadwal KRL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Tersinkron ke widget layar utama · data.commute.shiorilabs.id",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RouteSelectorCard(
    uiState: KrlAppUiState,
    onOpenPicker: (PickerTarget) -> Unit,
    onSwapStations: () -> Unit,
    modifier: Modifier = Modifier
) {
    val journey = (uiState.journeyState as? JourneyUiState.Success)?.data
    val lineHex = journey?.primaryLine?.colorHex ?: "#EE3D43"
    val originName = uiState.originStation?.name ?: journey?.origin?.name ?: uiState.originId.substringAfter("-")
    val originCode = uiState.originStation?.code ?: journey?.origin?.code ?: uiState.originId.substringAfter("-")
    val destName = uiState.destinationStation?.name ?: journey?.destination?.name ?: uiState.destinationId.substringAfter("-")
    val destCode = uiState.destinationStation?.code ?: journey?.destination?.code ?: uiState.destinationId.substringAfter("-")

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Origin row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenPicker(PickerTarget.ORIGIN) }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("select_origin_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StationCodeChip(code = originCode, lineColorHex = lineHex)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STASIUN ASAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = originName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Ubah stasiun asal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalIconButton(
                    onClick = onSwapStations,
                    modifier = Modifier.testTag("swap_stations_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = stringResource(R.string.cd_swap_stations)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            // Destination row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenPicker(PickerTarget.DESTINATION) }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
                    .testTag("select_destination_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StationCodeChip(code = destCode, lineColorHex = lineHex)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STASIUN TUJUAN",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = destName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Ubah stasiun tujuan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NextDepartureHeroCard(
    journey: RouteJourneyData,
    onOpenPositionTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lineColor = parseHexColor(journey.primaryLine.colorHex)
    val next = journey.upcomingDepartures.firstOrNull()
    val heroEstimate = journey.positionEstimates.firstOrNull { !it.isApproachingOrigin }
        ?: journey.positionEstimates.firstOrNull()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPositionTab)
            .testTag("next_departure_hero_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LineBadge(
                    lineCode = journey.primaryLine.lineCode,
                    colorHex = journey.primaryLine.colorHex,
                    size = 30.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KERETA BERIKUTNYA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (next != null) "KA ${next.tripNumber} · Tujuan ${next.boundFor}" else "Belum ada jadwal aktif",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = lineColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Est. jadwal",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = lineColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (next != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    AnimatedContent(
                        targetState = JakartaTime.formatCountdown(next.minutesUntil),
                        label = "countdown"
                    ) { countdown ->
                        Text(
                            text = countdown,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp,
                            color = lineColor,
                            lineHeight = 40.sp
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${next.departureTime} WIB",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = buildString {
                                next.etaDestinationTime?.let { append("Tiba $it") }
                                next.durationMinutes?.let { append(" (${JakartaTime.formatDurationMinutes(it)})") }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mini position progress strip
            MiniPositionStrip(
                originCode = journey.origin.code,
                destCode = journey.destination.code,
                lineColor = lineColor,
                estimate = heroEstimate
            )
        }
    }
}

@Composable
private fun MiniPositionStrip(
    originCode: String,
    destCode: String,
    lineColor: Color,
    estimate: TrainPositionEstimate?
) {
    val trackBg = MaterialTheme.colorScheme.surfaceVariant
    val dotProgress = (estimate?.progressFraction ?: 0f).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = estimate?.statusLabel ?: "Ketuk untuk lihat peta lintasan",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Lihat posisi kereta",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = originCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(16.dp)
                ) {
                    val y = size.height / 2f
                    val startX = 6.dp.toPx()
                    val endX = size.width - 6.dp.toPx()
                    // Base rail track
                    drawLine(
                        color = trackBg,
                        start = Offset(startX, y),
                        end = Offset(endX, y),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Active progress
                    val markerX = startX + (endX - startX) * dotProgress
                    drawLine(
                        color = lineColor,
                        start = Offset(startX, y),
                        end = Offset(markerX, y),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // End nodes
                    drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(startX, y))
                    drawCircle(color = trackBg, radius = 4.5.dp.toPx(), center = Offset(endX, y))
                    // Moving train marker
                    drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(markerX, y))
                    drawCircle(color = lineColor, radius = 5.5.dp.toPx(), center = Offset(markerX, y))
                    drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = Offset(markerX, y))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = destCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TransferNoticeCard(
    legs: List<RouteLegSummary>,
    modifier: Modifier = Modifier
) {
    val rideLegs = legs.filter { it.type.equals("RIDE", ignoreCase = true) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.TransferWithinAStation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Rute memerlukan ${rideLegs.size - 1}× transit",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            rideLegs.forEachIndexed { idx, leg ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LineBadge(lineCode = leg.lineCode, colorHex = leg.lineColorHex, size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${leg.fromName} → ${leg.toName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${leg.stationCount} st.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (idx < rideLegs.lastIndex) {
                    Text(
                        text = "  ↳ Ganti kereta di Stasiun ${leg.toName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DepartureRowCard(
    departure: DepartureItem,
    isNext: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = parseHexColor(departure.lineColorHex)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isNext) lineColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isNext) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time block
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = departure.departureTime,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                departure.etaDestinationTime?.let { eta ->
                    Text(
                        text = "Tiba $eta",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Line + destination info
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(lineColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = departure.boundFor,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("KA ${departure.tripNumber}")
                        departure.platformCode?.let { append(" · Peron $it") }
                        departure.durationMinutes?.let { append(" · ${JakartaTime.formatDurationMinutes(it)}") }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Countdown pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isNext) lineColor else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = JakartaTime.formatCountdown(departure.minutesUntil),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isNext) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ErrorBannerCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Gagal memuat jadwal",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("retry_schedule_button")
            ) {
                Text("Coba Lagi")
            }
        }
    }
}
