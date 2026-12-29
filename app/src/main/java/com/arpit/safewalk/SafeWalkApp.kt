package com.arpit.safewalk

import android.app.Application
import android.content.Intent
import com.arpit.safewalk.ui.CrashActivity
import com.arpit.safewalk.util.CrashStore
import com.arpit.safewalk.walk.Notif
import com.arpit.safewalk.walk.WalkRuntime
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class SafeWalkApp : Application() {

    override fun onCreate() {
        super.onCreate()
        WalkRuntime.init(this)
        Notif.ensureChannels(this)
        installCrashHandler()
    }

    /** Saves any uncaught crash and opens the crash screen with the stack trace. */
    private fun installCrashHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                CrashStore.save(this, "Thread: ${thread.name}\n\n$sw")
                startActivity(
                    Intent(this, CrashActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                )
                Thread.sleep(500L)
            } catch (_: Throwable) {
                // Nothing more can be done; the process exits below.
            }
            exitProcess(2)
        }
    }
}
