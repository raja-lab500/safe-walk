package com.arpit.safewalk.ui.screens

import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.arpit.safewalk.core.EtaRules
import com.arpit.safewalk.core.Fmt
import com.arpit.safewalk.core.Phones
import com.arpit.safewalk.core.WalkOutcome
import com.arpit.safewalk.data.TrustedContact
import com.arpit.safewalk.data.WalkRecord
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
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
import com.arpit.safewalk.vm.AppViewModel
import com.arpit.safewalk.walk.WalkRuntime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(nav: NavHostController, vm: AppViewModel) {
    val context = LocalContext.current
    val live by vm.live.collectAsState()
    val settings by vm.settings.collectAsState()
    val contacts by vm.contacts.collectAsState()
    val name = settings.userName.trim()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (name.isEmpty()) "Hi there" else "Hi, $name",
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
        )
        Muted("Safe Walk keeps your trusted contacts in the loop while you walk.")

        if (live.timer != null) {
            SwCard(
                modifier = Modifier.clickable { nav.navigate("live_walk") },
                accent = SafeGreen,
            ) {
                Text("Walk in progress", color = SafeGreen, fontWeight = FontWeight.SemiBold)
                Muted("Tap to see your live walk.")
            }
        }

        BigButton(
            text = "Start a walk",
            onClick = { nav.navigate("start_walk") },
            color = SafeGreen,
        )
        if (contacts.isEmpty()) {
            Muted("Add at least one trusted contact before you start a walk.")
            TextButton(onClick = { nav.navigate("contacts") }) { Text("Add a trusted contact") }
        }

        SectionLabel("Emergency")
        SwCard(accent = Danger) {
            Text("SOS", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Muted("Hold the SOS button for 2 seconds to text your trusted contacts your location.")
            Spacer(Modifier.height(10.dp))
            BigButton(
                text = "Open SOS",
                onClick = { nav.navigate("sos") },
                color = Danger,
            )
        }

        SwCard {
            Text("Dial 112", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Muted("Opens the phone dialer with 112. You still press call yourself.")
            Spacer(Modifier.height(10.dp))
            BigButton(
                text = "Open dialer for 112",
                onClick = { context.startActivity(Intents.dial("112")) },
                color = SurfaceVariant,
            )
        }

        Muted(
            "Safe Walk texts only your own trusted contacts. It does NOT contact police or " +
                "emergency services. Standard SMS charges may apply.",
        )
    }
}

@Composable
fun ContactsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val contacts by vm.contacts.collectAsState()
    var editing by remember { mutableStateOf<TrustedContact?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri != null) {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val pickedName = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                    val pickedNumber = if (numIdx >= 0) c.getString(numIdx).orEmpty() else ""
                    editing = TrustedContact(name = pickedName, phone = Phones.clean(pickedNumber))
                    showDialog = true
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(ScreenPadding)) {
            Text("Trusted contacts", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
            Muted("These people get your texts. Add at least one before you walk.")
            Spacer(Modifier.height(12.dp))
            if (contacts.isEmpty()) {
                SwCard { Muted("No contacts yet. Tap + to add one.") }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(contacts, key = { it.id }) { c ->
                    SwCard {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Muted(c.phone)
                            }
                            IconButton(onClick = { editing = c; showDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${c.name}", tint = SafeGreen)
                            }
                            IconButton(onClick = { vm.deleteContact(c) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${c.name}", tint = Danger)
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { editing = null; showDialog = true },
            containerColor = SafeGreen,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add contact")
        }
    }

    if (showDialog) {
        ContactDialog(
            initial = editing,
            onDismiss = { showDialog = false; editing = null },
            onPickFromPhone = { picker.launch(null) },
            onSave = { name, phone ->
                vm.saveContact(editing?.id ?: 0L, name, phone)
                showDialog = false
                editing = null
            },
        )
    }
}

@Composable
private fun ContactDialog(
    initial: TrustedContact?,
    onDismiss: () -> Unit,
    onPickFromPhone: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    val phoneOk = Phones.isValid(phone)
    val nameOk = name.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add trusted contact" else "Edit contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(20) },
                    label = { Text("Phone number") },
                    singleLine = true,
                    isError = phone.isNotEmpty() && !phoneOk,
                    supportingText = {
                        if (phone.isNotEmpty() && !phoneOk) Text("Enter 7 to 15 digits, with country code if you can.")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = onPickFromPhone) { Text("Pick from my contacts") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nameOk && phoneOk,
                onClick = { onSave(name.trim(), Phones.clean(phone)) },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun HistoryScreen(vm: AppViewModel) {
    val walks by vm.walks.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(ScreenPadding)) {
        Text("History", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        Muted("Your recent walks, kept on this phone only.")
        Spacer(Modifier.height(12.dp))
        if (walks.isEmpty()) {
            SwCard { Muted("No walks yet.") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items(walks, key = { it.id }) { w -> HistoryRow(w) }
        }
    }
}

private val whenFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault())

@Composable
private fun HistoryRow(w: WalkRecord) {
    val outcome = WalkOutcome.fromName(w.outcome)
    val color = when (outcome) {
        WalkOutcome.SAFE -> SafeGreen
        WalkOutcome.ALERT_SENT -> Amber
        WalkOutcome.SOS -> Danger
        null -> TextMuted
    }
    val when_ = whenFormat.format(Instant.ofEpochMilli(w.startedAt).atZone(ZoneId.systemDefault()))
    SwCard(accent = color) {
        Text(outcome?.label ?: w.outcome, color = color, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Muted(when_)
        if (w.durationMs > 0L) {
            Muted("Walked ${Fmt.duration(w.durationMs)} · ${Fmt.distance(w.distanceMeters)}")
        }
        if (w.note.isNotBlank()) Muted("Note: ${w.note}")
    }
}

@Composable
fun SettingsScreen(nav: NavHostController, vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    var nameText by remember(settings.userName) { mutableStateOf(settings.userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, color = TextPrimary, fontWeight = FontWeight.Bold)

        SectionLabel("Your name")
        SwCard {
            OutlinedTextField(
                value = nameText,
                onValueChange = {
                    nameText = it.take(40)
                    vm.setUserName(nameText)
                },
                label = { Text("Name used in texts") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Muted("Your contacts see this name in the texts Safe Walk sends.")
        }

        SectionLabel("Auto location updates")
        SwCard {
            Muted("Texts your contacts an update while you walk. Off by default.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EtaRules.AUTO_UPDATE_OPTIONS.forEach { m ->
                    FilterChip(
                        selected = settings.autoUpdateMin == m,
                        onClick = { vm.setAutoUpdate(m) },
                        label = { Text(if (m == 0) "Off" else "$m min") },
                    )
                }
            }
        }

        SectionLabel("Check-in countdown")
        SwCard {
            Muted("How long you have to answer \"Are you safe?\" before alerts go out.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EtaRules.COUNTDOWN_OPTIONS.forEach { s ->
                    FilterChip(
                        selected = settings.countdownSec == s,
                        onClick = { vm.setCountdown(s) },
                        label = { Text("$s s") },
                    )
                }
            }
        }

        SectionLabel("More")
        SwCard(modifier = Modifier.clickable { nav.navigate("permissions") }) {
            Text("Permissions", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Muted("See what is allowed and fix anything that is off.")
        }
        SwCard(modifier = Modifier.clickable { nav.navigate("about") }) {
            Text("About and disclaimer", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Muted("What Safe Walk does and what it does not do.")
        }
    }
}
