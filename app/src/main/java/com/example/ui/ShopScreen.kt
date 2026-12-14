package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UserProfile
import com.example.monetization.AdMobBannerBar
import com.example.ui.theme.ChampionGold
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NitroEmerald
import com.example.ui.theme.RacingBorderGlow
import com.example.ui.theme.RacingCardElevated
import com.example.ui.theme.RacingCardSurface
import com.example.ui.theme.RacingDeepNavy
import com.example.ui.theme.RacingVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.UiState

@Composable
fun ShopScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val products by viewModel.shopProducts.collectAsStateWithLifecycle()
    val billingConnected by viewModel.billingConnected.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = viewModel.currentUserId)
    val activity = LocalContext.current.findActivity()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RacingVoid, RacingDeepNavy)))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("CAR SHOP & VIP", style = MaterialTheme.typography.headlineMedium, color = ChampionGold)
            }
            Surface(
                color = RacingCardSurface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ChampionGold),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = ChampionGold, modifier = Modifier.size(16.dp))
                    Text("${profile.coins}", style = MaterialTheme.typography.titleMedium, color = ChampionGold)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Free Coins via AdMob Rewarded Video
            Card(
                colors = CardDefaults.cardColors(containerColor = RacingCardElevated),
                border = BorderStroke(1.5.dp, NitroEmerald),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("FREE +500 COINS (REWARDED AD)", style = MaterialTheme.typography.titleMedium, color = NitroEmerald)
                        Text("Watch a full Google AdMob rewarded video to earn instant coins.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Button(
                        onClick = { viewModel.watchRewardedVideoForCoins(activity, 500L) },
                        colors = ButtonDefaults.buttonColors(containerColor = NitroEmerald, contentColor = RacingVoid),
                        modifier = Modifier.testTag("shop_rewarded_ad_button"),
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("WATCH", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("GOOGLE PLAY BILLING STORE", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                Text(
                    text = if (billingConnected) "Play Billing Ready" else "Play Store Track Required",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (billingConnected) NitroEmerald else ChampionGold,
                )
            }

            products.forEach { item ->
                val priceLabel = item.liveProductDetails?.oneTimePurchaseOfferDetails?.formattedPrice
                    ?: item.fallbackPrice
                val alreadyOwned = (item.productId == "vip_membership" && profile.vipUnlocked) ||
                    (item.productId == "phantom_r_unlock" && profile.ownedCarIds.contains("phantom_r")) ||
                    (item.productId == "neon_skin_bundle" && profile.adsRemoved)

                Card(
                    colors = CardDefaults.cardColors(containerColor = RacingCardSurface),
                    border = BorderStroke(1.dp, if (item.productId == "vip_membership") ChampionGold else RacingBorderGlow),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = ChampionGold)
                                Text(item.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            }
                            Surface(color = NeonCyan.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                                Text(item.badge, style = MaterialTheme.typography.labelSmall, color = NeonCyan, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text(item.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Button(
                            onClick = { viewModel.launchIapPurchase(activity, item.productId) },
                            enabled = !alreadyOwned,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampionGold,
                                contentColor = RacingVoid,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("buy_iap_${item.productId}"),
                        ) {
                            Text(
                                text = if (alreadyOwned) "OWNED" else "PURCHASE ($priceLabel)",
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { viewModel.billingManager.restorePurchases() },
                border = BorderStroke(1.dp, NeonCyan),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("restore_purchases_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = NeonCyan)
                Spacer(Modifier.size(6.dp))
                Text("RESTORE GOOGLE PLAY PURCHASES", color = NeonCyan, fontWeight = FontWeight.Bold)
            }
        }

        AdMobBannerBar(
            adsRemoved = profile.adsRemoved || profile.vipUnlocked,
            onImpressionLogged = { viewModel.logBannerOrInterstitialImpression("BANNER") },
        )
    }
}
