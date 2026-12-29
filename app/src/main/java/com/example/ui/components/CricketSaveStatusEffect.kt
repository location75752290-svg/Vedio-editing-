package com.example.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.viewmodel.CricketProViewModel
import com.example.ui.viewmodel.CricketSaveStatus

/**
 * Observes real Room persistence outcomes emitted by [CricketProViewModel] so Cricket Pro screens
 * only surface save-success or error feedback after the database operation actually finishes.
 */
@Composable
fun CricketSaveStatusObserver(viewModel: CricketProViewModel?) {
    if (viewModel == null) return
    val context = LocalContext.current
    val saveStatus by viewModel.saveStatus.collectAsStateWithLifecycle()

    LaunchedEffect(saveStatus) {
        when (val status = saveStatus) {
            CricketSaveStatus.Idle -> Unit
            is CricketSaveStatus.Saved -> {
                Toast.makeText(context, status.message, Toast.LENGTH_SHORT).show()
                viewModel.clearSaveStatus()
            }
            is CricketSaveStatus.Failed -> {
                Toast.makeText(context, status.message, Toast.LENGTH_LONG).show()
                viewModel.clearSaveStatus()
                viewModel.clearError()
            }
        }
    }
}
