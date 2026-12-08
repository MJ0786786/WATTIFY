package com.wattify.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import com.wattify.app.R
import com.wattify.app.data.BatteryReading
import com.wattify.app.data.ChargingSession
import com.wattify.app.data.ChargeStatus
import com.wattify.app.data.MonitorState
import com.wattify.app.data.SessionSample
import com.wattify.app.data.WattifyViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

private enum class MainTab { HOME, ANALYTICS, HISTORY, BATTERY, SETTINGS }
private enum class Measure(val titleId: Int, val unit: String) {
    POWER(R.string.metric_power, "W"), VOLTAGE(R.string.metric_voltage, "V"), CURRENT(R.string.metric_current, "mA"), TEMP(R.string.metric_temperature, "°C"), LEVEL(R.string.metric_level, "%")
}

@Composable
fun WattifyApp(viewModel: WattifyViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var settingsPage by rememberSaveable { mutableStateOf("") }
    var selectedSessionId by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var range by rememberSaveable { mutableStateOf(5) }
    var measure by rememberSaveable { mutableStateOf(Measure.POWER.name) }
    var historyRange by rememberSaveable { mutableStateOf("all") }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch { viewModel.setAlerts(granted) }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) exportCsv(context, uri, state.sessions)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val session = state.sessions.firstOrNull { it.id == selectedSessionId }
        if (uri != null && session != null) {
            scope.launch { exportPdf(context, uri, session, viewModel.loadSessionSamples(session.id)) }
        }
    }
    val selectedSession = state.sessions.firstOrNull { it.id == selectedSessionId }
    var detailSamples by remember(selectedSessionId) { mutableStateOf(emptyList<SessionSample>()) }
    LaunchedEffect(selectedSessionId) {
        detailSamples = if (selectedSessionId.isNotBlank()) viewModel.loadSessionSamples(selectedSessionId) else emptyList()
    }
    BackHandler(enabled = settingsPage.isNotBlank() || selectedSessionId.isNotBlank()) {
        if (selectedSessionId.isNotBlank()) selectedSessionId = "" else settingsPage = ""
    }

    if (!state.preferences.onboardingComplete) {
        OnboardingScreen(onStart = { scope.launch { viewModel.finishOnboarding() } })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                val tabs = listOf(
                    Triple(MainTab.HOME, R.string.tab_home, Icons.Outlined.Home),
                    Triple(MainTab.ANALYTICS, R.string.tab_analytics, Icons.AutoMirrored.Outlined.ShowChart),
                    Triple(MainTab.HISTORY, R.string.tab_history, Icons.Outlined.History),
                    Triple(MainTab.BATTERY, R.string.tab_battery, Icons.Outlined.BatteryChargingFull),
                    Triple(MainTab.SETTINGS, R.string.tab_settings, Icons.Outlined.Settings)
                )
                tabs.forEach { (item, label, icon) ->
                    NavigationBarItem(
                        selected = tab == item && selectedSessionId.isBlank() && settingsPage.isBlank(),
                        onClick = { tab = item; selectedSessionId = ""; settingsPage = "" },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(stringResource(label), maxLines = 1, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        when {
            selectedSessionId.isNotBlank() && selectedSession != null -> SessionDetailScreen(
                session = selectedSession,
                samples = detailSamples,
                onBack = { selectedSessionId = "" },
                onExport = { pdfLauncher.launch("wattify-session-${selectedSession.startedAt}.pdf") },
                onShare = { shareSession(context, selectedSession) },
                modifier = Modifier.padding(padding)
            )
            settingsPage.isNotBlank() -> SettingsSubscreen(
                page = settingsPage,
                onBack = { settingsPage = "" },
                modifier = Modifier.padding(padding)
            )
            else -> when (tab) {
                MainTab.HOME -> HomeScreen(state, Modifier.padding(padding))
                MainTab.ANALYTICS -> AnalyticsScreen(state, range, { range = it }, measure, { measure = it }, Modifier.padding(padding))
                MainTab.HISTORY -> HistoryScreen(
                    state = state,
                    range = historyRange,
                    onRange = { historyRange = it },
                    onOpen = { selectedSessionId = it },
                    onClear = { showClearConfirm = true },
                    modifier = Modifier.padding(padding)
                )
                MainTab.BATTERY -> BatteryScreen(state, Modifier.padding(padding))
                MainTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onOpen = { settingsPage = it },
                    onTheme = { scope.launch { viewModel.setTheme(it) } },
                    onHaptics = { scope.launch { viewModel.setHaptics(it) } },
                    onAlerts = { enabled ->
                        if (!enabled) scope.launch { viewModel.setAlerts(false) }
                        else if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PermissionChecker.PERMISSION_GRANTED) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else scope.launch { viewModel.setAlerts(true) }
                    },
                    onAlert80 = { scope.launch { viewModel.setAlert80(it) } },
                    onAlert100 = { scope.launch { viewModel.setAlert100(it) } },
                    onCsv = { csvLauncher.launch("wattify-history.csv") },
                    onClear = { showClearConfirm = true },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.delete_confirm)) },
            confirmButton = {
                TextButton(onClick = { scope.launch { viewModel.clearHistory() }; showClearConfirm = false }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun OnboardingScreen(onStart: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().background(c.background).padding(horizontal = 26.dp, vertical = 34.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(22.dp))
                }
                Text("WATTIFY", fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 15.sp)
            }
            Spacer(Modifier.height(82.dp))
            Text(stringResource(R.string.welcome_title), fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.2).sp)
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.welcome_body), color = c.onSurfaceVariant, fontSize = 16.sp, lineHeight = 25.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Text(stringResource(R.string.welcome_note), color = c.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                Text(stringResource(R.string.start_monitoring), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun HomeScreen(state: MonitorState, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val r = state.reading
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("WATTIFY", fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.live_monitor), color = c.onSurfaceVariant, fontSize = 10.sp, letterSpacing = 1.3.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (r?.source != null) c.primary else c.outline))
                Text(if (r?.source != null) stringResource(R.string.charging).uppercase() else stringResource(R.string.not_charging).uppercase(), fontSize = 10.sp, letterSpacing = 0.8.sp, color = c.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(20.dp))
        Surface(color = c.surface, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 21.dp)) {
                Text(stringResource(R.string.real_time_power), fontSize = 10.sp, letterSpacing = 1.15.sp, color = c.onSurfaceVariant, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val watts = r?.estimatedBatteryPowerW
                    Text(watts?.let { String.format(Locale.getDefault(), "%.2f", it) } ?: "—", fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-2.5).sp, fontWeight = FontWeight.Medium)
                    Text("W", fontSize = 20.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(
                    when {
                        r == null -> stringResource(R.string.not_supported)
                        r.isCharging && r.estimatedBatteryPowerW == null -> stringResource(R.string.not_supported)
                        r.isCharging -> stringResource(R.string.battery_side_note)
                        else -> stringResource(R.string.not_charging)
                    },
                    fontSize = 12.sp,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(21.dp))
                HorizontalDivider(color = c.outline.copy(alpha = 0.35f))
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    BatteryGlyph(percent = r?.levelPercent, charging = r?.isCharging == true, modifier = Modifier.width(88.dp).height(42.dp))
                    Column {
                        Text(r?.levelPercent?.let { "$it%" } ?: "—", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                        Text(r?.let { statusLabel(it) } ?: stringResource(R.string.not_supported), fontSize = 12.sp, color = c.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("SENSOR READINGS", fontSize = 10.sp, letterSpacing = 1.1.sp, color = c.onSurfaceVariant, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(10.dp))
        Surface(color = c.surfaceVariant.copy(alpha = 0.65f), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCell(stringResource(R.string.voltage), r?.voltageMv?.let { String.format(Locale.getDefault(), "%.2f V", it / 1000f) } ?: stringResource(R.string.not_supported), Modifier.weight(1f))
                    MetricCell(stringResource(R.string.current), r?.let { reading -> reading.currentMa?.let { "${if (reading.status == ChargeStatus.DISCHARGING) "−" else ""}$it mA" } } ?: stringResource(R.string.not_supported), Modifier.weight(1f))
                }
                HorizontalDivider(color = c.outline.copy(alpha = 0.3f))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCell(stringResource(R.string.temperature), r?.temperatureC?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: stringResource(R.string.not_supported), Modifier.weight(1f))
                    MetricCell(stringResource(R.string.source), r?.source ?: stringResource(R.string.not_supported), Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.session), fontSize = 10.sp, letterSpacing = 1.1.sp, color = c.onSurfaceVariant, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(9.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            MetricCell(stringResource(R.string.duration), formatDuration(state.activeDurationSeconds), Modifier.weight(1f))
            MetricCell(stringResource(R.string.estimated_time), state.estimateMinutes?.let(::formatMinutes) ?: stringResource(R.string.not_enough_data), Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.actual_data_note), color = c.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BatteryGlyph(percent: Int?, charging: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val target = ((percent ?: 0).coerceIn(0, 100)) / 100f
    val animated by animateFloatAsState(target, label = "battery level")
    Canvas(modifier) {
        val bodyW = size.width * 0.89f
        val bodyH = size.height * 0.82f
        val top = (size.height - bodyH) / 2f
        drawRoundRect(color = c.outline, topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(bodyW, bodyH), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
        drawRoundRect(color = c.outline, topLeft = Offset(bodyW, size.height * 0.36f), size = androidx.compose.ui.geometry.Size(size.width - bodyW, size.height * 0.28f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        if (animated > 0f) {
            drawRoundRect(color = if (charging) c.primary else c.secondary, topLeft = Offset(4.dp.toPx(), top + 4.dp.toPx()), size = androidx.compose.ui.geometry.Size(((bodyW - 8.dp.toPx()) * animated).coerceAtLeast(0f), bodyH - 8.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label.uppercase(), fontSize = 9.sp, letterSpacing = 0.8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(5.dp))
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AnalyticsScreen(state: MonitorState, range: Int, onRange: (Int) -> Unit, metricName: String, onMetric: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val selectedMetric = Measure.valueOf(metricName)
    val now = System.currentTimeMillis()
    val filtered = state.liveSamples.filter { now - it.sampledAt <= range * 60_000L }
    val values = filtered.mapNotNull { it.value(selectedMetric) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        PageTitle(stringResource(R.string.tab_analytics), stringResource(R.string.actual_data_note))
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = range == 5, onClick = { onRange(5) }, label = { Text(stringResource(R.string.last_5_minutes)) })
            FilterChip(selected = range == 30, onClick = { onRange(30) }, label = { Text(stringResource(R.string.last_30_minutes)) })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Measure.entries.forEach { item ->
                FilterChip(selected = selectedMetric == item, onClick = { onMetric(item.name) }, label = { Text(stringResource(item.titleId), fontSize = 11.sp) })
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(color = c.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(selectedMetric.titleId), fontWeight = FontWeight.Medium)
                    Text(if (values.isNotEmpty()) "${formatValue(values.last(), selectedMetric)} ${selectedMetric.unit}" else stringResource(R.string.not_supported), color = c.onSurfaceVariant, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                if (values.size < 2) EmptyChartMessage() else ActualLineChart(filtered, selectedMetric, Modifier.fillMaxWidth().height(190.dp))
                if (values.size >= 2) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${range} min ago", color = c.onSurfaceVariant, fontSize = 10.sp)
                        Text("Now", color = c.onSurfaceVariant, fontSize = 10.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            MetricCell("Samples", values.size.toString(), Modifier.weight(1f))
            MetricCell("Peak", values.maxOrNull()?.let { "${formatValue(it, selectedMetric)} ${selectedMetric.unit}" } ?: stringResource(R.string.not_supported), Modifier.weight(1f))
            MetricCell("Mean", values.takeIf { it.isNotEmpty() }?.average()?.let { "${formatValue(it, selectedMetric)} ${selectedMetric.unit}" } ?: stringResource(R.string.not_supported), Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun EmptyChartMessage() {
    Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.no_samples), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable
private fun ActualLineChart(samples: List<SessionSample>, measure: Measure, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val data = samples.mapNotNull { sample -> sample.value(measure)?.let { sample.sampledAt to it } }
    if (data.size < 2) { EmptyChartMessage(); return }
    val minY = data.minOf { it.second }
    val maxY = data.maxOf { it.second }
    val spread = (maxY - minY).takeIf { it > 0.00001 } ?: max(1.0, kotlin.math.abs(maxY) * 0.05)
    Canvas(modifier) {
        val left = 6.dp.toPx()
        val right = size.width - 4.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = size.height - 12.dp.toPx()
        for (i in 0..3) {
            val y = top + (bottom - top) * i / 3f
            drawLine(c.outline.copy(alpha = 0.3f), Offset(left, y), Offset(right, y), 1.dp.toPx())
        }
        val path = Path()
        val points = data.mapIndexed { index, pair ->
            val x = left + (right - left) * index / (data.size - 1).toFloat()
            val y = bottom - (((pair.second - minY) / spread).toFloat() * (bottom - top))
            Offset(x, y)
        }
        points.forEachIndexed { index, point -> if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y) }
        drawPath(path, color = c.primary, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        points.forEach { drawCircle(color = c.primary, radius = 2.4.dp.toPx(), center = it) }
    }
}

private fun SessionSample.value(metric: Measure): Double? = when (metric) {
    Measure.POWER -> powerW
    Measure.VOLTAGE -> voltageMv?.div(1_000.0)
    Measure.CURRENT -> currentMa?.toDouble()
    Measure.TEMP -> temperatureC?.toDouble()
    Measure.LEVEL -> levelPercent?.toDouble()
}

@Composable
private fun HistoryScreen(state: MonitorState, range: String, onRange: (String) -> Unit, onOpen: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val now = System.currentTimeMillis()
    val sessions = state.sessions.filter {
        when (range) {
            "week" -> now - it.startedAt <= 7L * 24 * 60 * 60 * 1000
            "month" -> now - it.startedAt <= 30L * 24 * 60 * 60 * 1000
            else -> true
        }
    }
    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PageTitle(stringResource(R.string.tab_history), "${sessions.size} sessions saved locally")
                if (state.sessions.isNotEmpty()) Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.clear_history), modifier = Modifier.size(23.dp).clickable(onClick = onClear), tint = c.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("week" to "7 days", "month" to "30 days", "all" to "All").forEach { (key, label) ->
                    FilterChip(selected = range == key, onClick = { onRange(key) }, label = { Text(label) })
                }
            }
        }
        if (sessions.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(30.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.history_empty), color = c.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(sessions, key = { _, item -> item.id }) { index, session ->
                    val newDate = index == 0 || !sameDay(sessions[index - 1].startedAt, session.startedAt)
                    if (newDate) Text(formatDate(session.startedAt), fontSize = 11.sp, letterSpacing = 0.8.sp, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 5.dp))
                    SessionRow(session, onClick = { onOpen(session.id) })
                }
            }
        }
    }
}

@Composable
private fun SessionRow(session: ChargingSession, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 13.dp, horizontal = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${session.startPercent?.let { "$it%" } ?: "—"} → ${session.endPercent?.let { "$it%" } ?: "—"}", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text("${formatClock(session.startedAt)}  ·  ${session.source ?: stringResource(R.string.not_supported)}", color = c.onSurfaceVariant, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(session.averagePowerW?.let { String.format(Locale.getDefault(), "%.2f W avg", it) } ?: stringResource(R.string.not_supported), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(formatDuration(session.durationSeconds), color = c.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = c.outline.copy(alpha = 0.28f))
    }
}

@Composable
private fun SessionDetailScreen(session: ChargingSession, samples: List<SessionSample>, onBack: () -> Unit, onExport: () -> Unit, onShare: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp)) {
        BackTitle(stringResource(R.string.session_detail), onBack)
        Spacer(Modifier.height(8.dp))
        Text(formatDateTime(session.startedAt), fontSize = 13.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            MetricCell("Battery", "${session.startPercent?.let { "$it%" } ?: "—"} → ${session.endPercent?.let { "$it%" } ?: "—"}", Modifier.weight(1f))
            MetricCell(stringResource(R.string.duration), formatDuration(session.durationSeconds), Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        Surface(color = c.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                DetailRow(stringResource(R.string.average_power), session.averagePowerW?.let { String.format(Locale.getDefault(), "%.2f W", it) } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.maximum_power), session.maxPowerW?.let { String.format(Locale.getDefault(), "%.2f W", it) } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.temperature_range), if (session.minTemperatureC != null && session.maxTemperatureC != null) "${fmt(session.minTemperatureC)}–${fmt(session.maxTemperatureC)} °C" else stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.source), session.source ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.recorded_samples), samples.size.toString())
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.metric_power), fontSize = 12.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Surface(color = c.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            if (samples.mapNotNull { it.powerW }.size >= 2) ActualLineChart(samples, Measure.POWER, Modifier.fillMaxWidth().height(170.dp).padding(12.dp)) else EmptyChartMessage()
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onExport, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.export_pdf))
            }
            OutlinedButton(onClick = onShare, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BatteryScreen(state: MonitorState, modifier: Modifier = Modifier) {
    val r = state.reading
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        PageTitle(stringResource(R.string.tab_battery), "Hardware-reported details")
        Spacer(Modifier.height(18.dp))
        Surface(color = c.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                DetailRow(stringResource(R.string.battery_status), r?.let(::statusLabel) ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.technology), r?.technology ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.temperature), r?.temperatureC?.let { "${fmt(it)} °C" } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.voltage), r?.voltageMv?.let { "${String.format(Locale.getDefault(), "%.3f", it / 1000f)} V  ·  ${it} mV" } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.current), r?.currentMa?.let { "$it mA" } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.charge_counter), r?.chargeCounterMah?.let { "${String.format(Locale.getDefault(), "%.0f", it)} mAh" } ?: stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.full_capacity), stringResource(R.string.not_supported))
                DetailRow(stringResource(R.string.design_capacity), stringResource(R.string.not_supported))
            }
        }
        Spacer(Modifier.height(18.dp))
        InfoBlock(stringResource(R.string.health_title), stringResource(R.string.health_body))
        Spacer(Modifier.height(12.dp))
        InfoBlock(stringResource(R.string.care_title), stringResource(R.string.care_body))
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun SettingsScreen(
    state: MonitorState,
    onOpen: (String) -> Unit,
    onTheme: (String) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onAlerts: (Boolean) -> Unit,
    onAlert80: (Boolean) -> Unit,
    onAlert100: (Boolean) -> Unit,
    onCsv: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        PageTitle(stringResource(R.string.tab_settings), "Preferences and data")
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.appearance).uppercase(), fontSize = 10.sp, letterSpacing = 1.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("system" to stringResource(R.string.theme_system), "light" to stringResource(R.string.theme_light), "dark" to stringResource(R.string.theme_dark), "amoled" to stringResource(R.string.theme_amoled)).forEach { (value, label) ->
                FilterChip(selected = state.preferences.theme == value, onClick = { onTheme(value) }, label = { Text(label, fontSize = 10.sp) })
            }
        }
        Spacer(Modifier.height(14.dp))
        PreferenceRow(stringResource(R.string.haptics), "Small touch feedback", state.preferences.haptics, onHaptics, state.preferences.haptics)
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.notifications).uppercase(), fontSize = 10.sp, letterSpacing = 1.sp, color = c.onSurfaceVariant)
        Text(stringResource(R.string.alerts_description), color = c.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
        PreferenceRow(stringResource(R.string.notifications), "Optional Android notifications", state.preferences.alertsEnabled, onAlerts, state.preferences.haptics)
        if (state.preferences.alertsEnabled) {
            PreferenceRow(stringResource(R.string.alert_80), "Battery level threshold", state.preferences.alertAt80, onAlert80, state.preferences.haptics)
            PreferenceRow(stringResource(R.string.alert_100), "Full charge threshold", state.preferences.alertAt100, onAlert100, state.preferences.haptics)
        }
        Spacer(Modifier.height(18.dp))
        Text("YOUR DATA", fontSize = 10.sp, letterSpacing = 1.sp, color = c.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        SettingsLink(Icons.Outlined.FileDownload, stringResource(R.string.export_csv), onCsv)
        SettingsLink(Icons.Outlined.Palette, stringResource(R.string.appearance), { onOpen("appearance") })
        SettingsLink(Icons.Outlined.NotificationsActive, "Notification settings", { onOpen("notifications") })
        SettingsLink(Icons.Outlined.Info, stringResource(R.string.about), { onOpen("about") })
        SettingsLink(Icons.Outlined.PrivacyTip, stringResource(R.string.privacy), { onOpen("privacy") })
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.clear_history))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSubscreen(page: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val (title, body) = when (page) {
        "appearance" -> stringResource(R.string.appearance) to "Choose System, Light, Dark, or AMOLED black from Settings. The preference is stored on this device."
        "notifications" -> stringResource(R.string.notifications) to stringResource(R.string.alerts_description)
        "privacy" -> stringResource(R.string.privacy) to stringResource(R.string.privacy_body)
        else -> stringResource(R.string.about) to stringResource(R.string.about_body)
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
        BackTitle(title, onBack)
        Spacer(Modifier.height(18.dp))
        Text(body, fontSize = 15.sp, lineHeight = 23.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (page == "about") {
            Spacer(Modifier.height(18.dp))
            Text("Version 1.0.0  ·  Android 8.0+", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PreferenceRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, hapticsEnabled: Boolean = true) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = { value ->
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onCheckedChange(value)
        })
    }
}

@Composable
private fun SettingsLink(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 14.dp, horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(13.dp))
        Text(title, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun BackTitle(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", modifier = Modifier.size(23.dp).clickable(onClick = onBack))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.width(14.dp))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InfoBlock(title: String, body: String) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surfaceVariant.copy(alpha = 0.55f)).padding(16.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(body, color = c.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

private fun statusLabel(reading: BatteryReading): String = when (reading.status) {
    ChargeStatus.CHARGING -> "Charging"
    ChargeStatus.DISCHARGING -> "Discharging"
    ChargeStatus.FULL -> "Full"
    ChargeStatus.NOT_CHARGING -> "Connected · not charging"
    ChargeStatus.UNKNOWN -> "Not supported"
}

private fun formatDuration(seconds: Long): String = if (seconds < 0) "—" else {
    val minutes = seconds / 60
    val hours = minutes / 60
    if (hours > 0) String.format(Locale.getDefault(), "%d h %02d min", hours, minutes % 60) else String.format(Locale.getDefault(), "%d min", minutes)
}
private fun formatMinutes(minutes: Long): String = if (minutes >= 60) stringResourceSafeHours(minutes) else "$minutes min"
private fun stringResourceSafeHours(minutes: Long): String = String.format(Locale.getDefault(), "%d h %02d min", minutes / 60, minutes % 60)
private fun fmt(value: Float): String = String.format(Locale.getDefault(), "%.1f", value)
private fun formatValue(value: Double, metric: Measure): String = when (metric) {
    Measure.POWER, Measure.VOLTAGE, Measure.TEMP -> String.format(Locale.getDefault(), "%.2f", value)
    Measure.CURRENT, Measure.LEVEL -> String.format(Locale.getDefault(), "%.0f", value)
}
private fun formatDate(timestamp: Long): String = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(timestamp))
private fun formatDateTime(timestamp: Long): String = SimpleDateFormat("EEE, d MMM yyyy · h:mm a", Locale.getDefault()).format(Date(timestamp))
private fun formatClock(timestamp: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
private fun sameDay(a: Long, b: Long): Boolean = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(a)) == SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(b))

private fun exportCsv(context: Context, uri: Uri, sessions: List<ChargingSession>) {
    runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.appendLine("started_at,ended_at,start_percent,end_percent,duration_seconds,average_battery_side_w,maximum_battery_side_w,min_temperature_c,max_temperature_c,source")
            sessions.forEach { s ->
                val fields = listOf(
                    formatDateTime(s.startedAt), s.endedAt?.let(::formatDateTime).orEmpty(), s.startPercent?.toString().orEmpty(), s.endPercent?.toString().orEmpty(),
                    s.durationSeconds.toString(), s.averagePowerW?.toString().orEmpty(), s.maxPowerW?.toString().orEmpty(), s.minTemperatureC?.toString().orEmpty(), s.maxTemperatureC?.toString().orEmpty(), s.source.orEmpty()
                )
                writer.appendLine(fields.joinToString(",") { csvEscape(it) })
            }
        }
    }
}
private fun csvEscape(value: String): String = "\"${value.replace("\"", "\"\"")}\""

private fun exportPdf(context: Context, uri: Uri, session: ChargingSession, samples: List<SessionSample>) {
    runCatching {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(25, 29, 23); textSize = 18f }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 12f }
        var y = 72f
        page.canvas.drawText("WATTIFY  /  CHARGING SESSION", 48f, y, paint)
        y += 34f
        val rows = listOf(
            "Started: ${formatDateTime(session.startedAt)}",
            "Ended: ${session.endedAt?.let(::formatDateTime) ?: "Not recorded"}",
            "Battery: ${session.startPercent ?: "—"}% to ${session.endPercent ?: "—"}%",
            "Duration: ${formatDuration(session.durationSeconds)}",
            "Source: ${session.source ?: "Not supported"}",
            "Average battery-side power: ${session.averagePowerW?.let { "%.2f W".format(Locale.getDefault(), it) } ?: "Not supported"}",
            "Maximum battery-side power: ${session.maxPowerW?.let { "%.2f W".format(Locale.getDefault(), it) } ?: "Not supported"}",
            "Temperature range: ${session.minTemperatureC?.let(::fmt) ?: "—"} to ${session.maxTemperatureC?.let(::fmt) ?: "—"} °C",
            "Recorded sensor samples: ${samples.size}",
            "",
            "Power is an estimate at the battery and is not charger/adaptor output.",
            "Only values actually exposed by Android are included. Missing sensors are not inferred."
        )
        rows.forEach { line -> page.canvas.drawText(line, 48f, y, small); y += 24f }
        document.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use(document::writeTo)
        document.close()
    }
}

private fun shareSession(context: Context, session: ChargingSession) {
    val text = "WATTIFY charging session\n${formatDateTime(session.startedAt)}\nBattery ${session.startPercent ?: "—"}% → ${session.endPercent ?: "—"}%\nDuration ${formatDuration(session.durationSeconds)}\nAverage battery-side estimate: ${session.averagePowerW?.let { "%.2f W".format(Locale.getDefault(), it) } ?: "Not supported"}\nNot charger output."
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, "Share session"))
}
