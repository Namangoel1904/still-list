package com.stilllist.app.model

import androidx.annotation.DrawableRes
import com.stilllist.app.R

/**
 * Curated calming abstract wallpaper templates.
 * Each template specifies carefully balanced ink, muted accent, and scrim colors
 * so the overlaid to-do list stays crisp and soothing without harsh contrast.
 */
data class WallpaperTemplate(
    val id: String,
    val displayName: String,
    val subtitle: String,
    @DrawableRes val drawableRes: Int,
    val isDark: Boolean,
    val headingColor: Int,
    val primaryTextColor: Int,
    val completedTextColor: Int,
    val mutedTextColor: Int,
    val accentColor: Int,
    val highPriorityColor: Int,
    val checkboxBorderColor: Int,
    val scrimColor: Int,
    val widgetBgColor: Int,
    val widgetBorderColor: Int
)

object TemplateCatalog {
    const val CUSTOM_ID = "custom_photo"

    val templates: List<WallpaperTemplate> = listOf(
        WallpaperTemplate(
            id = "sage_mist",
            displayName = "Sage Mist",
            subtitle = "Light · Watercolor",
            drawableRes = R.drawable.tpl_sage_mist,
            isDark = false,
            headingColor = 0xFF39483E.toInt(),
            primaryTextColor = 0xFF242D27.toInt(),
            completedTextColor = 0xFF7B877E.toInt(),
            mutedTextColor = 0xFF5D6B62.toInt(),
            accentColor = 0xFF587260.toInt(),
            highPriorityColor = 0xFFA45A4A.toInt(),
            checkboxBorderColor = 0xFF6B7D70.toInt(),
            scrimColor = 0xFFF7F8F5.toInt(),
            widgetBgColor = 0xE6F4F5F0.toInt(),
            widgetBorderColor = 0x66587260.toInt()
        ),
        WallpaperTemplate(
            id = "linen_stone",
            displayName = "Linen Stone",
            subtitle = "Light · Paper",
            drawableRes = R.drawable.tpl_linen_stone,
            isDark = false,
            headingColor = 0xFF4A4239.toInt(),
            primaryTextColor = 0xFF2E2924.toInt(),
            completedTextColor = 0xFF8C8479.toInt(),
            mutedTextColor = 0xFF6F665B.toInt(),
            accentColor = 0xFF7A6A58.toInt(),
            highPriorityColor = 0xFF9E5341.toInt(),
            checkboxBorderColor = 0xFF827566.toInt(),
            scrimColor = 0xFFFAF8F3.toInt(),
            widgetBgColor = 0xE8F6F2EA.toInt(),
            widgetBorderColor = 0x667A6A58.toInt()
        ),
        WallpaperTemplate(
            id = "slate_dusk",
            displayName = "Slate Dusk",
            subtitle = "Dark · Atmospheric",
            drawableRes = R.drawable.tpl_slate_dusk,
            isDark = true,
            headingColor = 0xFFD9E1EE.toInt(),
            primaryTextColor = 0xFFEDF1F7.toInt(),
            completedTextColor = 0xFF8B97AD.toInt(),
            mutedTextColor = 0xFFA5B1C6.toInt(),
            accentColor = 0xFF9BB0CE.toInt(),
            highPriorityColor = 0xFFD58C7E.toInt(),
            checkboxBorderColor = 0xFF9AA8BF.toInt(),
            scrimColor = 0xFF1F2532.toInt(),
            widgetBgColor = 0xE0252C3B.toInt(),
            widgetBorderColor = 0x559BB0CE.toInt()
        ),
        WallpaperTemplate(
            id = "charcoal_zen",
            displayName = "Charcoal Zen",
            subtitle = "Dark · OLED Saver",
            drawableRes = R.drawable.tpl_charcoal_zen,
            isDark = true,
            headingColor = 0xFFE5DFD5.toInt(),
            primaryTextColor = 0xFFF2EFE9.toInt(),
            completedTextColor = 0xFF847E75.toInt(),
            mutedTextColor = 0xFFA8A095.toInt(),
            accentColor = 0xFFB8A28A.toInt(),
            highPriorityColor = 0xFFC97F6E.toInt(),
            checkboxBorderColor = 0xFF9E9488.toInt(),
            scrimColor = 0xFF181715.toInt(),
            widgetBgColor = 0xE61E1D1B.toInt(),
            widgetBorderColor = 0x55B8A28A.toInt()
        ),
        WallpaperTemplate(
            id = "dusk_sand",
            displayName = "Dusk Sand",
            subtitle = "Light · Warm Clay",
            drawableRes = R.drawable.tpl_dusk_sand,
            isDark = false,
            headingColor = 0xFF5A463B.toInt(),
            primaryTextColor = 0xFF332822.toInt(),
            completedTextColor = 0xFF927E72.toInt(),
            mutedTextColor = 0xFF776156.toInt(),
            accentColor = 0xFF9B715E.toInt(),
            highPriorityColor = 0xFFA8513E.toInt(),
            checkboxBorderColor = 0xFF8C7264.toInt(),
            scrimColor = 0xFFFAF6F0.toInt(),
            widgetBgColor = 0xE8F6EFE7.toInt(),
            widgetBorderColor = 0x669B715E.toInt()
        ),
        WallpaperTemplate(
            id = "pine_silence",
            displayName = "Pine Silence",
            subtitle = "Dark · Topographic",
            drawableRes = R.drawable.tpl_pine_silence,
            isDark = true,
            headingColor = 0xFFD4E0D8.toInt(),
            primaryTextColor = 0xFFECF2EE.toInt(),
            completedTextColor = 0xFF809187.toInt(),
            mutedTextColor = 0xFF9FB0A5.toInt(),
            accentColor = 0xFF92B09E.toInt(),
            highPriorityColor = 0xFFD28E7B.toInt(),
            checkboxBorderColor = 0xFF8DA195.toInt(),
            scrimColor = 0xFF1D2823.toInt(),
            widgetBgColor = 0xE2222E28.toInt(),
            widgetBorderColor = 0x5592B09E.toInt()
        )
    )

    val defaultTemplate: WallpaperTemplate
        get() = templates.first()

    fun findById(id: String): WallpaperTemplate {
        return templates.firstOrNull { it.id == id } ?: defaultTemplate
    }

    /**
     * When using a user-selected custom photo, we adapt ink colors based on
     * whether the user prefers a light or dark overlay style.
     */
    fun customFallbackTemplate(useDarkText: Boolean): WallpaperTemplate {
        return if (useDarkText) {
            findById("linen_stone").copy(
                id = CUSTOM_ID,
                displayName = "Custom Photo",
                subtitle = "Your image"
            )
        } else {
            findById("charcoal_zen").copy(
                id = CUSTOM_ID,
                displayName = "Custom Photo",
                subtitle = "Your image"
            )
        }
    }
}
