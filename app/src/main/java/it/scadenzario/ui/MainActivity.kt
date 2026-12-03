package it.scadenzario.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    private val permessoNotifiche =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permessoNotifiche.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            Tema { AppNav(viewModel) }
        }
        if (savedInstanceState == null) gestisci(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        gestisci(intent)
    }

    /** Documento arrivato dal menu "Condividi" o tocco su una notifica. */
    private fun gestisci(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            uri?.let(viewModel::importa)
        }
        val id = intent.getLongExtra(EXTRA_SCADENZA_ID, -1)
        if (id > 0) viewModel.apriDettaglio(id)
    }

    companion object {
        const val EXTRA_SCADENZA_ID = "scadenza_id"
    }
}

@Composable
private fun Tema(content: @Composable () -> Unit) {
    val scuro = isSystemInDarkTheme()
    val context = LocalContext.current
    val colori = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (scuro) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        scuro -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colori, content = content)
}
