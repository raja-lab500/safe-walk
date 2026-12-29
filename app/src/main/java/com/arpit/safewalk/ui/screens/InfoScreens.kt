package com.arpit.safewalk.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
import com.arpit.safewalk.ui.components.ScreenPadding
import com.arpit.safewalk.ui.components.SwCard
import com.arpit.safewalk.ui.theme.Amber
import com.arpit.safewalk.ui.theme.Danger
import com.arpit.safewalk.ui.theme.SafeGreen
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.ui.theme.TextPrimary
import com.arpit.safewalk.util.Perms

@Composable
fun PermissionsScreen(nav: NavHostController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val fine = remember(tick) { Perms.fineLocation(context) }
    val notif = remember(tick) { Perms.notifications(context) }
    val sms = remember(tick) { Perms.sms(context) }
    val fullScreen = remember(tick) { Perms.fullScreenAlerts(context) }
    val exact = remember(tick) { Perms.exactAlarms(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SubHeader("Permissions") { nav.popBackStack() }
        Muted("Turn these on so Safe Walk works well. Each one explains what it is for.")

        PermRow(
            title = "Location",
            detail = "Finds where you are while a walk is running. Needed for the map link in texts.",
            granted = fine,
            onFix = { fineLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
            onAppSettings = { openAppDetails(context) },
        )
        PermRow(
            title = "Notifications",
            detail = "Shows the walk status and the \"Are you safe?\" prompt.",
            granted = notif,
            onFix = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
            onAppSettings = { openAppDetails(context) },
        )
        PermRow(
            title = "Text messages",
            detail = "Lets Safe Walk text your contacts automatically. Standard SMS charges may apply. " +
                "If off, your messages app opens with the text ready so you can send it.",
            granted = sms,
            onFix = { smsLauncher.launch(Manifest.permission.SEND_SMS) },
            onAppSettings = { openAppDetails(context) },
        )
        PermRow(
            title = "Full-screen alerts",
            detail = "Lets the check-in prompt show over the lock screen.",
            granted = fullScreen,
            onFix = {
                openSystemSettings(context, Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, withPackage = true)
            },
            onAppSettings = { openAppDetails(context) },
        )
        PermRow(
            title = "Exact timing",
            detail = "Lets the backup check-in alarm fire on time. If off, it can be a few minutes late.",
            granted = exact,
            onFix = {
                openSystemSettings(context, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, withPackage = true)
            },
            onAppSettings = { openAppDetails(context) },
        )

        Spacer(Modifier.height(4.dp))
        Muted("Battery settings can also stop background work. Setting Safe Walk to unrestricted helps during long walks.")
    }
}

@Composable
private fun PermRow(
    title: String,
    detail: String,
    granted: Boolean,
    onFix: () -> Unit,
    onAppSettings: () -> Unit,
) {
    SwCard(accent = if (granted) SafeGreen else Amber) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        Muted(detail)
        Text(
            if (granted) "On" else "Off",
            color = if (granted) SafeGreen else Amber,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (!granted) {
            Spacer(Modifier.height(10.dp))
            BigButton(text = "Turn on", onClick = onFix, color = SafeGreen)
            Spacer(Modifier.height(8.dp))
            BigButton(text = "Open app settings", onClick = onAppSettings, color = SurfaceVariant)
        }
    }
}

@Composable
fun AboutScreen(nav: NavHostController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SubHeader("About") { nav.popBackStack() }

        SwCard {
            Text("Safe Walk", color = TextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Muted("Version 1.0.0")
        }

        SwCard {
            Text("What it does", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Muted(
                "Set how long your walk should take. When that time ends, Safe Walk asks if you are safe. " +
                    "If you do not answer, it texts your own trusted contacts with your last known location.",
            )
            Muted("Press and hold SOS to text your contacts right away.")
        }

        SwCard(accent = Danger) {
            Text("Important", color = Danger, fontWeight = FontWeight.SemiBold)
            Muted(
                "Safe Walk is a helper. It messages the trusted contacts you add. " +
                    "It does NOT contact police or emergency services. " +
                    "In an emergency, call 112 (India) or your local emergency number.",
            )
        }

        SwCard {
            Text("Costs and data", color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Muted("Texts are sent from your phone, and standard SMS charges may apply.")
            Muted("Location is only read during a walk or an SOS. Contacts and history stay on this phone.")
        }
    }
}

private fun openSystemSettings(context: Context, action: String, withPackage: Boolean) {
    val intent = Intent(action).apply {
        if (withPackage) data = Uri.parse("package:${context.packageName}")
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        openAppDetails(context)
    }
}

private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Settings screen is not available on this device; nothing else to open.
    }
}
