package com.stilllist.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.stilllist.app.R
import com.stilllist.app.databinding.ItemTemplateBinding
import com.stilllist.app.model.WallpaperTemplate

class TemplateAdapter(
    private val templates: List<WallpaperTemplate>,
    private var selectedId: String,
    private val onSelect: (WallpaperTemplate) -> Unit
) : RecyclerView.Adapter<TemplateAdapter.TemplateViewHolder>() {

    fun setSelected(id: String) {
        if (selectedId == id) return
        val oldIndex = templates.indexOfFirst { it.id == selectedId }
        val newIndex = templates.indexOfFirst { it.id == id }
        selectedId = id
        if (oldIndex >= 0) notifyItemChanged(oldIndex)
        if (newIndex >= 0) notifyItemChanged(newIndex)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TemplateViewHolder {
        val binding =
            ItemTemplateBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TemplateViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TemplateViewHolder, position: Int) {
        holder.bind(templates[position])
    }

    override fun getItemCount(): Int = templates.size

    inner class TemplateViewHolder(
        private val binding: ItemTemplateBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(template: WallpaperTemplate) {
            val ctx = binding.root.context
            val isSelected = template.id == selectedId

            binding.ivTemplateThumb.setImageResource(template.drawableRes)
            binding.tvTemplateName.text = template.displayName
            binding.tvTemplateTone.text = if (template.isDark) "Dark" else "Light"

            binding.cardTemplate.strokeWidth = if (isSelected) {
                (2.5f * ctx.resources.displayMetrics.density).toInt()
            } else {
                (1f * ctx.resources.displayMetrics.density).toInt()
            }
            binding.cardTemplate.strokeColor = ContextCompat.getColor(
                ctx,
                if (isSelected) R.color.accent_sage else R.color.stroke_subtle
            )
            binding.ivSelectedBadge.visibility = if (isSelected) View.VISIBLE else View.GONE

            binding.root.setOnClickListener {
                onSelect(template)
            }
        }
    }
}
