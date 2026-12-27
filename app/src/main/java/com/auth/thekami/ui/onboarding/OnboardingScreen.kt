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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal data class SetupActions(val scan: () -> Unit, val manual: () -> Unit, val importFile: () -> Unit)

@Composable
internal fun OnboardingScreen(onFinish: () -> Unit, setup: SetupActions? = null, busy: Boolean = false, error: String? = null) {
    var choosing by rememberSaveable { mutableStateOf(false) }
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
                val height by animateDpAsState(when {
                    short && choosing -> 56.dp
                    short -> 104.dp
                    choosing -> 96.dp
                    else -> 184.dp
                }, tween(340), label = "Shield size")
                VaultMosaic(choosing, Modifier.fillMaxWidth().height(height))
                Spacer(Modifier.height(if (short) 12.dp else 24.dp))
                AnimatedContent(choosing, contentAlignment = Alignment.TopCenter, transitionSpec = {
                    (fadeIn(tween(160, 80)) + slideInVertically(tween(260)) { -it / 12 }) togetherWith
                        fadeOut(tween(100)) using SizeTransform { _, _ -> tween(340) }
                }, label = "Welcome") { second ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val title = when { !second -> R.string.app_name; setup == null -> R.string.title_data_backup; else -> R.string.welcome_accounts }
                        Text(stringResource(title), Modifier.semantics { heading() },
                            style = if (second) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (second) {
                            if (setup == null) SetupHint(R.string.help_backup)
                            else {
                                Spacer(Modifier.height(4.dp))
                                val enabled = choosing && !busy
                                this@AnimatedContent.SetupChoice(0, R.string.scan_qr_code, R.drawable.ic_quick_scan, enabled, setup.scan)
                                this@AnimatedContent.SetupChoice(1, R.string.enter_manually, R.drawable.ic_manual_keys, enabled, setup.manual)
                                this@AnimatedContent.SetupChoice(2, R.string.setup_import, R.drawable.ic_nav_storage, enabled, setup.importFile)
                            }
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
private fun AnimatedVisibilityScope.SetupChoice(index: Int, label: Int, icon: Int, enabled: Boolean, action: () -> Unit) {
    val delay = 100 + index * 60
    Box(Modifier.animateEnterExit(
        enter = fadeIn(tween(160, delay)) + slideInVertically(tween(290, delay)) { -it * (index + 1) } +
            scaleIn(tween(290, delay), initialScale = .76f, transformOrigin = TransformOrigin(.5f, 0f)),
        exit = ExitTransition.None
    )) {
        PreferenceCard {
            PreferenceLink(stringResource(label), enabled = enabled, onOpen = action,
                icon = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary) })
        }
    }
}

private data class Tile(val x: Int, val y: Int, val startX: Float, val startY: Float, val delay: Float, val strength: Float)

/** A finite, locally generated dot field assembles into a shield with a keyhole cutout. */
@Composable
private fun VaultMosaic(ready: Boolean, modifier: Modifier) {
    val tiles = remember {
        val random = Random(418)
        buildList {
            for (y in 0..16) for (x in -7..7) {
                val width = if (y < 9) 7 else 7 - (y - 8) * (y - 8) / 9
                if (abs(x) > width || y < abs(x) / 3) continue
                if (x * x + (y - 7) * (y - 7) <= 4 || (abs(x) <= 1 && y in 8..11)) continue
                val angle = size * 2.399963f // Golden angle distributes the dots along a spiral.
                val radius = 3f + random.nextFloat() * 5f
                add(Tile(x, y, cos(angle) * radius, sin(angle) * radius,
                    y * .018f + random.nextFloat() * .12f, .62f + random.nextFloat() * .38f))
            }
        }
    }
    val progress = remember { Animatable(if (ready) 1f else 0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900, easing = LinearEasing)) }
    val solid by animateFloatAsState(if (ready) 1f else 0f, tween(380), label = "Shield fill")
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val cell = size.minDimension / 18f
        for (tile in tiles) {
            val p = FastOutSlowInEasing.transform(((progress.value - tile.delay) / (1f - tile.delay)).coerceIn(0f, 1f))
            val x = (tile.startX * (1f - p) + tile.x * p) * cell
            val y = (tile.startY * (1f - p) + (tile.y - 8) * p) * cell
            drawCircle(accent, cell * (.18f + .22f * p + .06f * solid), center + Offset(x, y),
                alpha = (.22f + .78f * p) * (tile.strength + (1f - tile.strength) * solid))
        }
    }
}
