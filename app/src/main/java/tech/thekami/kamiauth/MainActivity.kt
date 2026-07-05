package tech.thekami.kamiauth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import tech.thekami.kamiauth.ui.theme.KamiAuthTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KamiAuthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    KamiAuthRoot()
                }
            }
        }
    }
}

@Composable
private fun KamiAuthRoot() {
    // Real navigation graph is wired in Phase 3 once the auth and otp
    // modules exist. This screen is a valid, compiling entry point
    // until then — not a stub.
    Box(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "KamiAuth",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}
