package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DensityPoint
import com.example.data.model.RouteLegSummary
import com.example.data.model.TrainPositionEstimate
import com.example.ui.JourneyUiState
import com.example.ui.KrlAppUiState
import com.example.ui.components.LineBadge
import com.example.ui.components.StationCodeChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.parseHexColor
import com.example.util.JakartaTime

@Composable
fun PositionScreen(
    uiState: KrlAppUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedEstimateIndex by remember(uiState.journeyState) { mutableIntStateOf(0) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (val state = uiState.journeyState) {
            is JourneyUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is JourneyUiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            is JourneyUiState.Success -> {
                val journey = state.data
                val rideLeg = journey.legs.firstOrNull { it.type.equals("RIDE", ignoreCase = true) }
                val lineColor = parseHexColor(journey.primaryLine.colorHex)
                val estimates = journey.positionEstimates
                val selectedEstimate = estimates.getOrNull(selectedEstimateIndex) ?: estimates.firstOrNull()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Posisi & Lintasan",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${journey.origin.name} → ${journey.destination.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("refresh_position_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh)
                                )
                            }
                        }
                    }

                    // Transparent data source notice
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp).padding(top = 1.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Posisi kereta dihitung dari estimasi jadwal resmi data.commute.shiorilabs.id (API publik belum menyediakan GPS langsung).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    // Active trains selector chips
                    if (estimates.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(estimates) { idx, est ->
                                    val isSelected = idx == selectedEstimateIndex
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedEstimateIndex = idx },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Train,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (est.isApproachingOrigin) "KA ${est.tripNumber} (Berikutnya)"
                                                else "KA ${est.tripNumber} (Di Jalan)"
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = lineColor,
                                            selectedLabelColor = Color.White,
                                            selectedLeadingIconColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("select_train_estimate_$idx")
                                    )
                                }
                            }
                        }
                    }

                    // Selected train status highlight card
                    if (selectedEstimate != null) {
                        item {
                            ActiveTrainHighlightCard(
                                estimate = selectedEstimate,
                                lineCode = journey.primaryLine.lineCode,
                                lineColorHex = journey.primaryLine.colorHex
                            )
                        }
                    }

                    // Vertical Station Timeline for primary ride leg
                    if (rideLeg != null) {
                        item {
                            StationTimelineCard(
                                leg = rideLeg,
                                activeEstimate = selectedEstimate
                            )
                        }
                    }

                    // Station density chart from /density endpoint
                    if (journey.densityHours.isNotEmpty()) {
                        item {
                            StationDensityCard(
                                stationName = journey.origin.name,
                                points = journey.densityHours,
                                lineColor = lineColor
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTrainHighlightCard(
    estimate: TrainPositionEstimate,
    lineCode: String,
    lineColorHex: String
) {
    val lineColor = parseHexColor(lineColorHex)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LineBadge(lineCode = lineCode, colorHex = lineColorHex, size = 38.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = estimate.statusLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = lineColor,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = estimate.detailLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StationTimelineCard(
    leg: RouteLegSummary,
    activeEstimate: TrainPositionEstimate?
) {
    val lineColor = parseHexColor(leg.lineColorHex)
    val stops = leg.stops
    val activeStopIdx = if (activeEstimate != null && !activeEstimate.isApproachingOrigin && stops.size > 1) {
        (activeEstimate.progressFraction * (stops.size - 1)).toInt().coerceIn(0, stops.lastIndex - 1)
    } else if (activeEstimate?.isApproachingOrigin == true) {
        0
    } else {
        -1
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${leg.lineName} (${stops.size} Stasiun)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                leg.platformCode?.let { plat ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = lineColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Peron $plat",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = lineColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            stops.forEachIndexed { index, stop ->
                val isPassedStop = activeEstimate != null && !activeEstimate.isApproachingOrigin && index <= activeStopIdx
                val isTrainHere = activeEstimate != null && index == activeStopIdx
                val isTerminal = index == 0 || index == stops.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Vertical rail line + node dot
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(46.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            if (index > 0) {
                                drawLine(
                                    color = if (isPassedStop || isTrainHere) lineColor else lineColor.copy(alpha = 0.28f),
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, size.height / 2f),
                                    strokeWidth = 4.dp.toPx()
                                )
                            }
                            if (index < stops.lastIndex) {
                                drawLine(
                                    color = if (activeEstimate != null && !activeEstimate.isApproachingOrigin && index < activeStopIdx)
                                        lineColor else lineColor.copy(alpha = 0.28f),
                                    start = Offset(cx, size.height / 2f),
                                    end = Offset(cx, size.height),
                                    strokeWidth = 4.dp.toPx()
                                )
                            }
                            val radius = if (isTerminal) 7.dp.toPx() else 5.dp.toPx()
                            drawCircle(
                                color = if (isTerminal || isPassedStop || isTrainHere) lineColor else Color.White,
                                radius = radius,
                                center = Offset(cx, size.height / 2f)
                            )
                            drawCircle(
                                color = lineColor,
                                radius = radius,
                                center = Offset(cx, size.height / 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                            )
                        }
                        if (isTrainHere) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(lineColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Train,
                                    contentDescription = "Estimasi posisi kereta",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stop.name,
                            style = if (isTerminal || isTrainHere) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isTerminal || isTrainHere) FontWeight.Bold else FontWeight.Normal,
                            color = if (isTrainHere) lineColor else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        when {
                            stop.isOrigin -> Text(
                                text = "Stasiun asal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            stop.isDestination -> Text(
                                text = "Stasiun akhir segmen ini",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            stop.isTransfer -> Text(
                                text = "Titik transit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            isTrainHere && !activeEstimate!!.isApproachingOrigin -> Text(
                                text = "Est. kereta melintas menuju ${activeEstimate.nextStopName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = lineColor
                            )
                        }
                    }

                    StationCodeChip(
                        code = stop.code,
                        lineColorHex = leg.lineColorHex
                    )
                }
            }
        }
    }
}

@Composable
private fun StationDensityCard(
    stationName: String,
    points: List<DensityPoint>,
    lineColor: Color
) {
    val currentHour = remember { JakartaTime.currentHour() }
    val maxVal = (points.maxOfOrNull { it.maxLevel } ?: 3).coerceAtLeast(3).toFloat()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Text(
                text = "Perkiraan Kepadatan · $stationName",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Berdasarkan pola harian stasiun (jam $currentHour:00 disorot)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            val barInactive = MaterialTheme.colorScheme.surfaceVariant
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val count = points.size.coerceAtLeast(1)
                val gap = 4.dp.toPx()
                val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                points.forEachIndexed { idx, pt ->
                    val normalized = ((pt.maxLevel.coerceAtLeast(0).toFloat() + 0.35f) / (maxVal + 0.5f))
                        .coerceIn(0.12f, 1f)
                    val barHeight = size.height * normalized
                    val x = idx * (barWidth + gap)
                    val y = size.height - barHeight
                    val isNow = pt.hour == currentHour
                    drawRoundRect(
                        color = if (isNow) lineColor else if (pt.maxLevel >= 2) lineColor.copy(alpha = 0.45f) else barInactive,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val first = points.firstOrNull()?.hour ?: 4
                val mid = points.getOrNull(points.size / 2)?.hour ?: 13
                val last = points.lastOrNull()?.hour ?: 23
                Text(
                    text = String.format("%02d:00", first),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format("%02d:00", mid),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = String.format("%02d:00", last),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
