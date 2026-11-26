package com.example.feature.calibration

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.NovaCard
import com.example.core.designsystem.NovaWarningBanner
import com.example.core.model.CalibrationSnapshot
import com.example.core.model.CoordinateNormalizer
import com.example.ui.theme.LocalNovaColors
import com.example.ui.theme.NovaMonoMedium
import com.example.ui.theme.NovaMonoSmall
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    savedCalibration: CalibrationSnapshot,
    onSaveCalibration: (CalibrationSnapshot) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val config = LocalConfiguration.current
    val novaColors = LocalNovaColors.current

    val dm = context.resources.displayMetrics
    val orientation = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait"
    val safeInsets = WindowInsets.safeDrawing
    val topInset = safeInsets.getTop(density)
    val bottomInset = safeInsets.getBottom(density)
    val leftInset = safeInsets.getLeft(density, layoutDir)
    val rightInset = safeInsets.getRight(density, layoutDir)

    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var touchPx by remember { mutableStateOf<Offset?>(null) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("calibration_screen"),
        topBar = {
            TopAppBar(
                title = { Text("Display & Coordinate Calibration") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("calibration_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                NovaCard(elevated = true) {
                    Text("Live Display & Safe-Area Metrics", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Resolution: ${dm.widthPixels} × ${dm.heightPixels} px · ${dm.densityDpi} dpi",
                        style = NovaMonoMedium,
                        color = novaColors.cyan,
                    )
                    Text(
                        text = "Orientation: $orientation",
                        style = NovaMonoSmall,
                        color = novaColors.textSecondary,
                    )
                    Text(
                        text = "Safe Insets (px): top=$topInset bottom=$bottomInset left=$leftInset right=$rightInset",
                        style = NovaMonoSmall,
                        color = novaColors.textSecondary,
                    )
                    if (savedCalibration.calibratedAtIso.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Last calibrated: ${savedCalibration.calibratedAtIso} (${savedCalibration.widthPx}×${savedCalibration.heightPx})",
                            style = NovaMonoSmall,
                            color = novaColors.success,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveCalibration(
                                CalibrationSnapshot(
                                    widthPx = dm.widthPixels,
                                    heightPx = dm.heightPixels,
                                    densityDpi = dm.densityDpi,
                                    orientation = orientation,
                                    safeInsetTopPx = topInset,
                                    safeInsetBottomPx = bottomInset,
                                    safeInsetLeftPx = leftInset,
                                    safeInsetRightPx = rightInset,
                                ),
                            )
                        },
                        modifier = Modifier.testTag("save_calibration_button"),
                    ) {
                        Text("Save Display Calibration Snapshot")
                    }
                }
            }

            item {
                NovaCard {
                    Text("Normalized [0.0..1.0] Touch & Pointer Pad", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Touch or move pointer inside the pad to inspect normalized coordinate mapping. Nova Keymapper does not report fabricated injection latency.",
                        style = MaterialTheme.typography.bodySmall,
                        color = novaColors.textSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .onSizeChanged { padSize = it }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val evt = awaitPointerEvent()
                                        evt.changes.firstOrNull()?.let { touchPx = it.position }
                                    }
                                }
                            }
                            .testTag("calibration_touch_pad"),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, novaColors.cyan.copy(alpha = 0.45f)),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stepX = size.width / 4f
                                val stepY = size.height / 4f
                                for (i in 1..3) {
                                    drawLine(novaColors.canvasGrid, Offset(stepX * i, 0f), Offset(stepX * i, size.height))
                                    drawLine(novaColors.canvasGrid, Offset(0f, stepY * i), Offset(size.width, stepY * i))
                                }
                                touchPx?.let { p ->
                                    drawLine(novaColors.cyan, Offset(p.x, 0f), Offset(p.x, size.height), strokeWidth = 1.5f)
                                    drawLine(novaColors.cyan, Offset(0f, p.y), Offset(size.width, p.y), strokeWidth = 1.5f)
                                    drawCircle(novaColors.purple, radius = 14f, center = p)
                                }
                            }
                            val normX = touchPx?.let { CoordinateNormalizer.toNormalized(it.x, padSize.width.toFloat()) }
                            val normY = touchPx?.let { CoordinateNormalizer.toNormalized(it.y, padSize.height.toFloat()) }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (normX != null && normY != null) {
                                        "Normalized: (${String.format(Locale.US, "%.3f", normX)}, ${String.format(Locale.US, "%.3f", normY)})"
                                    } else {
                                        "Touch pad to inspect normalized coordinates"
                                    },
                                    style = NovaMonoSmall,
                                    color = novaColors.cyan,
                                )
                            }
                        }
                    }
                }
            }

            item {
                NovaWarningBanner(
                    title = "Cross-Resolution Portability",
                    message = "All NOVA KEYMAPPER profiles store control positions in normalized [0.0, 1.0] coordinates so layouts remain portable across phones, tablets, and Windows PC backups.",
                    isInfo = true,
                )
            }
        }
    }
}
