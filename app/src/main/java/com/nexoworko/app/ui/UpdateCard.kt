package com.nexoworko.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.update.UpdateState

/** One button that walks through check, download and install. On the start screen it only shows when there is something to do. */
@Composable
fun UpdateCard(vm: GymViewModel, always: Boolean) {
    val state by vm.updater.state.collectAsStateWithLifecycle()
    val wide = Modifier.fillMaxWidth()
    when (val s = state) {
        is UpdateState.Available -> {
            BigButton("UPDATE TO ${s.release.version}", { vm.downloadUpdate(s.release) }, wide, icon = Icons.Filled.SystemUpdate, color = Cool, contentColor = OnAccent, sub = "tap to download")
            if (always && s.release.notes.isNotEmpty()) Text(s.release.notes.take(600), fontSize = 16.sp, color = Muted)
        }
        is UpdateState.Downloading -> BigButton("DOWNLOADING ${s.percent}%", {}, wide, icon = Icons.Filled.SystemUpdate, enabled = false)
        is UpdateState.Ready -> BigButton("INSTALL ${s.release.version}", { vm.installUpdate(s) }, wide, icon = Icons.Filled.SystemUpdate, color = Cool, contentColor = OnAccent, sub = "your workouts are kept")
        is UpdateState.Failed -> if (always || s.release != null) {
            BigButton("TRY AGAIN", { s.release?.let(vm::downloadUpdate) ?: vm.checkForUpdate() }, wide, icon = Icons.Filled.Refresh)
            Text(s.message, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Warm)
        }
        UpdateState.Checking -> if (always) BigButton("CHECKING…", {}, wide, enabled = false)
        UpdateState.Idle -> if (always) BigButton("CHECK FOR UPDATE", vm::checkForUpdate, wide, icon = Icons.Filled.Refresh)
        UpdateState.UpToDate -> if (always) BigButton("✓ UP TO DATE", vm::checkForUpdate, wide, sub = "tap to check again")
    }
}
