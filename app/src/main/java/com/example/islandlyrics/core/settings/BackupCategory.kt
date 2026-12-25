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
import androidx.core.content.edit
import com.example.islandlyrics.rules.ParserRuleHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * Defines all backup-able data categories with their key patterns.
 * Every coarse category has sub-groups for fine-grained selection.
 *
 * Display labels are resolved at the UI layer via string resources keyed by "backup_cat_<id>".
 */
object BackupCategories {

    data class Category(
        val id: String,
        /** Exact keys or key prefixes to match. Trailing "*" means prefix match. */
        val keyPatterns: List<String>,
        /** Sub-groups for fine-grained selection. */
        val subGroups: List<SubGroup>
    )

    data class SubGroup(
        val id: String,
        val keyPatterns: List<String>,
        /** Optional display label override for dynamic sub-groups (e.g. parser rules per-app). */
        val labelOverride: String? = null,
        val itemCount: Long? = null,
        val requiresUpgrade: Boolean = false,
    )

    /** All keys excluded from backup/restore (applied after category matching). */
    val EXCLUDED_KEYS = setOf("is_setup_complete", AppPreferences.Keys.LOCAL_LISTENING_ENABLED)

    internal const val LISTENING_CATEGORY_ID = "local_listening"
    internal const val LISTENING_HISTORY_LEAF_ID = "local_listening_history"
    internal const val LISTENING_COVERS_LEAF_ID = "local_listening_covers"
    internal val LISTENING_LEAVES = setOf(LISTENING_HISTORY_LEAF_ID, LISTENING_COVERS_LEAF_ID)
    internal val LOCAL_LISTENING = Category(LISTENING_CATEGORY_ID, emptyList(), listOf(
        SubGroup(LISTENING_HISTORY_LEAF_ID, emptyList()),
        SubGroup(LISTENING_COVERS_LEAF_ID, emptyList()),
    ))

    internal const val FLOATING_LYRICS_LEAF_ID = "notif_floating"
    internal const val LAB_LEAF_ID = "advanced_lab"
    internal const val PARSER_TEMPLATE_LEAF_ID = "parser_template"
    // New exports group these settings with floating lyrics. The original keys still match flat backups.
    internal val FLOATING_LYRICS_LAB_KEYS = setOf(
        LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED,
        LabFeatureManager.KEY_FLOATING_WORD_HIGH_FPS_ENABLED
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 1. 胶囊 (Capsule / Super Island)
    // ═══════════════════════════════════════════════════════════════════════

    val CAPSULE = Category(
        id = "capsule",
        keyPatterns = listOf("capsule_render_mode", "super_island_*"),
        subGroups = listOf(
            SubGroup("capsule_style", listOf(
                "super_island_notification_style", "super_island_dual_line_mode", "super_island_lyric_mode",
                "super_island_enabled", "capsule_render_mode",
                // Keep forced scrolling state and its original value together,
                // including when only the capsule style sub-group is selected.
                "super_island_lyric_mode_forced_disable_scrolling",
                "disable_lyric_scrolling_before_super_island_lyric_mode",
                "full_super_island_forced_disable_scrolling",
                "disable_lyric_scrolling_before_full_super_island"
            )),
            SubGroup("capsule_layout", listOf(
                "super_island_full_lyric_show_left_cover",
                "super_island_media_button_layout",
                "super_island_show_progress_bar",
                "super_island_small_island_show_progress_bar",
                "super_island_collapsed_right_progress_ring",
                "super_island_template18_text_modes",
                "super_island_template18_button_action",
                "super_island_text_limit_*",
                "live_update_text_limit_chars"
            )),
            SubGroup("capsule_color_share", listOf(
                "super_island_text_color_enabled",
                "super_island_color_source",
                "super_island_custom_color",
                "super_island_smart_min_contrast",
                "super_island_smart_white_ratio",
                "super_island_share_enabled",
                "super_island_share_format"
            ))
        )
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 2. 通知 (Notifications)
    // ═══════════════════════════════════════════════════════════════════════

    val NOTIFICATIONS = Category(
        id = "notifications",
        keyPatterns = listOf(
            "notification_*", "dynamic_icon_*", "floating_*",
            "progress_bar_color_enabled", "oneui_capsule_color_mode",
            AppPreferences.Keys.LIVE_UPDATE_SHOW_PROGRESS_BAR,
            AppPreferences.Keys.NEW_PLAYING_APP_ALERT_ENABLED,
            AppPreferences.Keys.NEW_PLAYING_APP_ALERT_IGNORED_PACKAGES
        ),
        subGroups = listOf(
            SubGroup("notif_behavior", listOf(
                "notification_actions_style", "notification_click_style",
                "notification_dismiss_delay"
            )),
            SubGroup("notif_dynamic_icon", listOf(
                "dynamic_icon_enabled", "dynamic_icon_style"
            )),
            SubGroup(FLOATING_LYRICS_LEAF_ID, listOf("floating_*")),
            SubGroup("notif_appearance", listOf(
                "progress_bar_color_enabled", "oneui_capsule_color_mode",
                AppPreferences.Keys.LIVE_UPDATE_SHOW_PROGRESS_BAR
            )),
            SubGroup("notif_alert", listOf(
                AppPreferences.Keys.NEW_PLAYING_APP_ALERT_ENABLED,
                AppPreferences.Keys.NEW_PLAYING_APP_ALERT_IGNORED_PACKAGES
            ))
        )
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 3. 应用外观 (Appearance)
    // ═══════════════════════════════════════════════════════════════════════

    val APPEARANCE = Category(
        id = "appearance",
        keyPatterns = listOf(
            "theme_*", "card_blur_enabled", "ui_use_miuix",
            AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE,
            AppPreferences.Keys.MIUIX_MATERIAL_STYLE,
            "home_lyric_preview_display_modes", "home_lyric_preview_secondary_modes",
            "home_lyric_color_*", "home_lyric_custom_color",
            "home_progress_color_*", "home_progress_custom_color",
            "fullscreen_playback_*",
            "media_control_*",
            AppPreferences.Keys.MIUIX_THEME_COLOR_SOURCE, "material_theme_*",
            AppPreferences.Keys.MATERIAL_BLUR_RADIUS_DP
        ),
        subGroups = listOf(
            SubGroup("appearance_theme", listOf(
                "theme_*",
                AppPreferences.Keys.MIUIX_THEME_COLOR_SOURCE, "material_theme_*"
            )),
            SubGroup("appearance_blur", listOf(
                "card_blur_enabled",
                AppPreferences.Keys.MIUIX_MATERIAL_STYLE,
                AppPreferences.Keys.MATERIAL_BLUR_RADIUS_DP
            )),
            SubGroup("appearance_ui_style", listOf(
                "ui_use_miuix",
                AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE,
                "home_lyric_preview_display_modes",
                "home_lyric_preview_secondary_modes",
                "home_lyric_color_*",
                "home_lyric_custom_color",
                "home_progress_color_*",
                "home_progress_custom_color",
                "fullscreen_playback_*",
                "media_control_*"
            ))
        )
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 4. 通用设置 (General)
    // ═══════════════════════════════════════════════════════════════════════

    val GENERAL = Category(
        id = "general",
        keyPatterns = listOf(
            "language_code", "recommend_media_app",
            "hide_recents_enabled", "launcher_alias_hidden", "predictive_back_enabled", "predictive_back_animation_mode",
            "predictive_back_animation_style",
            "service_enabled",
            "lyric_text_display_mode", "disable_lyric_scrolling",
            AppPreferences.Keys.FILTER_ONLINE_LYRIC_INFO_LINES,
            AppPreferences.Keys.LASTFM_ENABLED,
            AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT,
            AppPreferences.Keys.LISTENING_SYNC_ENABLED,
            AppPreferences.Keys.LISTENBRAINZ_ENABLED,
            AppPreferences.Keys.APPLE_MUSIC_STOREFRONT,
            AppPreferences.Keys.APPLE_MUSIC_LANGUAGE
        ),
        subGroups = listOf(
            SubGroup("general_language", listOf("language_code")),
            SubGroup("general_behavior", listOf(
                "recommend_media_app", "hide_recents_enabled", "launcher_alias_hidden",
                "predictive_back_enabled", "predictive_back_animation_mode",
                "predictive_back_animation_style", "service_enabled"
            )),
            SubGroup("general_lyric_display", listOf(
                "lyric_text_display_mode", "disable_lyric_scrolling",
                AppPreferences.Keys.FILTER_ONLINE_LYRIC_INFO_LINES
            )),
            SubGroup("general_lastfm", listOf(
                AppPreferences.Keys.LASTFM_ENABLED,
                AppPreferences.Keys.LOCAL_LISTENING_PROGRESS_PERCENT,
                AppPreferences.Keys.LISTENING_SYNC_ENABLED,
                AppPreferences.Keys.LISTENBRAINZ_ENABLED
            )),
            SubGroup("general_apple_music", listOf(
                AppPreferences.Keys.APPLE_MUSIC_STOREFRONT,
                AppPreferences.Keys.APPLE_MUSIC_LANGUAGE
            ))
        )
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 5. 解析规则 (Parser Rules)
    // ═══════════════════════════════════════════════════════════════════════

    val PARSER_RULES = Category(
        id = "parser_rules",
        keyPatterns = listOf("parser_rules_json", "parser_rule_template_json"),
        subGroups = listOf(
            SubGroup("parser_all", listOf("parser_rules_json")),
            SubGroup(PARSER_TEMPLATE_LEAF_ID, listOf("parser_rule_template_json")),
        )
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 6. 歌词缓存 (Lyric Cache)
    // ═══════════════════════════════════════════════════════════════════════

    /**
     * Lyric cache is not stored in SharedPreferences — it lives in cache_store/ on disk.
     * Flat category: selecting it signals the export/import engine to include lyric_cache/
     * in the ZIP archive.
     */
    val LYRIC_CACHE = Category(
        id = "lyric_cache",
        keyPatterns = emptyList(),
        subGroups = emptyList()
    )

    // ═══════════════════════════════════════════════════════════════════════
    // 7. 高级功能 (Advanced)
    // ═══════════════════════════════════════════════════════════════════════

    val ADVANCED = Category(
        id = "advanced",
        keyPatterns = listOf(
            "lab_*", "fully_offline_mode",
            "dev_mode_enabled", "log_record_level",
            AppPreferences.Keys.WHITELIST_JSON,
            AppPreferences.Keys.LOCAL_LYRIC_DIRECTORIES_JSON,
            AppPreferences.Keys.LOCAL_LYRIC_CUSTOM_MATCHES_JSON,
            AppPreferences.Keys.LOCAL_LYRIC_EXPORT_DIRECTORY_URI,
            AppPreferences.Keys.LOCAL_LYRIC_EXPORT_MATCH_SYNC_ENABLED,
            AppPreferences.Keys.AUTO_CHECK_UPDATES,
            AppPreferences.Keys.ALLOW_PRERELEASE_UPDATES,
            AppPreferences.Keys.PRERELEASE_CHANNEL,
            AppPreferences.Keys.UPDATE_CHANNEL,
            AppPreferences.Keys.XMSF_NETWORK_MODE,
            AppPreferences.Keys.XMSF_NETWORK_LEGACY,
            AppPreferences.Keys.XMSF_NETWORK_CUSTOM_DURATION_MS
        ),
        subGroups = listOf(
            SubGroup(LAB_LEAF_ID, listOf("lab_*")),
            SubGroup("advanced_offline", listOf("fully_offline_mode")),
            SubGroup("advanced_dev", listOf("dev_mode_enabled", "log_record_level")),
            SubGroup("advanced_lyric_dir", listOf(
                AppPreferences.Keys.WHITELIST_JSON,
                AppPreferences.Keys.LOCAL_LYRIC_DIRECTORIES_JSON,
                AppPreferences.Keys.LOCAL_LYRIC_CUSTOM_MATCHES_JSON,
                AppPreferences.Keys.LOCAL_LYRIC_EXPORT_DIRECTORY_URI,
                AppPreferences.Keys.LOCAL_LYRIC_EXPORT_MATCH_SYNC_ENABLED
            )),
            SubGroup("advanced_updates", listOf(
                AppPreferences.Keys.AUTO_CHECK_UPDATES,
                AppPreferences.Keys.ALLOW_PRERELEASE_UPDATES,
                AppPreferences.Keys.PRERELEASE_CHANNEL,
                AppPreferences.Keys.UPDATE_CHANNEL
            )),
            SubGroup("advanced_xmsf", listOf(
                AppPreferences.Keys.XMSF_NETWORK_MODE,
                AppPreferences.Keys.XMSF_NETWORK_LEGACY,
                AppPreferences.Keys.XMSF_NETWORK_CUSTOM_DURATION_MS
            ))
        )
    )

    // ── Flat list ──────────────────────────────────────────────────────

    val ALL_CATEGORIES: List<Category> = listOf(
        CAPSULE, NOTIFICATIONS, APPEARANCE, GENERAL, PARSER_RULES, LYRIC_CACHE, ADVANCED
    )

    // ── Key → Category lookup ──────────────────────────────────────────

    private val keyToCategory: Map<String, Category> by lazy {
        val map = mutableMapOf<String, Category>()
        for (cat in ALL_CATEGORIES) {
            for (pattern in cat.keyPatterns) {
                map[pattern] = cat
            }
            for (sub in cat.subGroups) {
                for (pattern in sub.keyPatterns) {
                    map[pattern] = cat
                }
            }
        }
        map
    }

    fun categoryForKey(key: String): Category? {
        if (key in FLOATING_LYRICS_LAB_KEYS) return NOTIFICATIONS
        return keyToCategory.entries.firstOrNull { (pattern, _) ->
            matchesPattern(key, pattern)
        }?.value
    }

    /** Check whether [key] matches [pattern] (exact or prefix with "*"). */
    fun matchesPattern(key: String, pattern: String): Boolean {
        return if (pattern.endsWith("*")) {
            key.startsWith(pattern.removeSuffix("*"))
        } else {
            key == pattern
        }
    }

    /**
     * Collect patterns from a mix of category IDs and subGroup IDs.
     * - Category IDs: include all patterns (category + all sub-groups).
     * - SubGroup IDs: include only that sub-group's patterns.
     * - Special handling for dynamic parser IDs (parser_com_xxx).
     */
    fun patternsForLeafIds(leafIds: Set<String>): List<String> {
        val result = mutableListOf<String>()
        for (cat in ALL_CATEGORIES) {
            if (cat == PARSER_RULES) {
                if (hasParserRuleSelection(leafIds)) result.add(PREF_PARSER_RULES)
                if (PARSER_TEMPLATE_LEAF_ID in leafIds) result.add(PREF_PARSER_RULE_TEMPLATE)
                continue
            }
            if (cat.subGroups.isNotEmpty()) {
                val selectedSubs = cat.subGroups.filter { it.id in leafIds }
                if (selectedSubs.size == cat.subGroups.size) {
                    result.addAll(cat.keyPatterns)
                }
                for (sub in selectedSubs) {
                    result.addAll(sub.keyPatterns)
                }
            } else if (cat.id in leafIds) {
                result.addAll(cat.keyPatterns)
            }
        }
        return result
    }

    /** Collect all keys from SharedPreferences that belong to the given leaf IDs. */
    fun collectKeysForLeafIds(
        allPrefKeys: Set<String>,
        leafIds: Set<String>
    ): Set<String> {
        val patterns = patternsForLeafIds(leafIds)
        return allPrefKeys.filter { key ->
            if (key in EXCLUDED_KEYS) return@filter false
            if (key in FLOATING_LYRICS_LAB_KEYS) {
                return@filter FLOATING_LYRICS_LEAF_ID in leafIds
            }
            patterns.any { pattern -> matchesPattern(key, pattern) }
        }.toSet()
    }

    /**
     * For import preview: parse a flat v1 or structured v2 JSON and return
     * which category IDs are present along with their key counts.
     */
    fun detectCategoriesFromJson(prefsJson: org.json.JSONObject): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val keys = mutableListOf<String>()
        val iterator = prefsJson.keys()
        while (iterator.hasNext()) keys.add(iterator.next())

        for (cat in ALL_CATEGORIES) {
            val count = keys.count { key ->
                if (key in EXCLUDED_KEYS) return@count false
                cat.keyPatterns.any { p -> matchesPattern(key, p) } ||
                    cat.subGroups.any { sg -> sg.keyPatterns.any { p -> matchesPattern(key, p) } }
            }
            if (count > 0) result[cat.id] = count
        }
        return result
    }

    // ── Dynamic parser rule sub-groups ─────────────────────────────────

    private const val PREF_PARSER_RULES = AppPreferences.Keys.PARSER_RULES_JSON
    private const val PREF_PARSER_RULE_TEMPLATE = AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON
    private const val PARSER_SUBGROUP_PREFIX = "parser_pkg_"

    /**
     * Read current parser rules from SharedPreferences and return one SubGroup per app.
     * SubGroup IDs use an escaped package name so dots and underscores remain reversible.
     * Each subGroup's keyPatterns contains only ["parser_rules_json"] — filtering happens
     * at the JSON value level in [SettingsBackupManager].
     */
    fun parserAppSubGroups(context: Context): List<SubGroup> {
        val prefs = AppPreferences.of(context)
        return parserAppSubGroupsFromJson(
            prefs.getString(PREF_PARSER_RULES, null),
            prefs.contains(PREF_PARSER_RULE_TEMPLATE),
        )
    }

    /**
     * Parse parser rules from a JSON string and return one SubGroup per app.
     * Used for import preview to show apps in the backup file, not just device apps.
     */
    fun parserAppSubGroupsFromJson(jsonString: String?, hasTemplate: Boolean): List<SubGroup> {
        val players = runCatching {
            val array = JSONArray(jsonString ?: "[]")
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                val pkg = obj.optString("pkg", "")
                if (pkg.isBlank()) return@mapNotNull null
                val name = if (obj.has("name") && !obj.isNull("name")) obj.getString("name") else pkg
                SubGroup(parserSubGroupId(pkg), listOf(PREF_PARSER_RULES), labelOverride = name)
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
        return buildList {
            addAll(players)
            if (players.isEmpty() && !hasTemplate) add(SubGroup("parser_all", listOf(PREF_PARSER_RULES)))
            if (hasTemplate) add(SubGroup(PARSER_TEMPLATE_LEAF_ID, listOf(PREF_PARSER_RULE_TEMPLATE)))
        }
    }

    /**
     * Filter a parser_rules_json string to only include rules for the given leaf IDs.
     * Leaf IDs are generated by [parserSubGroupId]. Legacy IDs are still accepted.
     */
    fun filterParserRulesJson(json: String, selectedLeafIds: Set<String>): String {
        val selectedPkgs = selectedParserPackages(selectedLeafIds)
        if (selectedPkgs.isEmpty()) return if ("parser_all" in selectedLeafIds) json else "[]"
        return try {
            val array = JSONArray(json)
            val filtered = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("pkg") in selectedPkgs) {
                    filtered.put(obj)
                }
            }
            filtered.toString()
        } catch (_: Exception) {
            "[]"
        }
    }

    internal fun parserSubGroupId(packageName: String): String {
        val escaped = packageName
            .replace("_", "_u")
            .replace(".", "_d")
        return PARSER_SUBGROUP_PREFIX + escaped
    }

    internal fun packageNameFromParserSubGroupId(id: String): String? {
        if (id.startsWith(PARSER_SUBGROUP_PREFIX)) {
            val encoded = id.removePrefix(PARSER_SUBGROUP_PREFIX)
            val decoded = StringBuilder(encoded.length)
            var index = 0
            while (index < encoded.length) {
                val character = encoded[index]
                if (character != '_') {
                    decoded.append(character)
                    index++
                    continue
                }
                if (index + 1 >= encoded.length) return null
                when (encoded[index + 1]) {
                    'd' -> decoded.append('.')
                    'u' -> decoded.append('_')
                    else -> return null
                }
                index += 2
            }
            return decoded.toString().takeIf { it.isNotBlank() }
        }

        // IDs created before the escaped format used dots replaced by underscores.
        return id.removePrefix("parser_")
            .replace('_', '.')
            .takeIf { it.isNotBlank() }
    }

    internal fun selectedParserPackages(selectedLeafIds: Set<String>): Set<String> {
        return selectedLeafIds
            .filter { it.startsWith("parser_") && it !in setOf("parser_all", "parser_rules", PARSER_TEMPLATE_LEAF_ID) }
            .mapNotNull(::packageNameFromParserSubGroupId)
            .toSet()
    }

    internal fun hasParserRuleSelection(leafIds: Set<String>): Boolean =
        "parser_all" in leafIds || selectedParserPackages(leafIds).isNotEmpty()

    /**
     * Merge imported parser rules JSON into the existing one.
     * Imported apps replace existing ones with the same package name.
     */
    fun mergeParserRulesJson(
        context: Context,
        importedJson: String,
        keepExistingPkgs: Set<String> = emptySet(),
    ) = synchronized(ParserRuleHelper) {
        val prefs = AppPreferences.of(context)
        try {
            val existing = prefs.getString(PREF_PARSER_RULES, null)?.let(::JSONArray)
                ?: ParserRuleHelper.builtInRulesJson()
            val imported = JSONArray(importedJson)
            val byPkg = mutableMapOf<String, Int>() // pkg → index in existing
            for (i in 0 until existing.length()) {
                val obj = existing.getJSONObject(i)
                val pkg = obj.optString("pkg", "")
                if (pkg.isNotEmpty()) {
                    byPkg[pkg] = i
                }
            }
            for (i in 0 until imported.length()) {
                val obj = imported.getJSONObject(i)
                val pkg = obj.optString("pkg", "")
                if (pkg.isEmpty() || pkg in keepExistingPkgs) continue
                val idx = byPkg[pkg]
                if (idx != null) {
                    preserveLocalListeningPermission(obj, existing.getJSONObject(idx))
                    existing.put(idx, obj)
                } else {
                    byPkg[pkg] = existing.length()
                    existing.put(obj)
                }
            }
            prefs.edit { putString(PREF_PARSER_RULES, existing.toString()) }
            ParserRuleHelper.invalidateCache()
        } catch (e: Exception) {
            android.util.Log.e("BackupCategories", "Failed to merge parser rules", e)
        }
    }
}

internal fun preserveLocalListeningPermission(incoming: JSONObject, previous: JSONObject?) {
    if (incoming.opt("useLocalListening") is Boolean) return
    incoming.remove("useLocalListening")
    val previousPermission = previous?.opt("useLocalListening") as? Boolean
    if (previousPermission != null) incoming.put("useLocalListening", previousPermission)
}
