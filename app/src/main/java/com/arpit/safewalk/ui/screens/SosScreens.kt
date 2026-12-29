package com.arpit.safewalk.ui.screens

import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.arpit.safewalk.core.Fmt
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
import com.arpit.safewalk.ui.components.ProgressRing
import com.arpit.safewalk.ui.components.ScreenPadding
import com.arpit.safewalk.ui.components.SectionLabel
import com.arpit.safewalk.ui.components.SwCard
import com.arpit.safewalk.ui.theme.Amber
import com.arpit.safewalk.ui.theme.Danger
import com.arpit.safewalk.ui.theme.SafeGreen
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.ui.theme.TextMuted
import com.arpit.safewalk.ui.theme.TextPrimary
import com.arpit.safewalk.util.Intents
import com.arpit.safewalk.util.SmsSender
import com.arpit.safewalk.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun SosScreen(nav: NavHostController, vm: AppViewModel) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var fired by remember { mutableStateOf(false) }
    val full by remember { derivedStateOf { progress.value >= 1f } }

    LaunchedEffect(full) {
        if (full && !fired) {
            fired = true
            vm.triggerSos()
            nav.navigate("sos_done") { popUpTo("sos") { inclusive = true } }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SubHeader("SOS") { nav.popBackStack() }

        Muted(
            "Press and hold for 2 seconds. Safe Walk texts your trusted contacts with your location. " +
                "It does NOT contact police or emergency services.",
        )

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val anim = scope.launch {
                        progress.animateTo(1f, tween(durationMillis = 2000, easing = LinearEasing))
                    }
                    tryAwaitRelease()
                    if (progress.value < 1f) {
                        anim.cancel()
                        scope.launch { progress.animateTo(0f, tween(durationMillis = 300)) }
                    }
                })
            },
        ) {
            ProgressRing(progress = progress.value, color = Danger, size = 240.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SOS", color = TextPrimary, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Text("Hold 2 seconds", color = TextMuted, fontSize = 14.sp)
                }
            }
        }

        Muted("Let go early to cancel. Nothing is sent until the ring fills.")
    }
}

@Composable
fun SosDoneScreen(nav: NavHostController, vm: AppViewModel) {
    val context = LocalContext.current
    val report by vm.sos.collectAsState()
    val r = report

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SubHeader("SOS") { nav.popBackStack("home", false) }

        if (r == null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(color = Amber)
                Text("Sending your alert...", color = TextPrimary)
            }
        } else {
            val allSent = r.sent > 0 && r.failed == 0 && !r.permissionMissing
            Text(
                when {
                    r.permissionMissing -> "Texts not sent"
                    allSent -> "Alert sent"
                    else -> "Some texts did not go out"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = if (allSent) SafeGreen else Amber,
                fontWeight = FontWeight.Bold,
            )

            SwCard(accent = if (allSent) SafeGreen else Amber) {
                Text(
                    "Sent to ${r.sent} of ${r.recipients.size} contacts",
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                if (r.permissionMissing) {
                    Muted("Text permission is off, so Safe Walk could not send anything automatically.")
                } else if (r.failed > 0) {
                    Muted("${r.failed} could not be sent. You can send them from your messages app.")
                }
                if (!r.hadLocation) {
                    Muted("No location was found, so the text has no map link.")
                }
            }

            if (r.permissionMissing || r.failed > 0) {
                BigButton(
                    text = "Open messages with text ready",
                    onClick = {
                        safeStart(context, SmsSender.fallbackIntent(r.recipients.map { it.phone }, r.text))
                    },
                    color = SurfaceVariant,
                )
            }

            SectionLabel("Recipients")
            if (r.recipients.isEmpty()) {
                Muted("No trusted contacts are saved yet. Add some in Contacts.")
            } else {
                r.recipients.forEach { c ->
                    SwCard {
                        Text(c.name.ifBlank { "Contact" }, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        Muted(c.phone)
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            val first = r.recipients.firstOrNull()
            if (first != null) {
                BigButton(
                    text = "Call ${first.name.ifBlank { "first contact" }}",
                    onClick = { safeStart(context, Intents.dial(first.phone)) },
                    color = SafeGreen,
                )
            }
            BigButton(
                text = "Dial 112",
                onClick = { safeStart(context, Intents.dial("112")) },
                color = SurfaceVariant,
            )
            Muted(
                "Safe Walk does not contact police or emergency services. " +
                    "Calls are only opened for you to press call yourself.",
            )
            BigButton(
                text = "Done",
                onClick = {
                    if (!nav.popBackStack("home", false)) nav.navigate("home")
                },
                color = SurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SubHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
    }
}

private fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No app can handle this on the device; nothing else to do here.
    }
}
