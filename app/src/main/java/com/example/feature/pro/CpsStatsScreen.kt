package com.example.feature.pro

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.datastore.HudProConfig
import com.example.core.designsystem.NovaBadge
import com.example.core.designsystem.NovaCard
import com.example.core.device.SystemChecksSnapshot
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoSmall
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Live CPS Statistics & Device Info Monitor utility screen (Radial Utility Page).
 * Measures real touch / physical mouse click speed over a rolling 1-second window
 * and displays live hardware telemetry (Model, OS, Resolution, RAM, Battery level/temp).
 */
@Composable
fun CpsStatsScreen(
    systemChecks: SystemChecksSnapshot,
    hudProConfig: HudProConfig,
    onUpdateHudPro: (HudProConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val novaColors = LocalNovaColors.current

    val clickTimestamps = remember { mutableStateListOf<Long>() }
    var currentCps by remember { mutableIntStateOf(0) }
    var peakCps by remember { mutableIntStateOf(0) }
    var totalClicks by remember { mutableIntStateOf(0) }
    var lastRefreshMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Rolling 1-second CPS window updater
    LaunchedEffect(Unit) {
        while (true) {
            delay(100L)
            val now = System.currentTimeMillis()
            clickTimestamps.removeAll { now - it > 1000L }
            currentCps = clickTimestamps.size
            if (currentCps > peakCps) peakCps = currentCps
            lastRefreshMs = now
        }
    }

    val batteryInfo = remember(lastRefreshMs / 2000L) {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        pct to (tempTenths / 10.0f)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("cps_stats_screen"),
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cps_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "CPS & Device Monitor",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 24.dp))
                }
                HorizontalDivider(color = novaColors.border, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Interactive CPS Click / Tap Pad
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            val now = System.currentTimeMillis()
                            clickTimestamps.add(now)
                            totalClicks += 1
                            clickTimestamps.removeAll { now - it > 1000L }
                            currentCps = clickTimestamps.size
                            if (currentCps > peakCps) peakCps = currentCps
                        }
                        .testTag("cps_click_pad"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF00D2FF)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFF152A54), Color(0xFF091121)),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = Color(0xFF00D2FF))
                            Text(
                                text = "$currentCps CPS",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                            )
                            Text(
                                text = "Click mouse or tap rapidly here to measure CPS",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NovaBadge(text = "PEAK: $peakCps", tint = Color(0xFF22E54B))
                                NovaBadge(text = "TOTAL: $totalClicks", tint = Color(0xFF00D2FF))
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        clickTimestamps.clear()
                        currentCps = 0
                        peakCps = 0
                        totalClicks = 0
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset CPS Counters")
                }
            }

            // Live Device Info Monitor Card
            item {
                NovaCard(elevated = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Live Device Info Monitor", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MonitorLine("Device Model", "${Build.MANUFACTURER} ${Build.MODEL}")
                    MonitorLine("Android OS", "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    MonitorLine("Display Resolution", "${systemChecks.screenWidthPx} × ${systemChecks.screenHeightPx} px")
                    MonitorLine("Available / Total RAM", "${systemChecks.availableMemoryMb} MB / ${systemChecks.totalMemoryMb} MB")
                    MonitorLine(
                        "Battery Status",
                        if (batteryInfo.first >= 0) {
                            "${batteryInfo.first}% · ${String.format(Locale.US, "%.1f°C", batteryInfo.second)}"
                        } else {
                            "Unavailable"
                        },
                    )
                }
            }

            // Floating Monitor Overlay Switches
            item {
                NovaCard {
                    Text("Floating HUD Utility Monitors", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Device Info in Floating HUD", style = MaterialTheme.typography.bodyMedium)
                            Text("Live RAM & telemetry pill in overlay", style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
                        }
                        Switch(
                            checked = hudProConfig.showDeviceInfoMonitor,
                            onCheckedChange = { onUpdateHudPro(hudProConfig.copy(showDeviceInfoMonitor = it)) },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Keep Screen Awake (Screen Hang Off)", style = MaterialTheme.typography.bodyMedium)
                            Text("Prevents screen sleep while Floating HUD is active", style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
                        }
                        Switch(
                            checked = hudProConfig.keepScreenOn,
                            onCheckedChange = { onUpdateHudPro(hudProConfig.copy(keepScreenOn = it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorLine(label: String, value: String) {
    val novaColors = LocalNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = novaColors.textSecondary)
        Text(value, style = NovaMonoSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
