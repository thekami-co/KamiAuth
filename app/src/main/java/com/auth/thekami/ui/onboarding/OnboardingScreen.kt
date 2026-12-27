package com.auth.thekami.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import kotlin.math.abs
import kotlin.random.Random

internal data class SetupActions(val scan: () -> Unit, val manual: () -> Unit, val importFile: () -> Unit)

@Composable
internal fun OnboardingScreen(onFinish: () -> Unit, setup: SetupActions? = null, busy: Boolean = false, error: String? = null) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var sample by rememberSaveable { mutableIntStateOf(0) }
    val touch = LocalTouch.current
    BackHandler(choosing || busy) { if (!busy) choosing = false }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        val short = maxHeight < 560.dp
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().padding(horizontal = PageGutter)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                if (choosing) IconButton({ choosing = false }, Modifier.align(Alignment.CenterStart), enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_action))
                }
                if (setup == null) IconButton(onFinish, Modifier.align(Alignment.CenterEnd)) {
                    Icon(Icons.Default.Close, stringResource(R.string.close_account_action))
                }
                val progress = stringResource(R.string.setup_step, if (choosing) 2 else 1)
                Row(Modifier.semantics { contentDescription = progress }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(2) { index ->
                        val active = index == if (choosing) 1 else 0
                        val width by animateDpAsState(if (active) 26.dp else 8.dp, tween(240), label = "Step")
                        Box(Modifier.size(width, 6.dp).background(if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    }
                }
            }
            val scroll = rememberScrollState()
            LaunchedEffect(choosing) { scroll.scrollTo(0) }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val height by animateDpAsState(when { short -> 72.dp; choosing -> 96.dp; else -> 156.dp },
                    tween(300), label = "Shield size")
                VaultMosaic(sample, choosing, Modifier.fillMaxWidth().height(height))
                Spacer(Modifier.height(if (short) 12.dp else 24.dp))
                AnimatedContent(choosing, transitionSpec = {
                    val direction = if (targetState) 1 else -1
                    (fadeIn(tween(180, 60)) + slideInHorizontally(tween(240)) { direction * it / 8 }) togetherWith
                        (fadeOut(tween(100)) + slideOutHorizontally(tween(160)) { -direction * it / 10 })
                }, label = "Welcome") { second ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val title = when { !second -> R.string.app_name; setup == null -> R.string.title_data_backup; else -> R.string.welcome_accounts }
                        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (!second) {
                            SetupHint(R.string.welcome_privacy_hint)
                            DemoCode(sample, !choosing && !busy) { touch.tick(); sample = (sample + 1) % demoCodes.size }
                        } else {
                            if (setup != null) SetupChoices(setup, choosing && !busy)
                            else SetupHint(R.string.help_backup)
                            SetupHint(R.string.welcome_backup_hint)
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            val button = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp)
            if (choosing && setup != null) {
                TextButton(onFinish, button, enabled = !busy) { Text(stringResource(R.string.setup_later)) }
            } else {
                Button({ if (choosing) onFinish() else { touch.tick(); choosing = true } }, button, enabled = !busy) {
                    Text(stringResource(if (choosing) R.string.done_action else R.string.continue_action))
                }
            }
        }
    }
}

@Composable
private fun SetupHint(label: Int) {
    Text(stringResource(label), Modifier.padding(horizontal = 8.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SetupChoices(actions: SetupActions, enabled: Boolean) {
    PreferenceCard {
        PreferenceLink(stringResource(R.string.scan_qr_code), stringResource(R.string.setup_scan_hint), enabled,
            icon = { Icon(painterResource(R.drawable.ic_quick_scan), null) }, onOpen = actions.scan)
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.enter_manually), stringResource(R.string.setup_manual_hint), enabled,
            icon = { Icon(painterResource(R.drawable.ic_manual_keys), null) }, onOpen = actions.manual)
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.setup_import), stringResource(R.string.setup_import_hint), enabled,
            icon = { Icon(painterResource(R.drawable.ic_nav_storage), null) }, onOpen = actions.importFile)
    }
}

private val demoCodes = listOf("481 206", "730 152", "094 683", "368 025", "512 947", "625 318")

@Composable
private fun DemoCode(sample: Int, enabled: Boolean, refresh: () -> Unit) {
    // Illustrative values only. The demo never creates a seed, writes to the vault or uses the clipboard.
    Surface(refresh, Modifier.fillMaxWidth(), enabled = enabled, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.demo_code), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                AnimatedContent(sample, transitionSpec = {
                    (slideInVertically(tween(290)) { it } + fadeIn()) togetherWith
                        (slideOutVertically(tween(220)) { -it } + fadeOut())
                }, label = "Example code") { index ->
                    Text(demoCodes[index], style = MaterialTheme.typography.headlineMedium.copy(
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
