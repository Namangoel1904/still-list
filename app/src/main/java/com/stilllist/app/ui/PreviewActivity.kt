package com.stilllist.app.ui

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.databinding.ActivityPreviewFullscreenBinding
import com.stilllist.app.wallpaper.WallpaperRenderer
import com.stilllist.app.wallpaper.WallpaperUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PreviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPreviewFullscreenBinding
    private var bitmap: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityPreviewFullscreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.overlayControls) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = bars.top + 16, bottom = bars.bottom + 24)
            insets
        }

        binding.btnClosePreview.setOnClickListener { finish() }
        binding.btnApplyFull.setOnClickListener {
            binding.btnApplyFull.isEnabled = false
            lifecycleScope.launch {
                val res = WallpaperUpdater.applyNow(this@PreviewActivity)
                Toast.makeText(this@PreviewActivity, res.message, Toast.LENGTH_SHORT).show()
                binding.btnApplyFull.isEnabled = true
                if (res.success) finish()
            }
        }

        val repo = TaskRepository(this)
        val tasks = repo.getTasks()
        val settings = repo.getSettings()
        val (w, h) = WallpaperUpdater.screenDimensions(this)

        lifecycleScope.launch {
            val rendered = withContext(Dispatchers.IO) {
                WallpaperRenderer.render(applicationContext, tasks, settings, w, h)
            }
            bitmap?.recycle()
            bitmap = rendered
            binding.ivFullPreview.setImageBitmap(rendered)
        }
    }

    override fun onDestroy() {
        bitmap?.recycle()
        bitmap = null
        super.onDestroy()
    }
}
