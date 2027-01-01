package com.auth.thekami.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.navigation.LocalMenuOpen
import com.auth.thekami.navigation.SearchBarGap
import com.auth.thekami.navigation.SearchBarHeight
import com.auth.thekami.navigation.searchBarWidth

@Composable
internal fun SettingsMenu(swipe: Modifier, search: () -> Unit, content: @Composable () -> Unit) {
    val open = LocalMenuOpen.current
    val intro = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) { if (open) intro.animateTo(1f, tween(180)) }
    BoxWithConstraints(Modifier.fillMaxSize().then(swipe)) {
        Box(Modifier.fillMaxSize()) { content() }
        val width = searchBarWidth(maxWidth, LocalDensity.current.fontScale)
        Surface(onClick = search, enabled = open, shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = SearchBarGap)
                .width(width).height(SearchBarHeight).graphicsLayer {
                    alpha = intro.value
                    translationY = (1f - intro.value) * 10.dp.toPx()
                }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_search), null, Modifier.size(24.dp))
                Text(stringResource(R.string.search_settings), style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
