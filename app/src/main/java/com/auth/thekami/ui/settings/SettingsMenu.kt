package com.auth.thekami.ui.settings

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.navigation.LocalMenuOpen
import com.auth.thekami.navigation.SearchBarGap
import com.auth.thekami.navigation.SearchBarHeight
import com.auth.thekami.navigation.searchBarWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun SettingsMenu(swipe: Modifier, search: () -> Unit, content: @Composable () -> Unit) {
    // Record only the menu. The vault and the floating button are never in this layer.
    val backdrop = if (Build.VERSION.SDK_INT >= 31) rememberGraphicsLayer() else null
    BoxWithConstraints(Modifier.fillMaxSize().then(swipe)) {
        val record = if (backdrop == null) Modifier else Modifier.drawWithContent {
            backdrop.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop)
        }
        Box(Modifier.fillMaxSize().then(record)) { content() }
        SearchPill(Modifier.align(Alignment.BottomCenter), backdrop, searchBarWidth(maxWidth, LocalDensity.current.fontScale), search)
    }
}

@Composable
private fun SearchPill(modifier: Modifier, backdrop: GraphicsLayer?, width: Dp, search: () -> Unit) {
    val open = LocalMenuOpen.current
    val intro = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) {
        if (open) intro.animateTo(1f, tween(560, easing = LinearEasing))
    }
    if (intro.value == 0f) return
    val appear = FastOutSlowInEasing.transform((intro.value / .36f).coerceIn(0f, 1f))
    val expand = FastOutSlowInEasing.transform(((intro.value - .4f) / .6f).coerceIn(0f, 1f))
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val surface = if (dark) Color(0xFF242424) else Color(0xFFFAFAFA)
    val ink = if (dark) Color(0xFFF5F5F5) else Color(0xFF202020)
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SearchBarGap
    Surface(onClick = search, enabled = open && expand == 1f, shape = CircleShape,
        color = if (backdrop == null) surface else Color.Transparent, contentColor = ink,
        border = BorderStroke(1.dp, ink.copy(alpha = .14f)), shadowElevation = 4.dp,
        modifier = modifier.padding(bottom = bottom)
            .width(SearchBarHeight + (width - SearchBarHeight) * expand).height(SearchBarHeight)
            .graphicsLayer { alpha = appear; scaleX = appear; scaleY = appear }) {
        Box(contentAlignment = Alignment.Center) {
            if (backdrop != null) {
                // Only the cropped background is blurred; the label and icon stay sharp.
                Box(Modifier.matchParentSize().blur(14.dp).drawBehind {
                    translate((size.width - backdrop.size.width) / 2f,
                        size.height + bottom.toPx() - backdrop.size.height) { drawLayer(backdrop) }
                })
                Box(Modifier.matchParentSize().background(surface.copy(alpha = .72f)))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_search), stringResource(R.string.search_settings), Modifier.size(24.dp))
                if (expand > .4f) Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    .width(width - SearchBarHeight).clearAndSetSemantics { }
                    .graphicsLayer { alpha = ((expand - .4f) / .6f).coerceIn(0f, 1f) },
                    verticalAlignment = Alignment.CenterVertically) {
                    VerticalDivider(Modifier.padding(horizontal = 14.dp).height(20.dp), color = ink.copy(alpha = .22f))
                    Text(stringResource(R.string.search_settings), style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
