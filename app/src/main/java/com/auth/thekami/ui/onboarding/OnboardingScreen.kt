package com.auth.thekami.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.PageWidth
import kotlin.math.abs
import kotlin.random.Random

@Composable
fun OnboardingScreen(onImport: () -> Unit, onScan: () -> Unit,
                     onFinish: () -> Unit, busy: Boolean, error: String?, replay: Boolean = false) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var sample by rememberSaveable { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    LaunchedEffect(page) { scroll.scrollTo(0) }
    BackHandler(page > 0) { if (!busy) page = 0 }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
        val short = maxHeight < 550.dp
        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { index ->
                    val width by animateDpAsState(if (page == index) 26.dp else 8.dp, tween(250), label = "Step")
                    Box(Modifier.size(width, 6.dp).background(if (index == page) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
            }
            val height by animateDpAsState(if (short) 86.dp else if (page == 0) 172.dp else 116.dp,
                tween(360), label = "Shield size")
            VaultMosaic(sample, page == 1, Modifier.fillMaxWidth().height(height))
            AnimatedContent(page, transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn(tween(210, 80)) + slideInHorizontally(tween(320)) { direction * it / 5 }) togetherWith
                    (fadeOut(tween(120)) + slideOutHorizontally(tween(190)) { -direction * it / 6 })
            }, label = "Welcome") { step ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(when { step == 0 -> R.string.app_name; replay -> R.string.title_data_backup; else -> R.string.welcome_accounts }),
                        Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(stringResource(if (step == 0) R.string.welcome_privacy_hint else R.string.welcome_backup_hint),
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    val active = !busy && step == page
                    if (step == 0) {
                        DemoCode(sample, active) { sample = (sample + 1) % 6 }
                        Button({ page = 1 }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = active) {
                            Text(stringResource(R.string.continue_action))
                        }
                    } else if (replay) {
                        Button(onFinish, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.done_action)) }
                        TextButton({ page = 0 }) { Text(stringResource(R.string.back_action)) }
                    } else {
                        Button(onImport, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = active) { Text(stringResource(R.string.import_accounts)) }
                        OutlinedButton(onScan, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = active) { Text(stringResource(R.string.scan_qr)) }
                        TextButton(onFinish, Modifier.fillMaxWidth(), enabled = active) { Text(stringResource(R.string.start_fresh)) }
                        TextButton({ page = 0 }, enabled = active) { Text(stringResource(R.string.back_action)) }
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun DemoCode(sample: Int, enabled: Boolean, refresh: () -> Unit) {
    // Illustrative values only. The demo never creates a seed, writes to the vault or uses the clipboard.
    val examples = remember { listOf("481 206", "730 152", "094 683", "368 025", "512 947", "625 318") }
    Surface(refresh, Modifier.fillMaxWidth(), enabled = enabled, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.demo_code), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedContent(sample, transitionSpec = {
                    (slideInVertically(tween(290)) { it } + fadeIn()) togetherWith
                        (slideOutVertically(tween(220)) { -it } + fadeOut())
                }, label = "Example code") { index ->
                    Text(examples[index], style = MaterialTheme.typography.headlineMedium.copy(
                        textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum", letterSpacing = 1.sp), fontWeight = FontWeight.Medium)
                }
            }
            Icon(Icons.Default.Refresh, stringResource(R.string.demo_refresh), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private data class Tile(val x: Int, val y: Int, val startX: Float, val startY: Float, val delay: Float, val strength: Float)

/** A finite, locally generated dot field assembles into a shield with a keyhole cutout. */
@Composable
private fun VaultMosaic(sample: Int, ready: Boolean, modifier: Modifier) {
    val tiles = remember(sample) {
        val random = Random(418 + sample)
        buildList {
            for (y in 0..16) for (x in -7..7) {
                val width = if (y < 9) 7 else 7 - (y - 8) * (y - 8) / 9
                if (abs(x) > width || y < abs(x) / 3) continue
                if (x * x + (y - 7) * (y - 7) <= 4 || (abs(x) <= 1 && y in 8..11)) continue
                add(Tile(x, y, random.nextFloat() - .5f, random.nextFloat() - .5f,
                    random.nextFloat() * .32f, .55f + random.nextFloat() * .45f))
            }
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(sample) {
        progress.snapTo(if (sample == 0) 0f else .42f)
        progress.animateTo(1f, tween(if (sample == 0) 880 else 520, easing = LinearEasing))
    }
    val solid by animateFloatAsState(if (ready) 1f else 0f, tween(380), label = "Shield fill")
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val cell = size.minDimension / 18f
        for (tile in tiles) {
            val p = FastOutSlowInEasing.transform(((progress.value - tile.delay) / (1f - tile.delay)).coerceIn(0f, 1f))
            val x = tile.startX * size.width * (1f - p) + tile.x * cell * p
            val y = tile.startY * size.height * (1f - p) + (tile.y - 8) * cell * p
            drawCircle(accent, cell * (.18f + .22f * p + .06f * solid), center + Offset(x, y),
                alpha = (.22f + .78f * p) * (tile.strength + (1f - tile.strength) * solid))
        }
    }
}
