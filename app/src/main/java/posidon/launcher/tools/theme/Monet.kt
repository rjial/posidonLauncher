package posidon.launcher.tools.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.RequiresApi
import posidon.launcher.Global
import posidon.launcher.storage.Settings

/**
 * Material You colors, taken from the system palette (which is based on the wallpaper).
 * They're layered on top of the color settings, so the user's own colors aren't lost.
 */
object Monet {

    const val KEY = "theme:monet"

    val isAvailable get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    /**
     * Has to be called when the system palette or dark mode could've changed
     */
    fun update(context: Context) {
        val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Settings[KEY, false]) getColors(context) else emptyMap()
        if (Settings.colorOverrides == colors) return
        Settings.colorOverrides = colors
        Global.accentColor = Settings["accent", 0x1155ff] or -0x1000000
        Global.customized = true
        Global.shouldSetApps = true
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun getColors(context: Context): Map<String, Int> {
        val isDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        fun color(light: Int, dark: Int) = context.getColor(if (isDark) dark else light)
        fun Int.withAlpha(alpha: Int) = this and 0x00ffffff or (alpha shl 24)

        val primary = color(android.R.color.system_accent1_500, android.R.color.system_accent1_200)
        val surface = color(android.R.color.system_neutral1_10, android.R.color.system_neutral1_900)
        val container = color(android.R.color.system_neutral2_50, android.R.color.system_neutral2_800)
        val onSurface = color(android.R.color.system_neutral1_900, android.R.color.system_neutral1_50)
        val onSurfaceVariant = color(android.R.color.system_neutral2_700, android.R.color.system_neutral2_100)
        val accentContainer = color(android.R.color.system_accent1_100, android.R.color.system_accent1_700)
        val onAccentContainer = color(android.R.color.system_accent1_900, android.R.color.system_accent1_50)

        return mapOf(
            "accent" to primary,
            "icon:background" to accentContainer,

            "drawer:background_color" to surface.withAlpha(0xe6),
            "drawer:labels:color" to onSurface,
            "drawer:scrollbar:text_color" to onSurfaceVariant,
            "drawer:scrollbar:highlight_color" to primary,
            "drawer:scrollbar:floating_color" to onSurface,

            "dock:background_color" to surface.withAlpha(0xcc),
            "dock:labels:color" to onSurface,
            "docksearchcolor" to container,
            "docksearchtxtcolor" to onSurfaceVariant,

            "searchUiBg" to surface.withAlpha(0xe6),
            "searchcolor" to container,
            "searchtxtcolor" to onSurface,
            "searchhintcolor" to onSurfaceVariant,

            "folderBG" to accentContainer,
            "folder:window:bg_color" to surface.withAlpha(0xf2),
            "folder:title_color" to onSurface,
            "folder:labels:color" to onSurface,

            "feed:card_bg" to container,
            "feed:card_txt_color" to onSurface,
            "feed:card_swipe_bg_color" to accentContainer.withAlpha(0x88),
            "news:cards:source:bg_color" to accentContainer,
            "news:cards:source:fg_color" to onAccentContainer,
            "contacts_card:bg_color" to container,
            "contacts_card:text_color" to onSurface,

            "notificationbgcolor" to container,
            "notificationtitlecolor" to onSurface,
            "notificationtxtcolor" to onSurfaceVariant,
            "notificationActionBGColor" to accentContainer,
            "notificationActionTextColor" to onAccentContainer,
            "notif:card_swipe_bg_color" to accentContainer.withAlpha(0x88),
        )
    }
}
