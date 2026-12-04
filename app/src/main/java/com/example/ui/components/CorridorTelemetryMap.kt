package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ShipmentEntity
import com.example.hardware.GpsReading
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalVahanColors

/**
 * 100% Native Jetpack Compose vector corridor telemetry map.
 * Replaces the legacy JavaScript WebView Leaflet map — zero XSS surface, 60fps offline rendering,
 * high-contrast industrial visibility, and safe validated Google Maps turn-by-turn handoff.
 */
@Composable
fun CorridorTelemetryMap(
    shipment: ShipmentEntity,
    liveGps: GpsReading?,
    isTrackingGps: Boolean,
    onMapError: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = LocalVahanColors.current
    val strings = LocalAppStrings.current
    val mapDesc = stringResource(R.string.content_desc_corridor_map)

    val progress = shipment.progress.coerceIn(0.05f, 1.0f)
    val interpLat = liveGps?.latitude ?: (shipment.originLat + (shipment.destLat - shipment.originLat) * progress)
    val interpLng = liveGps?.longitude ?: (shipment.originLng + (shipment.destLng - shipment.originLng) * progress)
    val speedDisplay = liveGps?.speedKmh?.toInt() ?: if (shipment.status == "transit") 54 else 0

    val pulseTransition = rememberInfiniteTransition(label = "truckBeacon")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 2.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseRadius",
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseAlpha",
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.navyHeader,
            border = BorderStroke(1.5.dp, colors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .semantics { contentDescription = mapDesc },
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Native Hardware-Accelerated Vector Highway Corridor Canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Architectural telemetry grid
                    val gridStep = 28.dp.toPx()
                    val gridColor = Color(0xFF1E293B)
                    var gx = gridStep
                    while (gx < w) {
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                        gx += gridStep
                    }
                    var gy = gridStep
                    while (gy < h) {
                        drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                        gy += gridStep
                    }

                    // Smooth S-curve highway corridor from Origin (bottom-left) to Destination (top-right)
                    val p0 = Offset(w * 0.14f, h * 0.72f)
                    val c1 = Offset(w * 0.36f, h * 0.84f)
                    val c2 = Offset(w * 0.62f, h * 0.22f)
                    val p3 = Offset(w * 0.86f, h * 0.34f)

                    fun cubicBezier(t: Float): Offset {
                        val u = 1f - t
                        val tt = t * t
                        val uu = u * u
                        val uuu = uu * u
                        val ttt = tt * t
                        return Offset(
                            x = uuu * p0.x + 3 * uu * t * c1.x + 3 * u * tt * c2.x + ttt * p3.x,
                            y = uuu * p0.y + 3 * uu * t * c1.y + 3 * u * tt * c2.y + ttt * p3.y,
                        )
                    }

                    // Full planned corridor dashed underlay
                    val fullPath = Path().apply {
                        moveTo(p0.x, p0.y)
                        cubicTo(c1.x, c1.y, c2.x, c2.y, p3.x, p3.y)
                    }
                    drawPath(
                        path = fullPath,
                        color = Color(0xFF475569),
                        style = Stroke(
                            width = 5.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 14f), 0f),
                        ),
                    )

                    // Completed highway corridor arc in Signal Emerald
                    val steps = 48
                    val completedSteps = (steps * progress).toInt().coerceAtLeast(1)
                    val donePath = Path().apply {
                        moveTo(p0.x, p0.y)
                        for (i in 1..completedSteps) {
                            val pt = cubicBezier(i.toFloat() / steps.toFloat())
                            lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = donePath,
                        color = Color(0xFF065F46),
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawPath(
                        path = donePath,
                        color = Color(0xFF10B981),
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                    )

                    // Origin Hub Marker
                    drawCircle(color = Color(0xFF10B981).copy(alpha = 0.25f), radius = 14.dp.toPx(), center = p0)
                    drawCircle(color = Color(0xFF10B981), radius = 7.dp.toPx(), center = p0)
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = p0)

                    // Destination Hub Marker
                    drawCircle(color = Color(0xFFEF4444).copy(alpha = 0.25f), radius = 14.dp.toPx(), center = p3)
                    drawCircle(color = Color(0xFFEF4444), radius = 7.dp.toPx(), center = p3)
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = p3)

                    // Live Truck Beacon
                    val truckCenter = cubicBezier(progress)
                    drawCircle(
                        color = Color(0xFF10B981).copy(alpha = pulseAlpha),
                        radius = 12.dp.toPx() * pulseScale,
                        center = truckCenter,
                    )
                    drawCircle(color = Color(0xFFF59E0B), radius = 9.dp.toPx(), center = truckCenter)
                    drawCircle(color = Color(0xFF0B192C), radius = 4.dp.toPx(), center = truckCenter)
                }

                // Top HUD Strip: Corridor Code & Live GPS Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCC0F172A),
                        border = BorderStroke(1.dp, Color(0xFF334155)),
                    ) {
                        Text(
                            text = "${shipment.originCode} → ${shipment.destCode} · ${shipment.totalDistanceKm} KM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF8FAFC),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }

                    VahanStatusChip(
                        label = if (isTrackingGps) strings.gpsActiveBadge else "${(progress * 100).toInt()}% ROUTE",
                        tone = if (isTrackingGps) "live" else "info",
                    )
                }

                // Bottom HUD Strip: Live Telemetry Coordinates + Speed
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0xD9050A12))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.GpsFixed,
                            contentDescription = null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "%.4f, %.4f".format(interpLat, interpLng),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color(0xFFE2E8F0),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$speedDisplay KM/H · ${shipment.truckPlate.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color(0xFFF8FAFC),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Validated Google Maps Turn-by-Turn Handoff
        VahanButton(
            text = strings.openGoogleMaps,
            icon = Icons.Filled.Navigation,
            style = VahanButtonStyle.OUTLINE,
            onClick = {
                val destLat = shipment.destLat.coerceIn(-90.0, 90.0)
                val destLng = shipment.destLng.coerceIn(-180.0, 180.0)
                val navUri = Uri.parse(
                    "https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng&travelmode=driving",
                )
                val intent = Intent(Intent.ACTION_VIEW, navUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    onMapError("No compatible navigation app installed on this device.")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("open_maps_navigation_button"),
        )
    }
}
