package com.stilllist.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.stilllist.app.R
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.databinding.DialogEditTaskBinding
import com.stilllist.app.databinding.FragmentTasksBinding
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TodoTask
import com.stilllist.app.wallpaper.WallpaperRenderer
import com.stilllist.app.wallpaper.WallpaperUpdater
import com.stilllist.app.widget.TodoWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TasksFragment : Fragment() {

    private var _binding: FragmentTasksBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: TaskRepository
    private lateinit var adapter: TaskAdapter
    private var previewBitmap: Bitmap? = null
    private var previewJob: Job? = null
    private var addPriority: TaskPriority = TaskPriority.NORMAL

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TaskRepository(requireContext())

        setupTaskList()
        setupQuickAdd()
        setupActions()
        refreshAll(syncWallpaper = false)
    }

    override fun onResume() {
        super.onResume()
        refreshAll(syncWallpaper = false)
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            refreshAll(syncWallpaper = false)
        }
    }

    private fun setupTaskList() {
        adapter = TaskAdapter(
            onToggle = { task ->
                repo.toggleTask(task.id)
                refreshAll(syncWallpaper = true)
            },
            onEdit = { task ->
                showEditDialog(task)
            }
        )
        binding.rvTasks.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTasks.adapter = adapter

        val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            private var reorderedIds: List<String>? = null

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val from = viewHolder.bindingAdapterPosition
                val to = target.bindingAdapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                reorderedIds = adapter.moveItem(from, to)
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.bindingAdapterPosition
                if (pos == RecyclerView.NO_POSITION) return
                val task = adapter.currentList.getOrNull(pos) ?: return
                repo.deleteTask(task.id)
                refreshAll(syncWallpaper = true)
                Toast.makeText(requireContext(), "Task removed", Toast.LENGTH_SHORT).show()
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                reorderedIds?.let { ids ->
                    repo.saveOrder(ids)
                    reorderedIds = null
                    refreshAll(syncWallpaper = true)
                }
            }
        })
        touchHelper.attachToRecyclerView(binding.rvTasks)
    }

    private fun setupQuickAdd() {
        updatePriorityToggleIcon()
        binding.btnPriorityToggle.setOnClickListener {
            addPriority = when (addPriority) {
                TaskPriority.NORMAL -> TaskPriority.HIGH
                TaskPriority.HIGH -> TaskPriority.LOW
                TaskPriority.LOW -> TaskPriority.NORMAL
            }
            updatePriorityToggleIcon()
            val label = when (addPriority) {
                TaskPriority.HIGH -> "High priority selected"
                TaskPriority.LOW -> "Low priority selected"
                TaskPriority.NORMAL -> "Normal priority selected"
            }
            Toast.makeText(requireContext(), label, Toast.LENGTH_SHORT).show()
        }

        binding.btnAddTask.setOnClickListener { submitNewTask() }
        binding.etQuickTask.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitNewTask()
                true
            } else {
                false
            }
        }
    }

    private fun updatePriorityToggleIcon() {
        val ctx = requireContext()
        val colorRes = when (addPriority) {
            TaskPriority.HIGH -> R.color.priority_high
            TaskPriority.NORMAL -> R.color.text_muted
            TaskPriority.LOW -> R.color.accent_sage
        }
        binding.btnPriorityToggle.setColorFilter(ctx.getColor(colorRes))
    }

    private fun submitNewTask() {
        val title = binding.etQuickTask.text?.toString().orEmpty().trim()
        if (title.isEmpty()) return
        repo.addTask(title, addPriority)
        binding.etQuickTask.setText("")
        addPriority = TaskPriority.NORMAL
        updatePriorityToggleIcon()
        refreshAll(syncWallpaper = true)
    }

    private fun setupActions() {
        binding.cardMiniPreview.setOnClickListener {
            startActivity(Intent(requireContext(), PreviewActivity::class.java))
        }
        binding.btnCustomizeStyle.setOnClickListener {
            (activity as? MainActivity)?.openWallpaperTab()
        }
        binding.btnApplyQuick.setOnClickListener {
            applyWallpaperManually()
        }
        binding.btnClearCompleted.setOnClickListener {
            val removed = repo.clearCompleted()
            if (removed > 0) {
                refreshAll(syncWallpaper = true)
                Toast.makeText(
                    requireContext(),
                    if (removed == 1) "Cleared 1 completed task" else "Cleared $removed completed tasks",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(requireContext(), "No completed tasks to clear", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun refreshAll(syncWallpaper: Boolean) {
        if (_binding == null) return
        val tasks = repo.getTasks()
        val settings = repo.getSettings()
        val pending = tasks.count { !it.isDone }
        val done = tasks.count { it.isDone }

        adapter.submitList(tasks)
        binding.emptyState.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
        binding.rvTasks.visibility = if (tasks.isEmpty()) View.GONE else View.VISIBLE

        binding.tvSubtitle.text = when {
            tasks.isEmpty() -> "No tasks yet"
            pending == 0 -> "All $done completed"
            else -> "$pending pending · $done done"
        }

        binding.btnClearCompleted.visibility = if (done > 0) View.VISIBLE else View.GONE

        val template = repo.resolveTemplate(settings)
        binding.tvActiveTemplate.text = template.displayName
        binding.tvSyncStatus.text = if (settings.autoUpdate) {
            "Auto-sync on"
        } else {
            "Manual sync"
        }

        renderMiniPreview()
        TodoWidgetProvider.refreshAllWidgets(requireContext())

        if (syncWallpaper && settings.autoUpdate) {
            binding.tvSyncStatus.text = "Updating wallpaper..."
            WallpaperUpdater.scheduleIfAutoEnabled(requireContext()) { result ->
                if (_binding != null) {
                    binding.tvSyncStatus.text = if (result.success) {
                        "Wallpaper synced"
                    } else {
                        "Sync paused"
                    }
                }
            }
        }
    }

    private fun applyWallpaperManually() {
        binding.btnApplyQuick.isEnabled = false
        binding.tvSyncStatus.text = "Applying..."
        viewLifecycleOwner.lifecycleScope.launch {
            val result = WallpaperUpdater.applyNow(requireContext())
            if (_binding != null) {
                binding.btnApplyQuick.isEnabled = true
                binding.tvSyncStatus.text = if (result.success) "Wallpaper synced" else "Apply failed"
                Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderMiniPreview() {
        previewJob?.cancel()
        val appContext = requireContext().applicationContext
        val tasks = repo.getTasks()
        val settings = repo.getSettings()
        previewJob = viewLifecycleOwner.lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                WallpaperRenderer.render(appContext, tasks, settings, 360, 640)
            }
            if (_binding != null) {
                val old = previewBitmap
                previewBitmap = bmp
                binding.ivMiniPreview.setImageBitmap(bmp)
                old?.recycle()
            } else {
                bmp.recycle()
            }
        }
    }

    private fun showEditDialog(task: TodoTask) {
        val dialogBinding = DialogEditTaskBinding.inflate(layoutInflater)
        dialogBinding.etEditTitle.setText(task.title)
        dialogBinding.etEditTitle.setSelection(task.title.length)
        when (task.priority) {
            TaskPriority.HIGH -> dialogBinding.chipEditHigh.isChecked = true
            TaskPriority.NORMAL -> dialogBinding.chipEditNormal.isChecked = true
            TaskPriority.LOW -> dialogBinding.chipEditLow.isChecked = true
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.edit_task_title)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.save) { _, _ ->
                val updatedTitle = dialogBinding.etEditTitle.text?.toString().orEmpty().trim()
                if (updatedTitle.isNotEmpty()) {
                    val priority = when {
                        dialogBinding.chipEditHigh.isChecked -> TaskPriority.HIGH
                        dialogBinding.chipEditLow.isChecked -> TaskPriority.LOW
                        else -> TaskPriority.NORMAL
                    }
                    repo.updateTask(task.id, updatedTitle, priority)
                    refreshAll(syncWallpaper = true)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.delete) { _, _ ->
                repo.deleteTask(task.id)
                refreshAll(syncWallpaper = true)
            }
            .create()

        dialog.show()
    }

    override fun onDestroyView() {
        previewJob?.cancel()
        previewBitmap?.recycle()
        previewBitmap = null
        _binding = null
        super.onDestroyView()
    }
}
