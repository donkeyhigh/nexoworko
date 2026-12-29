package com.nexoworko.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** What was said and what the chosen voice answered, with the microphone at hand for more. */
@Composable
fun PepCard(pep: Pep, ui: WorkoutUi, onMic: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Card).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(pep.who, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Accent)
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("“${pep.said}”", fontSize = 17.sp, lineHeight = 21.sp, color = Muted)
                Text(pep.reply, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
            }
            MicButton(ui, onMic, Modifier.fillMaxWidth().height(172.dp), idle = "ANSWER", small = "or say what you did")
            if (ui.phase != VoicePhase.IDLE && ui.heard.isNotEmpty()) Text(ui.heard, fontSize = 17.sp, color = Cool)
            BigButton("CLOSE", onClose, Modifier.fillMaxWidth(), height = 60.dp, fontSize = 17.sp)
        }
    }
}
