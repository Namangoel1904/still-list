package com.stilllist.app.widget

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.stilllist.app.R
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.databinding.ActivityQuickAddBinding
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.wallpaper.WallpaperUpdater

/**
 * Tiny instant dialog-themed Activity triggered by the home screen widget '+' button.
 * Lets the user add a task in seconds without leaving the home screen or launching the full app.
 */
class QuickAddActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQuickAddBinding
    private lateinit var repo: TaskRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuickAddBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repo = TaskRepository(this)

        binding.rootScrim.setOnClickListener { finish() }
        binding.dialogCard.setOnClickListener { /* consume click inside card */ }
        binding.btnCancel.setOnClickListener { finish() }

        binding.btnSave.setOnClickListener { submitTask() }
        binding.etTaskTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitTask()
                true
            } else {
                false
            }
        }

        binding.etTaskTitle.requestFocus()
    }

    private fun submitTask() {
        val text = binding.etTaskTitle.text?.toString().orEmpty().trim()
        if (text.isEmpty()) {
            binding.tilTaskTitle.error = getString(R.string.error_empty_task)
            return
        }
        val priority = when {
            binding.chipHigh.isChecked -> TaskPriority.HIGH
            binding.chipLow.isChecked -> TaskPriority.LOW
            else -> TaskPriority.NORMAL
        }
        repo.addTask(text, priority)
        TodoWidgetProvider.refreshAllWidgets(this)
        WallpaperUpdater.scheduleIfAutoEnabled(this)

        Toast.makeText(
            this,
            if (repo.getSettings().autoUpdate) {
                "Added & syncing wallpaper"
            } else {
                "Task added"
            },
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }
}
