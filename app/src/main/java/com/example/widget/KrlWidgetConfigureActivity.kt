package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.data.model.DefaultKrlData
import com.example.data.model.KrlLineInfo
import com.example.data.model.KrlStation
import com.example.data.repository.KrlRepository
import com.example.ui.PickerTarget
import com.example.ui.components.StationCodeChip
import com.example.ui.components.StationPickerSheet
import com.example.ui.theme.JadwalKrlTheme
import kotlinx.coroutines.launch

class KrlWidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setResult(RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val repo = KrlRepository(applicationContext)

        setContent {
            JadwalKrlTheme {
                WidgetConfigureContent(
                    repo = repo,
                    appWidgetId = appWidgetId,
                    onComplete = {
                        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(RESULT_OK, resultValue)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigureContent(
    repo: KrlRepository,
    appWidgetId: Int,
    onComplete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var stations by remember { mutableStateOf<List<KrlStation>>(emptyList()) }
    var linesMap by remember { mutableStateOf<Map<String, KrlLineInfo>>(DefaultKrlData.defaultLines) }
    var isLoadingStations by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var originId by remember { mutableStateOf(DefaultKrlData.DEFAULT_ORIGIN_ID) }
    var destId by remember { mutableStateOf(DefaultKrlData.DEFAULT_DEST_ID) }
    var activePicker by remember { mutableStateOf<PickerTarget?>(null) }

    LaunchedEffect(Unit) {
        val (savedO, savedD) = repo.prefs.getWidgetRoutePair(appWidgetId)
        originId = savedO
        destId = savedD
        runCatching { repo.loadStationsAndLines(forceRefresh = false) }
            .onSuccess { (st, ln) ->
                stations = st
                linesMap = ln
            }
        if (stations.isEmpty()) {
            runCatching { repo.loadStationsAndLines(forceRefresh = true) }
                .onSuccess { (st, ln) ->
                    stations = st
                    linesMap = ln
                }
        }
        isLoadingStations = false
    }

    val originStation = stations.firstOrNull { it.id == originId }
    val destStation = stations.firstOrNull { it.id == destId }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .safeDrawingPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Atur Widget Jadwal KRL",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pilih stasiun asal dan tujuan yang ingin ditampilkan langsung di layar utama.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activePicker = PickerTarget.ORIGIN }
                            .padding(vertical = 10.dp)
                            .testTag("cfg_origin_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StationCodeChip(code = originStation?.code ?: originId.substringAfter("-"))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stasiun Asal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = originStation?.name ?: originId.substringAfter("-"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        FilledTonalIconButton(
                            onClick = {
                                val tmp = originId
                                originId = destId
                                destId = tmp
                            },
                            modifier = Modifier.testTag("cfg_swap_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Tukar stasiun"
                            )
                        }
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activePicker = PickerTarget.DESTINATION }
                            .padding(vertical = 10.dp)
                            .testTag("cfg_dest_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StationCodeChip(code = destStation?.code ?: destId.substringAfter("-"))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Stasiun Tujuan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = destStation?.name ?: destId.substringAfter("-"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (isSaving) return@Button
                    isSaving = true
                    scope.launch {
                        repo.prefs.setWidgetRoutePair(appWidgetId, originId, destId)
                        val result = repo.fetchRouteJourney(originId, destId)
                        result.onSuccess { journey ->
                            repo.prefs.saveWidgetSnapshotForId(appWidgetId, journey.widgetSnapshot)
                        }
                        val manager = GlanceAppWidgetManager(context)
                        manager.getGlanceIds(KrlWidget::class.java).forEach { id ->
                            if (manager.getAppWidgetId(id) == appWidgetId) {
                                KrlWidget().update(context, id)
                            }
                        }
                        onComplete()
                    }
                },
                enabled = !isSaving && originId != destId,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("cfg_save_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(22.dp).width(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Pasang Widget")
                }
            }
        }
    }

    activePicker?.let { target ->
        StationPickerSheet(
            title = if (target == PickerTarget.ORIGIN) "Pilih Stasiun Asal" else "Pilih Stasiun Tujuan",
            stations = stations,
            linesMap = linesMap,
            selectedStationId = if (target == PickerTarget.ORIGIN) originId else destId,
            isLoading = isLoadingStations,
            onSelect = { st ->
                if (target == PickerTarget.ORIGIN) {
                    if (st.id == destId) destId = originId
                    originId = st.id
                } else {
                    if (st.id == originId) originId = destId
                    destId = st.id
                }
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}
