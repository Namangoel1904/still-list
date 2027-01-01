package com.stilllist.app.model

enum class WallpaperTarget(val code: Int, val label: String) {
    BOTH(0, "Both"),
    HOME(1, "Home"),
    LOCK(2, "Lock");

    companion object {
        fun fromCode(code: Int): WallpaperTarget =
            entries.firstOrNull { it.code == code } ?: BOTH
    }
}

enum class VerticalPosition(val code: Int, val label: String, val anchorFraction: Float) {
    UPPER(0, "Upper", 0.21f),
    CENTER(1, "Center", 0.42f),
    LOWER(2, "Lower", 0.62f);

    companion object {
        fun fromCode(code: Int): VerticalPosition =
            entries.firstOrNull { it.code == code } ?: CENTER
    }
}

enum class ScrimStyle(val code: Int, val label: String) {
    NONE(0, "Off"),
    VEIL(1, "Subtle"),
    CARD(2, "Card");

    companion object {
        fun fromCode(code: Int): ScrimStyle =
            entries.firstOrNull { it.code == code } ?: CARD
    }
}

enum class FontSizePreset(val code: Int, val label: String, val scale: Float) {
    SMALL(0, "S", 0.88f),
    MEDIUM(1, "M", 1.0f),
    LARGE(2, "L", 1.16f);

    companion object {
        fun fromCode(code: Int): FontSizePreset =
            entries.firstOrNull { it.code == code } ?: MEDIUM
    }
}

data class WallpaperSettings(
    val templateId: String = "sage_mist",
    val customImageUri: String? = null,
    val customUseDarkText: Boolean = false,
    val headingTitle: String = "TODAY'S FOCUS",
    val showDate: Boolean = true,
    val showProgress: Boolean = true,
    val showCompleted: Boolean = true,
    val maxVisibleTasks: Int = 9,
    val fontSize: FontSizePreset = FontSizePreset.MEDIUM,
    val position: VerticalPosition = VerticalPosition.CENTER,
    val scrimStyle: ScrimStyle = ScrimStyle.VEIL,
    val target: WallpaperTarget = WallpaperTarget.BOTH,
    val autoUpdate: Boolean = true,
    val lastAppliedAt: Long = 0L
)
