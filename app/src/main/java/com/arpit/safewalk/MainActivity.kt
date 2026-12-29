package com.arpit.safewalk

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.arpit.safewalk.ui.SafeWalkRoot
import com.arpit.safewalk.ui.theme.SafeWalkTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ROUTE = "com.arpit.safewalk.extra.ROUTE"
    }

    private var route by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        route = intent?.getStringExtra(EXTRA_ROUTE)
        setContent {
            SafeWalkTheme {
                SafeWalkRoot(route)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        route = intent.getStringExtra(EXTRA_ROUTE)
    }
}
