package com.stilllist.app.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.stilllist.app.StillListApp
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Event-driven wallpaper applier.
 *
 * Uses static WallpaperManager.setBitmap() ONLY when tasks or style actually change.
 * Once set, Android renders the image natively with 0% ongoing battery drain.
 */
object WallpaperUpdater {

    private val renderMutex = Mutex()

    data class ApplyResult(val success: Boolean, val message: String)

    fun screenDimensions(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }

        val w = raw.first.coerceAtLeast(360)
        val h = raw.second.coerceAtLeast(640)

        // Cap max width to 1080px so older phones stay fast & low-RAM while looking crisp
        return if (w > 1080) {
            val ratio = 1080f / w.toFloat()
            1080 to (h * ratio).toInt().coerceAtMost(2400)
        } else {
            w to h
        }
    }

    suspend fun applyNow(context: Context): ApplyResult = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val appContext = context.applicationContext
            val repo = TaskRepository(appContext)
            val tasks = repo.getTasks()
            val settings = repo.getSettings()
            val (w, h) = screenDimensions(appContext)

            var bitmap: Bitmap? = null
            try {
                bitmap = WallpaperRenderer.render(appContext, tasks, settings, w, h)
                val wm = WallpaperManager.getInstance(appContext)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val flags = when (settings.target) {
                        WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                    try {
                        wm.setBitmap(bitmap, null, true, flags)
                    } catch (e: Exception) {
                        // Some older OEM skins throw when setting FLAG_LOCK specifically
                        if (flags != WallpaperManager.FLAG_SYSTEM) {
                            wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                            repo.markWallpaperApplied()
                            return@withLock ApplyResult(
                                true,
                                "Applied to Home screen (lock screen restricted by device)"
                            )
                        } else {
                            throw e
                        }
                    }
                } else {
                    wm.setBitmap(bitmap)
                }

                repo.markWallpaperApplied()
                val targetName = when (settings.target) {
                    WallpaperTarget.HOME -> "Home screen"
                    WallpaperTarget.LOCK -> "Lock screen"
                    WallpaperTarget.BOTH -> "Home & Lock screens"
                }
                ApplyResult(true, "Wallpaper updated on $targetName")
            } catch (e: Exception) {
                ApplyResult(false, e.message ?: "Could not apply wallpaper")
            } finally {
                bitmap?.recycle()
            }
        }
    }

    /**
     * Fire-and-forget update used after task edits inside the app when autoUpdate is enabled.
     */
    fun scheduleIfAutoEnabled(context: Context, onComplete: ((ApplyResult) -> Unit)? = null) {
        val appContext = context.applicationContext
        val repo = TaskRepository(appContext)
        if (!repo.getSettings().autoUpdate) {
            onComplete?.invoke(ApplyResult(false, "Auto-update is off"))
            return
        }
        val app = appContext as? StillListApp
        if (app != null) {
            app.appScope.launch {
                val res = applyNow(appContext)
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(res)
                }
            }
        }
    }
}
