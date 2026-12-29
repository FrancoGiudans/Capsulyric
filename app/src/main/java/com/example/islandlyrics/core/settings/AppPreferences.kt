/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.core.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

// Old backups could store values of the wrong type. Avoid copying all preferences on hot paths.
internal fun SharedPreferences.booleanOrDefault(key: String, default: Boolean = false): Boolean =
    try {
        getBoolean(key, default)
    } catch (_: ClassCastException) {
        default
    }

internal fun SharedPreferences.intOrDefault(key: String, default: Int): Int =
    try {
        getInt(key, default)
    } catch (_: ClassCastException) {
        default
    }

internal fun SharedPreferences.stringOrNull(key: String): String? =
    try {
        getString(key, null)
    } catch (_: ClassCastException) {
        null
    }

enum class MiuixNavigationBarStyle(val preferenceValue: String) {
    NORMAL("normal"),
    FLOATING("floating"),
    LIQUID("liquid");

    companion object {
        fun fromPreference(value: String?): MiuixNavigationBarStyle =
            entries.firstOrNull { it.preferenceValue == value } ?: NORMAL
    }
}

enum class MiuixMaterialStyle(val preferenceValue: String) {
    FROSTED_GLASS("frosted_glass"),
    SOFT_GLASS("soft_glass");

    companion object {
        fun fromPreference(value: String?): MiuixMaterialStyle =
            entries.firstOrNull { it.preferenceValue == value } ?: FROSTED_GLASS
    }
}

object AppPreferences {
    const val NAME = "IslandLyricsPrefs"
    private const val LOCAL_LISTENING_NAME = "LocalListeningPrefs"

    object Keys {
        const val NOTIFICATION_ACTIONS_STYLE = "notification_actions_style"
        const val NOTIFICATION_CLICK_STYLE = "notification_click_style"
        const val LIVE_UPDATE_SHOW_PROGRESS_BAR = "live_update_show_progress_bar"
        const val PROGRESS_BAR_COLOR_ENABLED = "progress_bar_color_enabled"
        const val DYNAMIC_ICON_STYLE = "dynamic_icon_style"
        const val DISABLE_LYRIC_SCROLLING = "disable_lyric_scrolling"
        const val SUPER_ISLAND_ENABLED_LEGACY = "super_island_enabled"
        const val SUPER_ISLAND_TEXT_COLOR_ENABLED = "super_island_text_color_enabled"
        const val SUPER_ISLAND_SHARE_ENABLED = "super_island_share_enabled"
        const val SUPER_ISLAND_SHARE_FORMAT = "super_island_share_format"
        const val SUPER_ISLAND_MEDIA_BUTTON_LAYOUT = "super_island_media_button_layout"
        const val SUPER_ISLAND_NOTIFICATION_STYLE = "super_island_notification_style"
        const val SUPER_ISLAND_DUAL_LINE_MODE = "super_island_dual_line_mode"
        const val SUPER_ISLAND_SHOW_PROGRESS_BAR = "super_island_show_progress_bar"
        const val SUPER_ISLAND_SMALL_ISLAND_SHOW_PROGRESS_BAR = "super_island_small_island_show_progress_bar"
        const val SUPER_ISLAND_COLLAPSED_RIGHT_PROGRESS_RING = "super_island_collapsed_right_progress_ring"
        const val SUPER_ISLAND_SECONDARY_TEXT_MODES = "super_island_secondary_text_modes"
        const val SUPER_ISLAND_TEMPLATE18_TEXT_MODES = "super_island_template18_text_modes"
        const val SUPER_ISLAND_TEMPLATE18_BUTTON_ACTION = "super_island_template18_button_action"
        const val SUPER_ISLAND_TEMPLATE2_PIC_SOURCE = "super_island_template2_pic_source"
        const val SUPER_ISLAND_TEMPLATE2_CUSTOM_PIC_URI = "super_island_template2_custom_pic_uri"
        const val SUPER_ISLAND_LYRIC_MODE = "super_island_lyric_mode"
        const val SUPER_ISLAND_FULL_LYRIC_SHOW_LEFT_COVER = "super_island_full_lyric_show_left_cover"
        const val SUPER_ISLAND_STANDARD_SHOW_LEFT_COVER = "super_island_standard_show_left_cover"
        const val XMSF_NETWORK_MODE = "block_xmsf_network_mode"
        const val XMSF_NETWORK_LEGACY = "block_xmsf_network"
        const val XMSF_NETWORK_CUSTOM_DURATION_MS = "block_xmsf_network_custom_duration_ms"
        const val DEV_MODE_ENABLED = "dev_mode_enabled"
        const val DEBUG_FORCED_ROM_TYPE = "debug_forced_rom_type"
        const val LOG_RECORD_LEVEL = "log_record_level"
        const val LAST_LOG_CLEANUP_TIME = "last_log_cleanup_time"
        const val LANGUAGE_CODE = "language_code"
        const val UI_USE_MIUIX = "ui_use_miuix"
        const val MIUIX_NAVIGATION_BAR_STYLE = "miuix_navigation_bar_style"
        const val MIUIX_MATERIAL_STYLE = "miuix_material_style"
        const val MIUIX_FLOATING_BOTTOM_BAR_ENABLED = "miuix_floating_bottom_bar_enabled"
        const val IS_SETUP_COMPLETE = "is_setup_complete"
        const val RECOMMEND_MEDIA_APP = "recommend_media_app"
        const val HIDE_RECENTS_ENABLED = "hide_recents_enabled"
        const val LAUNCHER_ALIAS_HIDDEN = "launcher_alias_hidden"
        const val CARD_BLUR_ENABLED = "card_blur_enabled"
        const val PREDICTIVE_BACK_ENABLED = "predictive_back_enabled"
        const val PREDICTIVE_BACK_ANIMATION_MODE = "predictive_back_animation_mode"
        const val PREDICTIVE_BACK_ANIMATION_STYLE = "predictive_back_animation_style"
        const val HOME_LYRIC_PREVIEW_DISPLAY_MODES = "home_lyric_preview_display_modes"
        const val HOME_LYRIC_PREVIEW_SECONDARY_MODES = "home_lyric_preview_secondary_modes"
        const val HOME_LYRIC_COLOR_ENABLED = "home_lyric_color_enabled"
        const val HOME_LYRIC_COLOR_SOURCE = "home_lyric_color_source"
        const val HOME_LYRIC_CUSTOM_COLOR = "home_lyric_custom_color"
        const val HOME_PROGRESS_COLOR_ENABLED = "home_progress_color_enabled"
        const val HOME_PROGRESS_COLOR_SOURCE = "home_progress_color_source"
        const val HOME_PROGRESS_CUSTOM_COLOR = "home_progress_custom_color"
        const val FULLSCREEN_PLAYBACK_ALBUM_PROGRESS = "fullscreen_playback_album_progress"
        const val FULLSCREEN_PLAYBACK_LYRIC_BLUR = "fullscreen_playback_lyric_blur"
        const val FULLSCREEN_PLAYBACK_ALBUM_TEXT = "fullscreen_playback_album_text"
        const val FULLSCREEN_PLAYBACK_KEEP_SCREEN_ON = "fullscreen_playback_keep_screen_on"
        const val FULLSCREEN_PLAYBACK_HIDE_SYSTEM_BARS = "fullscreen_playback_hide_system_bars"
        const val FULLSCREEN_PLAYBACK_AUTO_HIDE_CONTROLS = "fullscreen_playback_auto_hide_controls"
        const val FULLSCREEN_PLAYBACK_AUTO_FOLLOW = "fullscreen_playback_auto_follow"
        const val FULLSCREEN_PLAYBACK_SHOW_WRITERS = "fullscreen_playback_show_writers"
        const val FULLSCREEN_PLAYBACK_DUET_ALIGNMENT = "fullscreen_playback_duet_alignment"
        const val FULLSCREEN_PLAYBACK_TRANSLATION = "fullscreen_playback_translation"
        const val FULLSCREEN_PLAYBACK_ROMANIZATION = "fullscreen_playback_romanization"
        const val FULLSCREEN_PLAYBACK_TEXT_SIZE = "fullscreen_playback_text_size"
        const val FULLSCREEN_PLAYBACK_TEXT_WEIGHT = "fullscreen_playback_text_weight"
        const val FULLSCREEN_PLAYBACK_OLED_THEME_COLOR_MODE = "fullscreen_playback_oled_theme_color_mode"
        const val FULLSCREEN_PLAYBACK_OLED_CUSTOM_COLOR = "fullscreen_playback_oled_custom_color"
        const val FULLSCREEN_PLAYBACK_OLED_SECONDARY_TEXT = "fullscreen_playback_oled_secondary_text"
        const val FULLSCREEN_PLAYBACK_OLED_BRIGHTNESS = "fullscreen_playback_oled_brightness"
        const val FULLSCREEN_PLAYBACK_OLED_ANALOG_CLOCK = "fullscreen_playback_oled_analog_clock"
        const val MEDIA_CONTROL_TOP_MENU_ENABLED = "media_control_top_menu_enabled"
        const val MEDIA_CONTROL_TOP_MENU_ITEMS = "media_control_top_menu_items"
        const val MEDIA_CONTROL_LYRIC_COLOR_ENABLED = "media_control_lyric_color_enabled"
        const val MEDIA_CONTROL_LYRIC_COLOR_SOURCE = "media_control_lyric_color_source"
        const val MEDIA_CONTROL_LYRIC_CUSTOM_COLOR = "media_control_lyric_custom_color"
        const val MEDIA_CONTROL_PROGRESS_COLOR_ENABLED = "media_control_progress_color_enabled"
        const val MEDIA_CONTROL_PROGRESS_COLOR_SOURCE = "media_control_progress_color_source"
        const val MEDIA_CONTROL_PROGRESS_CUSTOM_COLOR = "media_control_progress_custom_color"
        const val FILTER_ONLINE_LYRIC_INFO_LINES = "filter_online_lyric_info_lines"
        const val THEME_FOLLOW_SYSTEM = "theme_follow_system"
        const val THEME_DARK_MODE = "theme_dark_mode"
        const val THEME_PURE_BLACK = "theme_pure_black"
        const val MIUIX_THEME_PURE_BLACK = "theme_miuix_pure_black"
        const val THEME_DYNAMIC_COLOR = "theme_dynamic_color"
        const val THEME_CUSTOM_COLOR = "theme_custom_color"
        const val THEME_CUSTOM_COLOR_GLOBAL_TINT = "theme_custom_color_global_tint"
        const val MIUIX_THEME_COLOR_SOURCE = "miuix_theme_color_source"
        const val MATERIAL_THEME_FOLLOW_SYSTEM = "material_theme_follow_system"
        const val MATERIAL_THEME_DARK_MODE = "material_theme_dark_mode"
        const val MATERIAL_THEME_PURE_BLACK = "material_theme_pure_black"
        const val MATERIAL_THEME_DYNAMIC_COLOR = "material_theme_dynamic_color"
        const val MATERIAL_THEME_COLOR_SOURCE = "material_theme_color_source"
        const val MATERIAL_THEME_CUSTOM_COLOR = "material_theme_custom_color"
        const val MATERIAL_THEME_CUSTOM_COLOR_GLOBAL_TINT = "material_theme_custom_color_global_tint"
        const val MATERIAL_BLUR_RADIUS_DP = "material_blur_radius_dp"
        const val FLOATING_LYRICS_ENABLED = "floating_lyrics_enabled"
        const val FLOATING_TEXT_SIZE_SP = "floating_text_size_sp"
        const val FLOATING_TEXT_WEIGHT = "floating_text_weight"
        const val FLOATING_TEXT_COLOR = "floating_text_color"
        const val FLOATING_FOLLOW_ALBUM_COLOR = "floating_follow_album_color"
        const val FLOATING_SHOW_ALBUM_ART = "floating_show_album_art"
        const val FLOATING_TEXT_STROKE = "floating_text_stroke"
        const val FLOATING_TEXT_BACKGROUND = "floating_text_background"
        const val FLOATING_DISPLAY_MODE = "floating_display_mode"
        const val FLOATING_PRIMARY_TEXT_MODE = "floating_primary_text_mode"
        const val FLOATING_SECONDARY_TEXT_MODES = "floating_secondary_text_modes"
        const val FLOATING_NEIGHBOR_ALIGNMENT = "floating_neighbor_alignment"
        const val FLOATING_WORD_HIGHLIGHT = "floating_word_highlight"
        const val FLOATING_POS_X = "floating_pos_x"
        const val FLOATING_POS_Y = "floating_pos_y"
        const val FULLY_OFFLINE_MODE = "fully_offline_mode"
        const val WHITELIST_PACKAGES_LEGACY = "whitelist_packages"
        const val WHITELIST_JSON = "whitelist_json"
        const val PARSER_RULES_JSON = "parser_rules_json"
        const val PARSER_RULE_TEMPLATE_JSON = "parser_rule_template_json"
        const val IGNORED_UPDATE_VERSION = "ignored_update_version"
        const val AUTO_CHECK_UPDATES = "auto_check_updates"
        const val LAST_UPDATE_CHECK_TIME = "last_update_check_time"
        const val ALLOW_PRERELEASE_UPDATES = "allow_prerelease_updates"
        const val PRERELEASE_CHANNEL = "prerelease_channel"
        const val UPDATE_CHANNEL = "update_channel"
        const val LOCAL_LYRIC_DIRECTORIES_JSON = "local_lyric_directories_json"
        const val LOCAL_LYRIC_CUSTOM_MATCHES_JSON = "local_lyric_custom_matches_json"
        const val LOCAL_LYRIC_EXPORT_DIRECTORY_URI = "local_lyric_export_directory_uri"
        const val LOCAL_LYRIC_EXPORT_MATCH_SYNC_ENABLED = "local_lyric_export_match_sync_enabled"
        const val NEW_PLAYING_APP_ALERT_ENABLED = "new_playing_app_alert_enabled"
        const val NEW_PLAYING_APP_ALERT_IGNORED_PACKAGES = "new_playing_app_alert_ignored_packages"
        const val NEW_PLAYING_APP_ALERT_ALERTED_PACKAGES = "new_playing_app_alert_alerted_packages"
        const val NEW_PLAYING_APP_ALERT_LAST_NOTIFY_TIME = "new_playing_app_alert_last_notify_time"
        const val LASTFM_ENABLED = "lastfm_enabled"
        const val LISTENING_SYNC_ENABLED = "listening_sync_enabled"
        const val LISTENBRAINZ_ENABLED = "listenbrainz_enabled"
        const val LOCAL_LISTENING_PROGRESS_PERCENT = "local_listening_progress_percent"
        const val LOCAL_LISTENING_ENABLED = "local_listening_enabled"
        const val LOCAL_LISTENING_AUTO_NORMALIZE = "local_listening_auto_normalize"
        const val LOCAL_LISTENING_SPLIT_ARTISTS = "local_listening_split_artists"
        const val LOCAL_LISTENING_USERNAME = "local_listening_username"
        const val LOCAL_LISTENING_AVATAR_REV = "local_listening_avatar_rev"
        const val LOCAL_LISTENING_MERGE_SUMMARY_FP = "local_listening_merge_summary_fp"
        const val LOCAL_LISTENING_MERGE_SUGGESTION_COUNT = "local_listening_merge_suggestion_count"
        const val APPLE_MUSIC_STOREFRONT = "apple_music_storefront"
        const val APPLE_MUSIC_LANGUAGE = "apple_music_language"
        const val NOTIFICATION_LOCK_SCREEN_HIDDEN = "notification_lock_screen_hidden"
    }

    object Defaults {
        const val LOCAL_LISTENING_PROGRESS_PERCENT = 50
        const val NOTIFICATION_ACTIONS_STYLE = "disabled"
        const val NOTIFICATION_CLICK_STYLE = "default"
        const val LIVE_UPDATE_SHOW_PROGRESS_BAR = true
        const val DYNAMIC_ICON_STYLE = "disabled"
        const val SUPER_ISLAND_SHARE_FORMAT = "format_1"
        const val SUPER_ISLAND_MEDIA_BUTTON_LAYOUT = "two_button"
        const val SUPER_ISLAND_NOTIFICATION_STYLE = "standard"
        const val SUPER_ISLAND_DUAL_LINE_MODE = "translation"
        const val SUPER_ISLAND_SHOW_PROGRESS_BAR = true
        const val SUPER_ISLAND_SECONDARY_TEXT_MODES = "next_lyric"
        const val SUPER_ISLAND_TEMPLATE2_PIC_SOURCE = "album_art"
        const val SUPER_ISLAND_LYRIC_MODE = "standard"
        const val SUPER_ISLAND_STANDARD_SHOW_LEFT_COVER = true
        const val MATERIAL_BLUR_RADIUS_DP = 20f
    }

    fun of(context: Context): SharedPreferences =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun miuixNavigationBarStyle(prefs: SharedPreferences): MiuixNavigationBarStyle {
        val storedStyle = prefs.stringOrNull(Keys.MIUIX_NAVIGATION_BAR_STYLE)
        val style = when {
            storedStyle != null -> MiuixNavigationBarStyle.fromPreference(storedStyle)
            prefs.booleanOrDefault(Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED) -> MiuixNavigationBarStyle.FLOATING
            else -> MiuixNavigationBarStyle.NORMAL
        }
        if (prefs.contains(Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED)) {
            setMiuixNavigationBarStyle(prefs, style)
        }
        return style
    }

    fun setMiuixNavigationBarStyle(
        prefs: SharedPreferences,
        style: MiuixNavigationBarStyle
    ) {
        prefs.edit {
            putString(Keys.MIUIX_NAVIGATION_BAR_STYLE, style.preferenceValue)
            remove(Keys.MIUIX_FLOATING_BOTTOM_BAR_ENABLED)
        }
    }

    fun miuixMaterialStyle(prefs: SharedPreferences): MiuixMaterialStyle =
        MiuixMaterialStyle.fromPreference(prefs.stringOrNull(Keys.MIUIX_MATERIAL_STYLE))

    fun setMiuixMaterialStyle(
        prefs: SharedPreferences,
        style: MiuixMaterialStyle
    ) {
        prefs.edit {
            putString(Keys.MIUIX_MATERIAL_STYLE, style.preferenceValue)
        }
    }

    fun notificationActionsStyle(prefs: SharedPreferences): String =
        prefs.getString(Keys.NOTIFICATION_ACTIONS_STYLE, Defaults.NOTIFICATION_ACTIONS_STYLE)
            ?: Defaults.NOTIFICATION_ACTIONS_STYLE

    fun notificationClickStyle(prefs: SharedPreferences): String =
        prefs.getString(Keys.NOTIFICATION_CLICK_STYLE, Defaults.NOTIFICATION_CLICK_STYLE)
            ?: Defaults.NOTIFICATION_CLICK_STYLE

    fun isLiveUpdateShowProgressBar(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LIVE_UPDATE_SHOW_PROGRESS_BAR, Defaults.LIVE_UPDATE_SHOW_PROGRESS_BAR)

    fun isProgressBarColorEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.PROGRESS_BAR_COLOR_ENABLED, false)

    fun dynamicIconStyle(prefs: SharedPreferences): String =
        prefs.getString(Keys.DYNAMIC_ICON_STYLE, Defaults.DYNAMIC_ICON_STYLE)
            ?: Defaults.DYNAMIC_ICON_STYLE

    fun isLyricScrollingDisabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.DISABLE_LYRIC_SCROLLING, false)

    fun isSuperIslandTextColorEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_TEXT_COLOR_ENABLED, false)

    fun isSuperIslandShareEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_SHARE_ENABLED, true)

    fun superIslandShareFormat(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_SHARE_FORMAT, Defaults.SUPER_ISLAND_SHARE_FORMAT)
            ?: Defaults.SUPER_ISLAND_SHARE_FORMAT

    fun superIslandMediaButtonLayout(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_MEDIA_BUTTON_LAYOUT, Defaults.SUPER_ISLAND_MEDIA_BUTTON_LAYOUT)
            ?: Defaults.SUPER_ISLAND_MEDIA_BUTTON_LAYOUT

    fun superIslandNotificationStyle(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_NOTIFICATION_STYLE, Defaults.SUPER_ISLAND_NOTIFICATION_STYLE)
            ?: Defaults.SUPER_ISLAND_NOTIFICATION_STYLE

    fun superIslandDualLineMode(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_DUAL_LINE_MODE, Defaults.SUPER_ISLAND_DUAL_LINE_MODE)
            ?: Defaults.SUPER_ISLAND_DUAL_LINE_MODE

    fun isSuperIslandShowProgressBar(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_SHOW_PROGRESS_BAR, Defaults.SUPER_ISLAND_SHOW_PROGRESS_BAR)

    /**
     * Standard styles followed the expanded progress preference; advanced styles always
     * showed the small-island ring. Preserve that appearance once, then keep settings independent.
     */
    fun isSuperIslandSmallIslandProgressBarEnabled(prefs: SharedPreferences): Boolean {
        if (prefs.contains(Keys.SUPER_ISLAND_SMALL_ISLAND_SHOW_PROGRESS_BAR)) {
            return prefs.getBoolean(Keys.SUPER_ISLAND_SMALL_ISLAND_SHOW_PROGRESS_BAR, true)
        }
        val legacyValue = when (superIslandNotificationStyle(prefs)) {
            LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED,
            LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL -> true
            else -> isSuperIslandShowProgressBar(prefs)
        }
        prefs.edit { putBoolean(Keys.SUPER_ISLAND_SMALL_ISLAND_SHOW_PROGRESS_BAR, legacyValue) }
        return legacyValue
    }

    fun isSuperIslandCollapsedRightProgressRingEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_COLLAPSED_RIGHT_PROGRESS_RING, false)

    fun superIslandSecondaryTextModes(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_SECONDARY_TEXT_MODES, Defaults.SUPER_ISLAND_SECONDARY_TEXT_MODES)
            ?: Defaults.SUPER_ISLAND_SECONDARY_TEXT_MODES

    fun superIslandTemplate2PicSource(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_TEMPLATE2_PIC_SOURCE, Defaults.SUPER_ISLAND_TEMPLATE2_PIC_SOURCE)
            ?: Defaults.SUPER_ISLAND_TEMPLATE2_PIC_SOURCE

    fun superIslandTemplate2CustomPicUri(prefs: SharedPreferences): String? =
        prefs.getString(Keys.SUPER_ISLAND_TEMPLATE2_CUSTOM_PIC_URI, null)

    fun superIslandLyricMode(prefs: SharedPreferences): String =
        prefs.getString(Keys.SUPER_ISLAND_LYRIC_MODE, Defaults.SUPER_ISLAND_LYRIC_MODE)
            ?: Defaults.SUPER_ISLAND_LYRIC_MODE

    fun isSuperIslandFullLyricLeftCoverEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_FULL_LYRIC_SHOW_LEFT_COVER, true)

    fun isSuperIslandStandardShowLeftCoverEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.SUPER_ISLAND_STANDARD_SHOW_LEFT_COVER, Defaults.SUPER_ISLAND_STANDARD_SHOW_LEFT_COVER)

    fun isDevModeEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.DEV_MODE_ENABLED, false)

    fun isOfflineModeEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.FULLY_OFFLINE_MODE, false)

    fun isLastFmEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LASTFM_ENABLED, false)

    fun isListeningSyncEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LISTENING_SYNC_ENABLED, isLastFmEnabled(prefs))

    fun isListenBrainzEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LISTENBRAINZ_ENABLED, false)

    internal fun localListeningProgressPercent(prefs: SharedPreferences): Int = try {
        prefs.getInt(Keys.LOCAL_LISTENING_PROGRESS_PERCENT, Defaults.LOCAL_LISTENING_PROGRESS_PERCENT)
            .takeIf { it in 1..99 } ?: Defaults.LOCAL_LISTENING_PROGRESS_PERCENT
    } catch (_: ClassCastException) {
        Defaults.LOCAL_LISTENING_PROGRESS_PERCENT
    }

    fun localListening(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(LOCAL_LISTENING_NAME, Context.MODE_PRIVATE)

    fun isLocalListeningEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LOCAL_LISTENING_ENABLED, false)

    fun isLocalListeningAutoNormalizeEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LOCAL_LISTENING_AUTO_NORMALIZE, true)

    fun isLocalListeningSplitArtistsEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.LOCAL_LISTENING_SPLIT_ARTISTS, true)

    fun localListeningUserName(prefs: SharedPreferences): String? =
        com.example.islandlyrics.integration.scrobble.normalizeLocalProfileName(
            prefs.getString(Keys.LOCAL_LISTENING_USERNAME, null)
        )

    fun localListeningAvatarRevision(prefs: SharedPreferences): Long =
        prefs.getLong(Keys.LOCAL_LISTENING_AVATAR_REV, 0L)

    fun cachedLocalMergeSuggestionCount(prefs: SharedPreferences, fingerprint: String): Int? =
        prefs.getString(Keys.LOCAL_LISTENING_MERGE_SUMMARY_FP, null)?.takeIf { it == fingerprint }?.let {
            prefs.getInt(Keys.LOCAL_LISTENING_MERGE_SUGGESTION_COUNT, -1).takeIf { count -> count >= 0 }
        }

    fun saveCachedLocalMergeSuggestionCount(
        prefs: SharedPreferences,
        fingerprint: String,
        suggestionCount: Int,
    ) {
        prefs.edit {
            putString(Keys.LOCAL_LISTENING_MERGE_SUMMARY_FP, fingerprint)
            putInt(Keys.LOCAL_LISTENING_MERGE_SUGGESTION_COUNT, suggestionCount.coerceAtLeast(0))
        }
    }

    fun setListeningSyncTarget(prefs: SharedPreferences, key: String, enabled: Boolean) {
        prefs.edit()
            .putBoolean(Keys.LISTENING_SYNC_ENABLED, isListeningSyncEnabled(prefs))
            .putBoolean(key, enabled)
            .apply()
    }

    fun appleMusicStorefront(prefs: SharedPreferences): String =
        prefs.getString(Keys.APPLE_MUSIC_STOREFRONT, "cn") ?: "cn"

    fun appleMusicLanguage(prefs: SharedPreferences): String =
        prefs.getString(Keys.APPLE_MUSIC_LANGUAGE, "zh-Hans") ?: "zh-Hans"

    fun isLockScreenNotificationHidden(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.NOTIFICATION_LOCK_SCREEN_HIDDEN, false)

    fun materialBlurRadiusDp(prefs: SharedPreferences): Float =
        prefs.getFloat(Keys.MATERIAL_BLUR_RADIUS_DP, Defaults.MATERIAL_BLUR_RADIUS_DP)
            .coerceIn(0f, 64f)

    fun isOnlineLyricInfoFilterEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.FILTER_ONLINE_LYRIC_INFO_LINES, true)

    fun isFullscreenPlaybackShowWritersEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.FULLSCREEN_PLAYBACK_SHOW_WRITERS, true)

    fun isFullscreenPlaybackDuetAlignmentEnabled(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(Keys.FULLSCREEN_PLAYBACK_DUET_ALIGNMENT, true)
}

