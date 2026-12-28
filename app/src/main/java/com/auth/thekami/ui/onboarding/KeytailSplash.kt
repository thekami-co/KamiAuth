package com.auth.thekami.ui.onboarding

import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.auth.thekami.R
import kotlinx.coroutines.delay

@Composable
internal fun KeytailSplash(ready: Boolean, onFinished: () -> Unit) {
    var settled by remember { mutableStateOf(false) }
    // The first frame matches Android 12's unbacked 288 dp splash vector.
    Box(Modifier.fillMaxSize().background(colorResource(R.color.startup_background)),
        contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.size(288.dp),
            factory = { context ->
                ImageView(context).apply {
                    val animation = context.getDrawable(R.drawable.keytail_sway) as AnimatedVectorDrawable
                    setImageDrawable(animation)
                    animation.registerAnimationCallback(object : Animatable2.AnimationCallback() {
                        override fun onAnimationEnd(drawable: Drawable) { settled = true }
                    })
                    animation.start()
                }
            },
            onReset = null,
            onRelease = { view ->
                val animation = view.drawable as AnimatedVectorDrawable
                animation.clearAnimationCallbacks()
                animation.stop()
            }
        )
    }
    // Never strand startup if a device drops the render-thread callback.
    LaunchedEffect(settled, ready) {
        if (!settled) {
            delay(2500)
            settled = true
        } else if (ready) onFinished()
    }
}
