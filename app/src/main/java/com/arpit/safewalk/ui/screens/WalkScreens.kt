package com.arpit.safewalk.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.arpit.safewalk.core.EtaRules
import com.arpit.safewalk.core.Fmt
import com.arpit.safewalk.core.Geo
import com.arpit.safewalk.core.SmsText
import com.arpit.safewalk.core.WalkMachine
import com.arpit.safewalk.core.WalkOutcome
import com.arpit.safewalk.core.WalkPhase
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
import com.arpit.safewalk.ui.components.ProgressRing
import com.arpit.safewalk.ui.components.ScreenPadding
import com.arpit.safewalk.ui.components.SectionLabel
import com.arpit.safewalk.ui.components.SwCard
import com.arpit.safewalk.ui.theme.Amber
import com.arpit.safewalk.ui.theme.SafeGreen
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.ui.theme.TextMuted
import com.arpit.safewalk.ui.theme.TextPrimary
import com.arpit.safewalk.util.Perms
import com.arpit.safewalk.util.SmsSender
import com.arpit.safewalk.vm.AppViewModel
import com.arpit.safewalk.walk.WalkRuntime
import com.arpit.safewalk.walk.WalkService
import kotlinx.coroutines.delay

@Composable
fun StartWalkScreen(nav: NavHostController, vm: AppViewModel) {
    val context = LocalContext.current
    val contacts by vm.contacts.collectAsState()
    val settings by vm.settings.collectAsState()
    val live by vm.live.collectAsState()

    var eta by remember { mutableIntStateOf(15) }
    var customText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var share by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<List<String>>(emptyList()) }
    var showRationale by remember { mutableStateOf(false) }

    val customValid = customText.isBlank() || EtaRules.parseCustom(customText) != null
    val canStart = contacts.isNotEmpty() && customValid && live.timer == null

    fun startNow() {
        WalkRuntime.clearResult()
        WalkService.startWalk(context, eta, settings.countdownSec, note.trim(), share)
        nav.navigate("live_walk") { popUpTo("start_walk") { inclusive = true } }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        startNow()
    }

    fun begin() {
        val needed = buildList {
            if (!Perms.fineLocation(context)) add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (!Perms.notifications(context)) add(Manifest.permission.POST_NOTIFICATIONS)
            if (share && !Perms.sms(context)) add(Manifest.permission.SEND_SMS)
        }
        when {
            needed.isEmpty() -> startNow()
            needed.contains(Manifest.permission.SEND_SMS) -> {
                pending = needed
                showRationale = true
            }
            else -> permLauncher.launch(needed.toTypedArray())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Start a walk", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)

        if (live.timer != null) {
            SwCard(accent = SafeGreen) {
                Text("A walk is already running.", color = SafeGreen, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                BigButton("Open live walk", onClick = { nav.navigate("live_walk") }, color = SafeGreen)
            }
        }

        if (contacts.isEmpty()) {
            SwCard(accent = Amber) {
                Text("Add a trusted contact first", color = Amber, fontWeight = FontWeight.SemiBold)
                Muted("Safe Walk needs at least one contact to text before a walk starts.")
                Spacer(Modifier.height(8.dp))
                BigButton("Add a contact", onClick = { nav.navigate("contacts") }, color = SurfaceVariant)
            }
        }

        SectionLabel("How long until you arrive?")
        EtaRules.PRESETS.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { m ->
                    FilterChip(
                        selected = eta == m && customText.isBlank(),
                        onClick = { eta = m; customText = "" },
                        label = { Text(Fmt.eta(m)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        OutlinedTextField(
            value = customText,
            onValueChange = { raw ->
                customText = raw.filter { it.isDigit() }.take(3)
                EtaRules.parseCustom(customText)?.let { eta = it }
            },
            label = { Text("Custom minutes (${EtaRules.MIN_MIN} to ${EtaRules.MAX_MIN})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = !customValid,
            supportingText = { if (!customValid) Text("Enter a number from ${EtaRules.MIN_MIN} to ${EtaRules.MAX_MIN}.") },
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel("Note (optional)")
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            label = { Text("For example: walking home from the station") },
            modifier = Modifier.fillMaxWidth(),
        )

        SwCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Text my contacts", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Muted("Sends your ETA and location when you start. Standard SMS charges may apply.")
                }
                Switch(checked = share, onCheckedChange = { share = it })
            }
        }

        Muted("Check-in: you get ${settings.countdownSec} seconds to answer \"Are you safe?\" (change in Settings).")

        BigButton(
            text = "Start walk",
            onClick = { begin() },
            color = SafeGreen,
            enabled = canStart,
        )
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text("Allow texts to your contacts?") },
            text = {
                Text(
                    "To text your trusted contacts, Safe Walk needs permission to send SMS. " +
                        "Standard SMS charges may apply. If you say no, Safe Walk will open your " +
                        "messages app with the text ready so you can send it yourself.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    permLauncher.launch(pending.toTypedArray())
                }) { Text("Allow") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRationale = false
                    val rest = pending.filter { it != Manifest.permission.SEND_SMS }
                    if (rest.isEmpty()) startNow() else permLauncher.launch(rest.toTypedArray())
                }) { Text("Not now") }
            },
        )
    }
}

@Composable
fun LiveWalkScreen(nav: NavHostController, vm: AppViewModel) {
    val context = LocalContext.current
    val live by vm.live.collectAsState()
    val contacts by vm.contacts.collectAsState()
    val settings by vm.settings.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200L)
        }
    }

    val timer = live.timer
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (timer == null) {
            val outcome = live.lastOutcome
            Text(
                if (outcome == null) "No walk running" else "Walk ended",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            if (outcome != null) {
                SwCard(accent = when (outcome) {
                    WalkOutcome.SAFE -> SafeGreen
                    WalkOutcome.ALERT_SENT -> Amber
                    WalkOutcome.SOS -> com.arpit.safewalk.ui.theme.Danger
                }) {
                    Text(outcome.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Muted(
                        when (outcome) {
                            WalkOutcome.SAFE -> "Glad you are safe. The walk is saved in History."
                            WalkOutcome.ALERT_SENT -> "The check-in was not answered, so your contacts were texted."
                            WalkOutcome.SOS -> "An SOS was sent."
                        },
                    )
                }
            }
            live.notice?.let { Muted(it) }
            BigButton(
                text = "Back to home",
                onClick = {
                    WalkRuntime.clearResult()
                    if (!nav.popBackStack("home", false)) nav.navigate("home")
                },
                color = SurfaceVariant,
            )
        } else {
            val checking = timer.phase == WalkPhase.CHECKING
            val color = if (checking) Amber else SafeGreen
            val progress = if (checking) WalkMachine.checkProgress(timer, now) else WalkMachine.progress(timer, now)
            val shown = if (checking) WalkMachine.remainingCheckMs(timer, now) else WalkMachine.remainingEtaMs(timer, now)

            ProgressRing(progress = progress, color = color) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (checking) "Are you safe?" else "Time left",
                        color = TextMuted,
                        fontSize = 15.sp,
                    )
                    Text(
                        Fmt.countdown(shown),
                        color = TextPrimary,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (checking) "tap I'm safe to stop the alert" else "until your arrival time",
                        color = TextMuted,
                        fontSize = 13.sp,
                    )
                }
            }

            SwCard {
                StatRow("Location", Fmt.coords(live.lat, live.lon))
                StatRow("Accuracy", Fmt.accuracy(live.accuracyM))
                StatRow("Speed", Fmt.speedKmh(live.speedMps))
                StatRow("Distance walked", Fmt.distance(live.distanceM))
                if (live.note.isNotBlank()) StatRow("Note", live.note)
            }

            if (live.shareWanted) {
                Muted(
                    if (live.shareStarted) "Your contacts have your start message."
                    else "Your start message goes out once a location is found.",
                )
            }

            live.notice?.let { Text(it, color = Amber, fontSize = 14.sp) }

            val smsMissing = live.shareWanted && !Perms.sms(context) && contacts.isNotEmpty()
            if (smsMissing) {
                Muted("SMS is off, so texts cannot go out automatically. You can send them yourself.")
                BigButton(
                    text = "Open messages with text ready",
                    onClick = {
                        val minutes = ((timer.etaEndsAt - timer.startedAt) / 60_000L).toInt()
                        val link = live.lat?.let { lat -> live.lon?.let { lon -> Geo.mapsLink(lat, lon) } }
                        val body = SmsText.startShare(settings.userName, minutes, live.note, link)
                        context.startActivity(SmsSender.fallbackIntent(contacts.map { it.phone }, body))
                    },
                    color = SurfaceVariant,
                )
            }

            BigButton(
                text = "I'm safe",
                onClick = { WalkService.imSafe(context) },
                color = SafeGreen,
            )
            BigButton(
                text = "Extend ${EtaRules.EXTEND_MIN} min",
                onClick = { WalkService.extend(context) },
                color = SurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Muted(label)
        Text(value, color = TextPrimary, fontWeight = FontWeight.Medium)
    }
}
