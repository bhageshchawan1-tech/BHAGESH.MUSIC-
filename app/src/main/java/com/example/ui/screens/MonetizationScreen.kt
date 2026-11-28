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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.PurpleElectric
import com.example.ui.theme.RoyalGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonetizationScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    totalUsersCount: Int,
    onBack: () -> Unit
) {
    val tier = profile?.membershipTier ?: "free"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Membership & Monetization") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("monetization_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("monetization_screen"),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 148.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = RoyalGold)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Current Plan: ${tier.uppercase()}",
                                style = MaterialTheme.typography.titleLarge,
                                color = RoyalGold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (tier == "premium") {
                                "Ad-free studio streaming, offline downloads, and lossless playback unlocked."
                            } else {
                                "Enjoy full-length streaming, offline downloads, 5-band equalizer, and cloud playlists with no 30-second previews."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                PlanComparisonCard(
                    title = "BHAGESH MUSIC Free",
                    badge = "ACTIVE",
                    features = listOf(
                        "Full-length streaming across all languages",
                        "Offline downloads & local MP3 device player",
                        "5-band studio equalizer, bass boost & sleep timer",
                        "Cloud-synced playlists, favorites & history"
                    )
                )
            }

            item {
                PlanComparisonCard(
                    title = "BHAGESH MUSIC Studio Premium",
                    badge = "PRO TIER",
                    features = listOf(
                        "100% ad-free listening experience",
                        "Priority Studio HD lossless bitrate",
                        "Unlimited offline download collections",
                        "Cross-device subscription sync via Google Play Billing"
                    )
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = PurpleElectric)
                            Spacer(Modifier.width(8.dp))
                            Text("AdMob & Billing Integration Status", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Real Google AdMob (Banner, Rewarded, Interstitial) and Google Play Billing subscription SKUs are intentionally disabled until verified AdMob App ID, Ad Unit IDs, and Google Play Console Merchant credentials are configured.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isAdmin) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Admin Metrics Snapshot • Registered Listeners: $totalUsersCount • Active Billing SKUs: Pending Credentials",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanComparisonCard(
    title: String,
    badge: String,
    features: List<String>
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Surface(
                    color = PurpleElectric.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = PurpleElectric,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            features.forEach { feat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(feat, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
