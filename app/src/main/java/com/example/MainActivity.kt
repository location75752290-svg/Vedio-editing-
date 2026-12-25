package com.example

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.VisionCutTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val hasIncomingMediaIntent = intent?.action == Intent.ACTION_VIEW ||
            intent?.action == Intent.ACTION_SEND
        val initialVideoUri: Uri? = extractValidatedIncomingVideoUri(this, intent)
        if (hasIncomingMediaIntent && initialVideoUri == null) {
            Toast.makeText(
                this,
                "Unsupported or unsafe media URI ignored",
                Toast.LENGTH_SHORT
            ).show()
        }

        setContent {
            VisionCutTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianBackground
                ) {
                    AppNavigation(initialVideoUri = initialVideoUri)
                }
            }
        }
    }
}

internal fun extractValidatedIncomingVideoUri(context: Context, intent: Intent?): Uri? {
    val action = intent?.action ?: return null
    val candidateUri: Uri = when (action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(
            intent,
            Intent.EXTRA_STREAM,
            Uri::class.java
        ) ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        else -> null
    } ?: return null

    if (!ContentResolver.SCHEME_CONTENT.equals(candidateUri.scheme, ignoreCase = true)) {
        Log.w("MainActivity", "Rejected incoming URI with unsupported scheme")
        return null
    }

    val authority = candidateUri.authority?.lowercase().orEmpty()
    val ownPackage = context.packageName.lowercase()
    if (authority.isBlank() ||
        authority == ownPackage ||
        authority.startsWith("$ownPackage.")
    ) {
        Log.w("MainActivity", "Rejected incoming URI targeting internal or empty authority")
        return null
    }

    val decodedPath = candidateUri.path.orEmpty()
    if (decodedPath.split('/').any { it == ".." }) {
        Log.w("MainActivity", "Rejected incoming URI containing path traversal segment")
        return null
    }

    val resolvedMime = try {
        context.contentResolver.getType(candidateUri)?.lowercase()
    } catch (e: SecurityException) {
        Log.w("MainActivity", "Rejected incoming URI due to SecurityException")
        return null
    } catch (e: IllegalArgumentException) {
        Log.w("MainActivity", "Rejected incoming URI due to invalid URI")
        return null
    }

    val isVideoMime = if (resolvedMime != null) {
        resolvedMime.startsWith("video/")
    } else {
        intent.type?.lowercase()?.startsWith("video/") == true
    }

    if (!isVideoMime) {
        Log.w("MainActivity", "Rejected incoming URI with non-video MIME type")
        return null
    }

    return candidateUri
}
