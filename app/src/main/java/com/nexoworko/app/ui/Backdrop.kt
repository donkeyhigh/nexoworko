package com.nexoworko.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nexoworko.app.R
import java.util.TimeZone
import kotlinx.coroutines.delay

/** Which picture is behind the app: the next one every full hour on the clock. */
object Backdrops {
    const val HOUR = 3_600_000L

    // Already blurred and with toned down highlights, so nothing has to be blurred on the phone.
    val pictures = listOf(
        R.drawable.backdrop_overhead, R.drawable.backdrop_chalk, R.drawable.backdrop_track, R.drawable.backdrop_rack,
        R.drawable.backdrop_deadlift, R.drawable.backdrop_bench, R.drawable.backdrop_dumbbells, R.drawable.backdrop_ropes,
        R.drawable.backdrop_barbell, R.drawable.backdrop_boxing, R.drawable.backdrop_knurling, R.drawable.backdrop_meal,
    )

    private fun local(now: Long, zone: TimeZone) = now + zone.getOffset(now)

    fun index(now: Long, zone: TimeZone = TimeZone.getDefault()): Int = Math.floorMod(local(now, zone) / HOUR, pictures.size.toLong()).toInt()

    fun untilNext(now: Long, zone: TimeZone = TimeZone.getDefault()): Long = HOUR - Math.floorMod(local(now, zone), HOUR)
}

/** The picture of the hour under dark frost, so text on top stays easy to read. */
@Composable
fun Backdrop() {
    var index by remember { mutableIntStateOf(Backdrops.index(System.currentTimeMillis())) }
    val owner = LocalLifecycleOwner.current
    // Starts again when the app comes back, since a delay stands still while the phone sleeps.
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                index = Backdrops.index(now)
                delay(Backdrops.untilNext(now) + 50)
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Background)) {
        Crossfade(index, animationSpec = tween(1500), label = "backdrop") {
            Image(painterResource(Backdrops.pictures[it]), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Background.copy(alpha = 0.25f)))
    }
}
