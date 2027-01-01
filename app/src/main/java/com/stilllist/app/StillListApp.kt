package com.stilllist.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Lightweight Application class holding a single short-lived IO coroutine scope
 * for event-driven wallpaper renders. No background loops, timers, or wakelocks.
 */
class StillListApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
