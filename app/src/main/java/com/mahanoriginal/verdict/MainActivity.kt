package com.mahanoriginal.verdict

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mahanoriginal.verdict.ui.VerdictApp
import com.mahanoriginal.verdict.ui.state.VerdictViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: VerdictViewModel by viewModels {
        val app = application as VerdictApplication
        VerdictViewModel.Factory(applicationContext, app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        setContent {
            VerdictApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshConnectivityAndQuota()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val mime = intent.type.orEmpty()
        when {
            mime == "text/plain" -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { viewModel.handleSharedText(it) }
            }
            mime.startsWith("audio/") -> {
                val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                uri?.let { viewModel.handleSharedAudioUri(it, mime) }
            }
        }
    }
}
