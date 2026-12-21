package com.dimsotis.forgedesk.core.apps

import com.dimsotis.forgedesk.data.AppCategory
import com.dimsotis.forgedesk.data.InstalledApp

/** Fast zero-permission local heuristic classifier for Drawer category tabs. */
object AppCategorizer {
    fun categorize(app: InstalledApp): AppCategory {
        val hay = "${app.packageName} ${app.systemLabel} ${app.displayLabel}".lowercase()
        return when {
            hay.containsAny(
                "telegram", "ayugram", "whatsapp", "viber", "threads", "instagram",
                "vk.", "vkontakte", "facebook", "twitter", "discord", "slack", "max",
                "messenger", "signal", "reddit", "snapchat", "tiktok", "почта", "mail", "gmail", "yandex.mail"
            ) -> AppCategory.SOCIAL

            hay.containsAny(
                "game", "playgames", "clash", "angry", "minecraft", "brawl", "roblox",
                "pubg", "steam", "chess", "backgammon", "puzzle", "shooter", "racing",
                "unity", "supercell", "genshin", "нарды", "игр"
            ) -> AppCategory.GAMES

            hay.containsAny(
                "youtube", "music", "spotify", "kinopoisk", "netflix", "twitch",
                "vlc", "gallery", "photos", "camera", "video", "audio", "podcast",
                "radio", "plex", "kodi", "sound", "музык", "видео", "фото", "камер", "галере"
            ) -> AppCategory.MEDIA

            hay.containsAny(
                "settings", "calculator", "calendar", "clock", "notes", "keep",
                "files", "manager", "browser", "chrome", "firefox", "edge", "vpn",
                "amnezia", "authenticator", "maps", "2gis", "navigator", "taxi", "bank",
                "sber", "tinkoff", "yandex", "translate", "terminal", "adb", "bambu",
                "настройк", "калькул", "календар", "часы", "заметк", "файл", "карт", "банк", "перевод"
            ) -> AppCategory.TOOLS

            else -> AppCategory.OTHER
        }
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
