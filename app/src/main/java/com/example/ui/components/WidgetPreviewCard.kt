package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.WidgetSnapshot
import com.example.data.model.WidgetThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.parseHexColor
import com.example.util.JakartaTime

@Composable
fun WidgetPreviewCard(
    snapshot: WidgetSnapshot?,
    themeMode: WidgetThemeMode,
    modifier: Modifier = Modifier
) {
    val useDark = when (themeMode) {
        WidgetThemeMode.DARK -> true
        WidgetThemeMode.LIGHT -> false
        WidgetThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val widgetBg = if (useDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val panelBg = if (useDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
    val primaryText = if (useDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryText = if (useDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val lineColor = parseHexColor(snapshot?.lineColorHex, Color(0xFFEE3D43))
    val dividerColor = if (useDark) Color(0xFF334155) else Color(0xFFE2E8F0)

    // Mock wallpaper frame to preview how the widget sits on a home screen
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF0F172A))
                )
            )
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(widgetBg)
                .border(
                    width = 1.dp,
                    color = if (useDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(22.dp)
                )
                .padding(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LineBadge(
                    lineCode = snapshot?.lineCode ?: "B",
                    colorHex = snapshot?.lineColorHex ?: "#EE3D43",
                    size = 24.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${snapshot?.originName ?: "Depok"} → ${snapshot?.destinationName ?: "Manggarai"}",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        snapshot?.platformCode?.let { append("Peron $it · ") }
                        append("Arah ${snapshot?.headsign ?: "Jakarta Kota"}")
                    }
                    Text(
                        text = subtitle,
                        fontSize = 10.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(panelBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(panelBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(panelBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (snapshot?.nextMinutesUntil != null) {
                            JakartaTime.formatCountdown(snapshot.nextMinutesUntil)
                        } else "5 mnt",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = lineColor
                    )
                    Text(
                        text = snapshot?.positionLabel ?: "Est. mendekati stasiun",
                        fontSize = 10.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = snapshot?.nextDepartureTime ?: "08:12",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = primaryText
                    )
                    Text(
                        text = buildString {
                            snapshot?.nextEtaTime?.let { append("Tiba $it") }
                            if (snapshot?.totalFare != null) {
                                if (isNotEmpty()) append(" · ")
                                append(JakartaTime.formatRupiah(snapshot.totalFare))
                            }
                        }.ifEmpty { "Tiba 08:49 · Rp 3.000" },
                        fontSize = 10.sp,
                        color = secondaryText
                    )
                }
            }

            // Upcoming preview rows
            val previewRows = snapshot?.upcoming?.drop(1)?.take(2).orEmpty()
            if (previewRows.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                previewRows.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = dividerColor
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.departureTime,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = primaryText
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "KA ${row.tripNumber} · ${row.boundFor}",
                            fontSize = 11.sp,
                            color = secondaryText,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = JakartaTime.formatCountdown(row.minutesUntil),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = lineColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Est. jadwal · ${JakartaTime.currentDayLabel(snapshot?.dayCode ?: "WD")}",
                    fontSize = 9.sp,
                    color = secondaryText
                )
                Text(
                    text = "Update ${snapshot?.updatedAtLabel ?: "--:--"} WIB",
                    fontSize = 9.sp,
                    color = secondaryText
                )
            }
        }
    }
}
