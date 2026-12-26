package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.FacebookCommunityCard
import com.example.ui.components.GlassCard
import com.example.ui.components.TelegramCommunityCard
import com.example.ui.components.YouTubeSubscribeCard

@Composable
fun AboutDeveloperScreen(
    onBack: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenFacebook: () -> Unit,
    onOpenTelegram: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("about_developer_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("About Developer", style = MaterialTheme.typography.headlineMedium, color = Color.White)
            }
        }

        item {
            GlassCard(
                accentGlow = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(26.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BrandLogoImage(size = 112.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("𝐦𝐨𝐣𝐢𝐛 𝐯𝐨𝐢𝐜𝐞", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Developed by 𝐦𝐨𝐲𝐧𝐮𝐥 𝐠𝐚𝐦𝐢𝐧𝐠",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Offline-first voice library, ZIP sound pack importer with JSON metadata, custom voice image thumbnails, and AMOLED floating soundboard.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                YouTubeSubscribeCard(onOpenYouTube = onOpenYouTube)
                FacebookCommunityCard(onOpenFacebook = onOpenFacebook)
                TelegramCommunityCard(onOpenTelegram = onOpenTelegram)
            }
        }

        item {
            GlassCard {
                Text("Credits & Details", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                CreditLine("App Name", "𝐦𝐨𝐣𝐢𝐛 𝐯𝐨𝐢𝐜𝐞")
                CreditLine("Developer", "𝐦𝐨𝐲𝐧𝐮𝐥 𝐠𝐚𝐦𝐢𝐧𝐠")
                CreditLine("Community", "Brain Checker")
                CreditLine("YouTube", "@brain_checkerBD")
                CreditLine("Facebook", "Brain Checker Group")
                CreditLine("Telegram", "https://t.me/Brain_Checker")
                CreditLine("Architecture", "Offline-first Room + DataStore")
            }
        }

        item {
            GlassCard {
                Text("Open-Source Licenses", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                val licenses = listOf(
                    "Jetpack Compose & Material 3 — Apache 2.0",
                    "AndroidX Room, Navigation & DataStore — Apache 2.0",
                    "Kotlin Coroutines — Apache 2.0",
                    "Coil Image Loader — Apache 2.0",
                    "Space Grotesk, Plus Jakarta Sans & JetBrains Mono — SIL OFL"
                )
                licenses.forEach {
                    Text(
                        "• $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}
