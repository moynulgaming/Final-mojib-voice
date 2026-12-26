package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.AudioRoutingReport
import com.example.system.CompatibilityItem
import com.example.system.CompatibilityState
import com.example.system.SystemCapabilitySnapshot
import com.example.ui.components.GlassCard
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.StatusWarning

@Composable
fun RootShizukuScreen(
    snapshot: SystemCapabilitySnapshot,
    routingReport: AudioRoutingReport,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("root_shizuku_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text(
                    "Compatibility & Modes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_compat_button")) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh status", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            GlassCard(accentGlow = MaterialTheme.colorScheme.primary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(snapshot.activeModeLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Read-only detection • No silent privileged commands",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            GlassCard(accentGlow = StatusWarning) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = StatusWarning)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Important Note: Root (Magisk, KernelSU/Next, APatch) and Shizuku are optional compatibility layers — not guaranteed audio-routing solutions. They cannot inject audio into every app's microphone or protected audio stream. Standard Android Mode is always the safe fallback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            GlassCard(accentGlow = MaterialTheme.colorScheme.primary) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audio Routing Diagnostics", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                "Mode: ${routingReport.audioModeLabel} • ${routingReport.shortStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (routingReport.canTransmitToVoiceChat) EmeraldPulse else StatusWarning
                            )
                        }
                    }
                    Text(
                        text = routingReport.compatibilityDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (routingReport.detectedInputs.isNotEmpty()) {
                        Text(
                            text = "Inputs: ${routingReport.detectedInputs.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (routingReport.detectedOutputs.isNotEmpty()) {
                        Text(
                            text = "Outputs: ${routingReport.detectedOutputs.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(snapshot.items, key = { it.id }) { item ->
            CompatibilityRowCard(
                item = item,
                expanded = expandedId == item.id,
                onToggle = { expandedId = if (expandedId == item.id) null else item.id },
                onAction = when (item.id) {
                    "overlay" -> onOpenOverlaySettings
                    "battery" -> onOpenBatterySettings
                    "notifications" -> onOpenAppSettings
                    else -> null
                }
            )
        }
    }
}

@Composable
private fun CompatibilityRowCard(
    item: CompatibilityItem,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAction: (() -> Unit)?
) {
    val (statusLabel, statusColor, icon) = when (item.state) {
        CompatibilityState.ACTIVE -> Triple("Active", EmeraldPulse, Icons.Filled.CheckCircle)
        CompatibilityState.AVAILABLE -> Triple("Detected", MaterialTheme.colorScheme.primary, Icons.Filled.CheckCircle)
        CompatibilityState.PERMISSION_NEEDED -> Triple("Setup", StatusWarning, Icons.Filled.Warning)
        CompatibilityState.NOT_DETECTED -> Triple("Not Found", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.Info)
    }

    GlassCard(onClick = onToggle, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null, tint = statusColor)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = statusColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = "Details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.setupSteps, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (onAction != null) {
                    OutlinedButton(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                        Text("Open System Settings")
                    }
                }
            }
        }
    }
}
