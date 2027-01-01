package com.stilllist.app.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.stilllist.app.R
import com.stilllist.app.databinding.ItemTaskBinding
import com.stilllist.app.model.TaskPriority
import com.stilllist.app.model.TodoTask
import java.util.Collections

class TaskAdapter(
    private val onToggle: (TodoTask) -> Unit,
    private val onEdit: (TodoTask) -> Unit
) : ListAdapter<TodoTask, TaskAdapter.TaskViewHolder>(TaskDiffCallback) {

    fun moveItem(fromPos: Int, toPos: Int): List<String> {
        val mutable = currentList.toMutableList()
        if (fromPos in mutable.indices && toPos in mutable.indices) {
            Collections.swap(mutable, fromPos, toPos)
            submitList(mutable)
        }
        return mutable.map { it.id }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TaskViewHolder(
        private val binding: ItemTaskBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(task: TodoTask) {
            val ctx = binding.root.context
            binding.tvTaskTitle.text = task.title

            if (task.isDone) {
                binding.ivCheck.setImageResource(R.drawable.ic_check_circle_filled)
                binding.ivCheck.setColorFilter(ContextCompat.getColor(ctx, R.color.accent_sage))
                binding.tvTaskTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
                binding.tvTaskTitle.paintFlags =
                    binding.tvTaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                binding.viewPriorityDot.visibility = View.GONE
                binding.tvPriorityLabel.visibility = View.GONE
                binding.rootCard.alpha = 0.72f
            } else {
                binding.ivCheck.setImageResource(R.drawable.ic_check_circle_outline)
                val checkTint = if (task.priority == TaskPriority.HIGH) {
                    R.color.priority_high
                } else {
                    R.color.checkbox_stroke
                }
                binding.ivCheck.setColorFilter(ContextCompat.getColor(ctx, checkTint))
                binding.tvTaskTitle.setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                binding.tvTaskTitle.paintFlags =
                    binding.tvTaskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.rootCard.alpha = 1.0f

                when (task.priority) {
                    TaskPriority.HIGH -> {
                        binding.viewPriorityDot.visibility = View.VISIBLE
                        binding.viewPriorityDot.backgroundTintList =
                            ContextCompat.getColorStateList(ctx, R.color.priority_high)
                        binding.tvPriorityLabel.visibility = View.VISIBLE
                        binding.tvPriorityLabel.text = "Priority"
                        binding.tvPriorityLabel.setTextColor(
                            ContextCompat.getColor(ctx, R.color.priority_high)
                        )
                    }
                    TaskPriority.LOW -> {
                        binding.viewPriorityDot.visibility = View.GONE
                        binding.tvPriorityLabel.visibility = View.VISIBLE
                        binding.tvPriorityLabel.text = "Low"
                        binding.tvPriorityLabel.setTextColor(
                            ContextCompat.getColor(ctx, R.color.text_muted)
                        )
                    }
                    TaskPriority.NORMAL -> {
                        binding.viewPriorityDot.visibility = View.GONE
                        binding.tvPriorityLabel.visibility = View.GONE
                    }
                }
            }

            binding.btnCheckTouch.setOnClickListener { onToggle(task) }
            binding.rootCard.setOnClickListener { onEdit(task) }
        }
    }

    private object TaskDiffCallback : DiffUtil.ItemCallback<TodoTask>() {
        override fun areItemsTheSame(oldItem: TodoTask, newItem: TodoTask): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: TodoTask, newItem: TodoTask): Boolean =
            oldItem == newItem
    }
}
