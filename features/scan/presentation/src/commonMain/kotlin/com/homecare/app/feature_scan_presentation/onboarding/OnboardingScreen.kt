package com.homecare.app.feature_scan_presentation.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.homecare.app.feature_scan_domain.ai.AiEngine
import com.homecare.app.feature_scan_domain.ai.DownloadProgress
import com.homecare.app.feature_scan_domain.ai.OnDeviceStatus
import com.homecare.app.feature_scan_presentation.components.ModelStatusCard
import com.homecare.app.feature_scan_presentation.components.PrimaryButton
import com.homecare.app.feature_scan_presentation.components.QuietButton
import com.homecare.app.feature_scan_presentation.components.Spacing
import com.homecare.app.feature_scan_presentation.scan.PRIVACY_PROMISE
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

private data class Page(val kicker: String, val title: String, val body: String)

private val PAGES = listOf(
    Page(
        "Home Care",
        "Your home's private AI caretaker",
        "Photograph anything in your home, from an AC filter to the roof, and get an instant diagnosis: clean, repair, replace or call a professional.",
    ),
    Page("Privacy", "Private by design", PRIVACY_PROMISE),
    Page(
        "On-device AI",
        "Works even offline",
        "Diagnoses run on this device, so Home Care keeps working when the power or the internet is out.",
    ),
)

/** Three-page onboarding: what it does, the privacy promise, and the on-device model status. */
@Composable
fun OnboardingScreen(onFinished: () -> Unit, engine: AiEngine = koinInject()) {
    val pager = rememberPagerState { PAGES.size }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<OnDeviceStatus?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(Unit) { status = engine.onDeviceStatus() }
    val last = pager.currentPage == PAGES.lastIndex

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(Spacing.screen),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            QuietButton("Skip", onFinished, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
            val page = PAGES[index]
            Column(Modifier.fillMaxSize().padding(top = 48.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AnimatedVisibility(
                    visible = pager.currentPage == index,
                    enter = fadeIn() + slideInVertically { it / 6 },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            page.kicker.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(page.title, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                        Text(page.body, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (index == PAGES.lastIndex) {
                            Spacer(Modifier.height(8.dp))
                            ModelStatusCard(
                                status = status,
                                downloadProgress = progress,
                                onDownload = {
                                    scope.launch {
                                        progress = 0f
                                        engine.downloadOnDeviceModel().collect { p ->
                                            if (p is DownloadProgress.InProgress) progress = p.fraction else progress = null
                                        }
                                        status = engine.onDeviceStatus()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PAGES.indices.forEach { i ->
                val selected = pager.currentPage == i
                val width by animateDpAsState(if (selected) 28.dp else 8.dp, spring(dampingRatio = 0.7f))
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                )
                Box(Modifier.width(width).height(8.dp).background(color, RoundedCornerShape(4.dp)))
            }
        }
        PrimaryButton(
            text = if (last) "Get started" else "Continue",
            onClick = { if (last) onFinished() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
