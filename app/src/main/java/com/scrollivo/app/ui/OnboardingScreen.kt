package com.scrollivo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform

private const val LAST_STEP = 5

@Composable
fun OnboardingScreen(vm: MainViewModel, onFinished: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val settings by vm.settings.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(Sc.Black).statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogoMark(28.dp)
            Text("Scrollivo", color = Sc.TextPrimary, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            when (step) {
                0 -> Step("brain_sleeping", "Understand your scroll.", "A smarter way to understand, track and improve your scrolling habits. Private and on your device.")
                1 -> {
                    Step("analytics_growth", "Choose apps to track", "You can change this any time in Profile.")
                    ScrollivoCard {
                        Platform.entries.forEach { p ->
                            ToggleRow(p.displayName, "Track usage and ${p.shortLabel.lowercase()}", settings.isTracked(p)) { v ->
                                vm.update {
                                    when (p) {
                                        Platform.INSTAGRAM -> it.copy(trackInstagram = v)
                                        Platform.YOUTUBE -> it.copy(trackYoutube = v)
                                        Platform.TIKTOK -> it.copy(trackTiktok = v)
                                        Platform.SNAPCHAT -> it.copy(trackSnapchat = v)
                                        Platform.FACEBOOK -> it.copy(trackFacebook = v)
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Step("privacy_shield", "Your privacy matters", null)
                    ScrollivoCard {
                        StatRow("We track", "App open times")
                        Secondary("When Instagram, YouTube and TikTok are open, and (optionally) estimated Reel/Short counts.")
                        StatRow("We don't track", "Your content")
                        Secondary("No messages, comments, videos, screen recordings, passwords or location.")
                        StatRow("Your data", "Stays on device")
                        Secondary("No accounts, ads or analytics SDKs. Nothing is sold or uploaded.")
                    }
                }
                3 -> {
                    Step("pause_hand", "Allow required permissions", null)
                    PermissionsCard(vm)
                }
                4 -> {
                    Step("goal_target", "Set your goals", "Daily limits help you stay intentional. You can skip and set them later.")
                    ScrollivoCard {
                        SectionTitle("Daily time limit")
                        TimeLimitPicker(settings.timeLimitMin) { m -> vm.update { it.copy(timeLimitMin = m, timeGoalEnabled = true) } }
                    }
                }
                else -> Step("brain_crowned", "You're all set!", "Your Scrollivo is ready. Start your intentional scrolling journey.")
            }
        }
        PrimaryButton(if (step == 0) "Get started" else if (step == LAST_STEP) "Go to Home" else "Continue") {
            if (step == LAST_STEP) { vm.update { it.copy(onboardingDone = true) }; onFinished() } else step++
        }
        if (step in 3..4) TextButton(onClick = { step++ }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Skip for now", color = Sc.TextSecondary)
        }
    }
}

@Composable
private fun Step(asset: String, title: String, body: String?) {
    ScrollivoImage(asset, Modifier.size(140.dp), null)
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
    body?.let { Secondary(it) }
}
