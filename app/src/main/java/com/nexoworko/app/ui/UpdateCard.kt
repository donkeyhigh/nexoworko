package com.nexoworko.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexoworko.app.update.UpdateState

/** One button that walks through check, download and install. On the start screen it only shows when there is something to do. */
/** Asks once per start whether to install a new version, and stays open while it downloads. */
@Composable
fun UpdatePrompt(vm: GymViewModel, busy: Boolean) {
    val state by vm.updater.state.collectAsStateWithLifecycle()
    var asked by rememberSaveable { mutableStateOf(false) }
    var accepted by rememberSaveable { mutableStateOf(false) }
    val available = state as? UpdateState.Available
    if (accepted && state !is UpdateState.Idle && state !is UpdateState.UpToDate) {
        AlertDialog(
            onDismissRequest = { accepted = false },
            title = { Text("Updating", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { UpdateCard(vm, always = false) } },
            confirmButton = { BigButton("CLOSE", { accepted = false }, Modifier.fillMaxWidth()) },
        )
    } else if (available != null && !asked && !busy) {
        AlertDialog(
            onDismissRequest = { asked = true },
            title = { Text("Update to ${available.release.version}?", fontSize = 24.sp, fontWeight = FontWeight.Black) },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(available.release.notes.ifEmpty { "A new version is ready." }.take(900), fontSize = 17.sp)
                    Text("Your workouts are kept.", Modifier.padding(top = 10.dp), fontSize = 16.sp, color = Muted)
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigButton("UPDATE", { asked = true; accepted = true; vm.downloadUpdate(available.release) }, Modifier.fillMaxWidth(), icon = Icons.Filled.SystemUpdate, color = Accent)
                    BigButton("LATER", { asked = true }, Modifier.fillMaxWidth())
                }
            },
        )
    }
}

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
