package com.stilllist.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.stilllist.app.R
import com.stilllist.app.data.TaskRepository
import com.stilllist.app.databinding.FragmentWallpaperBinding
import com.stilllist.app.model.FontSizePreset
import com.stilllist.app.model.ScrimStyle
import com.stilllist.app.model.TemplateCatalog
import com.stilllist.app.model.VerticalPosition
import com.stilllist.app.model.WallpaperSettings
import com.stilllist.app.model.WallpaperTarget
import com.stilllist.app.wallpaper.WallpaperRenderer
import com.stilllist.app.wallpaper.WallpaperUpdater
import com.stilllist.app.widget.TodoWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WallpaperFragment : Fragment() {

    private var _binding: FragmentWallpaperBinding? = null
    private val binding get() = _binding!!

    private lateinit var repo: TaskRepository
    private lateinit var settings: WallpaperSettings
    private lateinit var templateAdapter: TemplateAdapter
    private var previewBitmap: Bitmap? = null
    private var previewJob: Job? = null
    private var suppressListeners = false

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some providers grant temporary read access only; still usable immediately
            }
            settings = settings.copy(
                templateId = TemplateCatalog.CUSTOM_ID,
                customImageUri = uri.toString()
            )
            persistAndPreview()
            templateAdapter.setSelected("")
            updateCustomPhotoControls()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWallpaperBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = TaskRepository(requireContext())
        settings = repo.getSettings()

        setupTemplateGallery()
        bindControls()
        setupListeners()
        updateCustomPhotoControls()
        renderPreview()
    }

    override fun onResume() {
        super.onResume()
        settings = repo.getSettings()
        bindControls()
        templateAdapter.setSelected(settings.templateId)
        updateCustomPhotoControls()
        renderPreview()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            settings = repo.getSettings()
            bindControls()
            templateAdapter.setSelected(settings.templateId)
            updateCustomPhotoControls()
            renderPreview()
        }
    }

    private fun setupTemplateGallery() {
        templateAdapter = TemplateAdapter(
            templates = TemplateCatalog.templates,
            selectedId = settings.templateId,
            onSelect = { template ->
                settings = settings.copy(templateId = template.id)
                templateAdapter.setSelected(template.id)
                persistAndPreview()
                updateCustomPhotoControls()
            }
        )
        binding.rvTemplates.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvTemplates.adapter = templateAdapter
    }

    private fun bindControls() {
        suppressListeners = true
        binding.etHeadingTitle.setText(settings.headingTitle)

        when (settings.target) {
            WallpaperTarget.BOTH -> binding.toggleTarget.check(R.id.btnTargetBoth)
            WallpaperTarget.HOME -> binding.toggleTarget.check(R.id.btnTargetHome)
            WallpaperTarget.LOCK -> binding.toggleTarget.check(R.id.btnTargetLock)
        }

        when (settings.position) {
            VerticalPosition.UPPER -> binding.togglePosition.check(R.id.btnPosUpper)
            VerticalPosition.CENTER -> binding.togglePosition.check(R.id.btnPosCenter)
            VerticalPosition.LOWER -> binding.togglePosition.check(R.id.btnPosLower)
        }

        when (settings.fontSize) {
            FontSizePreset.SMALL -> binding.toggleFontSize.check(R.id.btnSizeSmall)
            FontSizePreset.MEDIUM -> binding.toggleFontSize.check(R.id.btnSizeMedium)
            FontSizePreset.LARGE -> binding.toggleFontSize.check(R.id.btnSizeLarge)
        }

        when (settings.scrimStyle) {
            ScrimStyle.NONE -> binding.toggleScrim.check(R.id.btnScrimOff)
            ScrimStyle.VEIL -> binding.toggleScrim.check(R.id.btnScrimSubtle)
            ScrimStyle.CARD -> binding.toggleScrim.check(R.id.btnScrimCard)
        }

        binding.switchShowDate.isChecked = settings.showDate
        binding.switchShowProgress.isChecked = settings.showProgress
        binding.switchShowCompleted.isChecked = settings.showCompleted
        binding.switchAutoUpdate.isChecked = settings.autoUpdate
        binding.switchCustomDarkText.isChecked = settings.customUseDarkText
        suppressListeners = false
    }

    private fun updateCustomPhotoControls() {
        val isCustom = settings.templateId == TemplateCatalog.CUSTOM_ID &&
            !settings.customImageUri.isNullOrBlank()
        binding.rowCustomTextTone.visibility = if (isCustom) View.VISIBLE else View.GONE
    }

    private fun setupListeners() {
        binding.cardPreview.setOnClickListener {
            startActivity(Intent(requireContext(), PreviewActivity::class.java))
        }

        binding.btnPickCustomPhoto.setOnClickListener {
            pickImageLauncher.launch(arrayOf("image/*"))
        }

        binding.switchCustomDarkText.setOnCheckedChangeListener { _, checked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            settings = settings.copy(customUseDarkText = checked)
            persistAndPreview()
        }

        binding.btnApplyHeading.setOnClickListener {
            applyHeadingText()
        }
        binding.etHeadingTitle.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                applyHeadingText()
                true
            } else {
                false
            }
        }

        binding.toggleTarget.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressListeners) return@addOnButtonCheckedListener
            val target = when (checkedId) {
                R.id.btnTargetHome -> WallpaperTarget.HOME
                R.id.btnTargetLock -> WallpaperTarget.LOCK
                else -> WallpaperTarget.BOTH
            }
            settings = settings.copy(target = target)
            repo.saveSettings(settings)
        }

        binding.togglePosition.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressListeners) return@addOnButtonCheckedListener
            val pos = when (checkedId) {
                R.id.btnPosUpper -> VerticalPosition.UPPER
                R.id.btnPosLower -> VerticalPosition.LOWER
                else -> VerticalPosition.CENTER
            }
            settings = settings.copy(position = pos)
            persistAndPreview()
        }

        binding.toggleFontSize.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressListeners) return@addOnButtonCheckedListener
            val size = when (checkedId) {
                R.id.btnSizeSmall -> FontSizePreset.SMALL
                R.id.btnSizeLarge -> FontSizePreset.LARGE
                else -> FontSizePreset.MEDIUM
            }
            settings = settings.copy(fontSize = size)
            persistAndPreview()
        }

        binding.toggleScrim.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressListeners) return@addOnButtonCheckedListener
            val scrim = when (checkedId) {
                R.id.btnScrimOff -> ScrimStyle.NONE
                R.id.btnScrimCard -> ScrimStyle.CARD
                else -> ScrimStyle.VEIL
            }
            settings = settings.copy(scrimStyle = scrim)
            persistAndPreview()
        }

        binding.switchShowDate.setOnCheckedChangeListener { _, checked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            settings = settings.copy(showDate = checked)
            persistAndPreview()
        }

        binding.switchShowProgress.setOnCheckedChangeListener { _, checked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            settings = settings.copy(showProgress = checked)
            persistAndPreview()
        }

        binding.switchShowCompleted.setOnCheckedChangeListener { _, checked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            settings = settings.copy(showCompleted = checked)
            persistAndPreview()
        }

        binding.switchAutoUpdate.setOnCheckedChangeListener { _, checked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            settings = settings.copy(autoUpdate = checked)
            repo.saveSettings(settings)
        }

        binding.btnApplyWallpaper.setOnClickListener {
            applyHeadingText(quiet = true)
            binding.btnApplyWallpaper.isEnabled = false
            binding.btnApplyWallpaper.text = getString(R.string.applying_wallpaper)
            viewLifecycleOwner.lifecycleScope.launch {
                val result = WallpaperUpdater.applyNow(requireContext())
                TodoWidgetProvider.refreshAllWidgets(requireContext())
                if (_binding != null) {
                    binding.btnApplyWallpaper.isEnabled = true
                    binding.btnApplyWallpaper.text = getString(R.string.apply_wallpaper)
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun applyHeadingText(quiet: Boolean = false) {
        val next = binding.etHeadingTitle.text?.toString().orEmpty().trim()
        settings = settings.copy(headingTitle = next)
        persistAndPreview()
        if (!quiet) {
            Toast.makeText(requireContext(), "Heading updated", Toast.LENGTH_SHORT).show()
        }
    }

    private fun persistAndPreview() {
        repo.saveSettings(settings)
        TodoWidgetProvider.refreshAllWidgets(requireContext())
        renderPreview()
    }

    private fun renderPreview() {
        previewJob?.cancel()
        val appContext = requireContext().applicationContext
        val tasks = repo.getTasks()
        val currentSettings = settings
        previewJob = viewLifecycleOwner.lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                WallpaperRenderer.render(appContext, tasks, currentSettings, 540, 960)
            }
            if (_binding != null) {
                val old = previewBitmap
                previewBitmap = bmp
                binding.ivWallpaperPreview.setImageBitmap(bmp)
                old?.recycle()
            } else {
                bmp.recycle()
            }
        }
    }

    override fun onDestroyView() {
        previewJob?.cancel()
        previewBitmap?.recycle()
        previewBitmap = null
        _binding = null
        super.onDestroyView()
    }
}
