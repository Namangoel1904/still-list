package com.stilllist.app.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.stilllist.app.R
import com.stilllist.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val tasksFragment = TasksFragment()
    private val wallpaperFragment = WallpaperFragment()
    private var activeTab = TAB_TASKS

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right
            )
            binding.bottomNav.updatePadding(bottom = bars.bottom)
            insets
        }

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, wallpaperFragment, TAG_WALLPAPER)
                .hide(wallpaperFragment)
                .add(R.id.fragmentContainer, tasksFragment, TAG_TASKS)
                .commit()
        } else {
            activeTab = savedInstanceState.getInt(KEY_ACTIVE_TAB, TAB_TASKS)
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_tasks -> {
                    switchTab(TAB_TASKS)
                    true
                }
                R.id.nav_wallpaper -> {
                    switchTab(TAB_WALLPAPER)
                    true
                }
                else -> false
            }
        }
    }

    fun openWallpaperTab() {
        binding.bottomNav.selectedItemId = R.id.nav_wallpaper
    }

    private fun switchTab(target: Int) {
        if (target == activeTab) return
        val from = findFragmentByTab(activeTab)
        val to = findFragmentByTab(target)
        val tx = supportFragmentManager.beginTransaction()
        if (from != null) tx.hide(from)
        if (to != null) tx.show(to)
        tx.commit()
        activeTab = target
    }

    private fun findFragmentByTab(tab: Int): Fragment? {
        return when (tab) {
            TAB_TASKS -> supportFragmentManager.findFragmentByTag(TAG_TASKS) ?: tasksFragment
            TAB_WALLPAPER -> supportFragmentManager.findFragmentByTag(TAG_WALLPAPER) ?: wallpaperFragment
            else -> null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_ACTIVE_TAB, activeTab)
    }

    companion object {
        private const val TAG_TASKS = "tab_tasks"
        private const val TAG_WALLPAPER = "tab_wallpaper"
        private const val KEY_ACTIVE_TAB = "active_tab"
        private const val TAB_TASKS = 0
        private const val TAB_WALLPAPER = 1
    }
}
