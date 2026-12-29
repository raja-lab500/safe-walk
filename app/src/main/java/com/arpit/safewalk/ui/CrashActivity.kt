package com.arpit.safewalk.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arpit.safewalk.MainActivity
import com.arpit.safewalk.ui.components.BigButton
import com.arpit.safewalk.ui.components.Muted
import com.arpit.safewalk.ui.components.ScreenPadding
import com.arpit.safewalk.ui.theme.Danger
import com.arpit.safewalk.ui.theme.Navy
import com.arpit.safewalk.ui.theme.SafeWalkTheme
import com.arpit.safewalk.ui.theme.SurfaceVariant
import com.arpit.safewalk.ui.theme.TextMuted
import com.arpit.safewalk.ui.theme.TextPrimary
import com.arpit.safewalk.util.CrashStore

/** Shown after an unexpected crash. Displays the saved stack trace. */
class CrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = CrashStore.read(this) ?: "No details were saved."
        setContent {
            SafeWalkTheme {
                CrashContent(
                    trace = trace,
                    onClose = {
                        CrashStore.clear(this)
                        finishAffinity()
                    },
                    onOpen = {
                        CrashStore.clear(this)
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                        )
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun CrashContent(trace: String, onClose: () -> Unit, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Safe Walk hit a problem",
            style = MaterialTheme.typography.headlineSmall,
            color = Danger,
            fontWeight = FontWeight.Bold,
        )
        Muted("The app stopped unexpectedly. The details are below. You can open the app again.")
        Text(
            trace,
            color = TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceVariant, RoundedCornerShape(16.dp))
                .padding(12.dp),
        )
        BigButton(text = "Open Safe Walk", onClick = onOpen, color = SurfaceVariant)
        BigButton(text = "Close app", onClick = onClose, color = Danger)
    }
}
