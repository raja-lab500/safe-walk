package com.arpit.safewalk.walk

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arpit.safewalk.core.EtaRules
import com.arpit.safewalk.core.Fmt
import com.arpit.safewalk.core.WalkMachine
import com.arpit.safewalk.core.WalkPhase
import com.arpit.safewalk.core.WalkTimer
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
import com.arpit.safewalk.ui.components.ProgressRing
import com.arpit.safewalk.ui.theme.Amber
import com.arpit.safewalk.ui.theme.Navy
import com.arpit.safewalk.ui.theme.SafeGreen
import com.arpit.safewalk.ui.theme.SafeWalkTheme
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.ui.theme.TextMuted
import com.arpit.safewalk.ui.theme.TextPrimary
import kotlinx.coroutines.delay

/**
 * Full-screen "Are you safe?" prompt. Opened by the check-in notification
 * (full-screen intent), so it can show over the lock screen.
 */
class CheckInActivity : ComponentActivity() {

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, CheckInActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent {
            SafeWalkTheme {
                val state by WalkRuntime.state.collectAsState()
                val timer = state.timer
                val active = timer != null && timer.phase == WalkPhase.CHECKING
                LaunchedEffect(active) {
                    if (!active) finish()
                }
                if (timer != null && active) {
                    CheckInContent(
                        timer = timer,
                        onSafe = { WalkService.imSafe(this) },
                        onExtend = { WalkService.extend(this) },
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().background(Navy).padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Closing...", color = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckInContent(timer: WalkTimer, onSafe: () -> Unit, onExtend: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200L)
        }
    }
    val left = WalkMachine.remainingCheckMs(timer, now)
    val progress = WalkMachine.checkProgress(timer, now)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Are you safe?",
            style = MaterialTheme.typography.headlineMedium,
            color = Amber,
            fontWeight = FontWeight.Bold,
        )
        ProgressRing(progress = progress, color = Amber) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.countdown(left), color = TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                Text("to answer", color = TextMuted, fontSize = 13.sp)
            }
        }
        Muted(
            "If you do not answer before the time is up, Safe Walk texts your trusted contacts.",
        )
        BigButton(text = "I'm safe", onClick = onSafe, color = SafeGreen)
        BigButton(
            text = "Extend ${EtaRules.EXTEND_MIN} min",
            onClick = onExtend,
            color = SurfaceVariant,
        )
    }
}
