package com.auth.thekami.ui.settings

import android.content.Context
import com.auth.thekami.R
import com.auth.thekami.settings.LockMethod

private data class PreferenceTarget(val id: String, val label: Int, val page: SettingsPage, val keywords: String)
private val preferenceTargets = listOf(
    PreferenceTarget("lock", R.string.setting_method, SettingsPage.SECURITY, "app lock biometric fingerprint face password device credential pin"),
    PreferenceTarget("password", R.string.setting_password, SettingsPage.SECURITY, "update password"),
    PreferenceTarget("pin", R.string.change_pin, SettingsPage.SECURITY, "update pin"),
    PreferenceTarget("pinBio", R.string.pin_bio, SettingsPage.SECURITY, "pin biometric fingerprint face unlock"),
    PreferenceTarget("relock", R.string.setting_duration, SettingsPage.SECURITY, "auto lock automatic timeout background immediate seconds"),
    PreferenceTarget("capture", R.string.setting_capture, SettingsPage.SECURITY, "screen capture privacy screenshots"),
    PreferenceTarget("recents", R.string.setting_recents, SettingsPage.SECURITY, "background recent apps screenshot privacy"),
    PreferenceTarget("theme", R.string.setting_theme, SettingsPage.APPEARANCE, "device dark light system appearance colour"),
    PreferenceTarget("trashButton", R.string.show_trash_button, SettingsPage.GENERAL, "home floating trash shortcut"),
    PreferenceTarget("help", R.string.support_group, SettingsPage.HELP, "offline help guide how to use KamiAuth blog troubleshooting instructions report bug suggest feature donate donation supportkori support thekami development contribute"),
    PreferenceTarget("faq", R.string.faq_title, SettingsPage.FAQ, "help support code not working"),
    PreferenceTarget("updates", R.string.app_updates, SettingsPage.UPDATES, "automatic checks release github play store version"),
    PreferenceTarget("touch", R.string.touch_feedback, SettingsPage.GENERAL, "scroll haptic vibration add"),
    PreferenceTarget("focus", R.string.focus_search, SettingsPage.GENERAL, "keyboard start search"),
    PreferenceTarget("minimize", R.string.minimize_copy, SettingsPage.GENERAL, "background clipboard"),
    PreferenceTarget("dynamic", R.string.setting_dynamic, SettingsPage.APPEARANCE, "dynamic color material you wallpaper colours"),
    PreferenceTarget("identity", R.string.setting_identity, SettingsPage.APPEARANCE, "issuer logo name"),
    PreferenceTarget("packs", R.string.icon_packs, SettingsPage.APPEARANCE, "aegis zip logo import remove"),
    PreferenceTarget("density", R.string.setting_density, SettingsPage.APPEARANCE, "density compact comfortable spacious"),
    PreferenceTarget("current", R.string.setting_current, SettingsPage.GENERAL, "visibility hide code privacy"),
    PreferenceTarget("next", R.string.setting_next, SettingsPage.GENERAL, "visibility preview hide code privacy"),
    PreferenceTarget("sort", R.string.setting_sort, SettingsPage.GENERAL, "issuer service frequently recently used newest oldest custom order A-Z Z-A account name"),
    PreferenceTarget("reorder", R.string.reorder_accounts, SettingsPage.GENERAL, "manual custom order drag cards rearrange move sort"),
    PreferenceTarget("username", R.string.setting_username, SettingsPage.GENERAL, "username account identifier email"),
    PreferenceTarget("haptics", R.string.setting_haptics, SettingsPage.GENERAL, "haptic feedback vibration clipboard touch"),
    PreferenceTarget("shortcuts", R.string.setting_shortcuts, SettingsPage.SHORTCUTS, "general tiles scan add")
)

internal data class SearchEntry(
    val id: String, val title: String, val section: String, val icon: Int,
    val keywords: String, val page: SettingsPage? = null
)

internal fun settingsSearchIndex(context: Context, lock: LockMethod, sdk: Int, pinBiometric: Boolean = false): List<SearchEntry> = buildList {
    for (target in preferenceTargets) {
        when (target.id) {
            "password" -> if (lock != LockMethod.PASSWORD) continue
            "pin" -> if (lock != LockMethod.PIN) continue
            "pinBio" -> if (lock != LockMethod.PIN || (!pinBiometric && LockMethod.BIOMETRIC !in com.auth.thekami.lock.BiometricAuthenticator.available(context))) continue
            "relock" -> if (lock == LockMethod.NONE) continue
            "dynamic" -> if (sdk < 31) continue
            "recents" -> if (sdk < 33) continue
        }
        val icon = when (target.page) {
            SettingsPage.SECURITY -> R.drawable.ic_vault_shield
            SettingsPage.APPEARANCE -> R.drawable.ic_nav_palette
            SettingsPage.UPDATES -> R.drawable.ic_refresh_cw
            SettingsPage.HELP, SettingsPage.FAQ -> R.drawable.ic_nav_help
            else -> R.drawable.ic_sliders_horizontal
        }
        val section = if (target.page == SettingsPage.APPEARANCE) R.string.appearance_title else target.page.title
        add(SearchEntry(target.id, context.getString(target.label), context.getString(section), icon,
            target.keywords + " " + context.getString(target.page.title), target.page))
    }
    fun data(id: String, label: Int, terms: String, icon: Int = R.drawable.ic_nav_storage) {
        add(SearchEntry(id, context.getString(label), context.getString(R.string.title_data_backup), icon, terms))
    }
    data("import", R.string.backup_import, "accounts file QR andOTP link HTML Ente Aegis supported formats gallery Bitwarden CSV JSON TXT 2FAS Proton FreeOTP")
    data("export", R.string.backup_export, "move accounts transfer another authenticator Aegis 2FAS Google Ente Proton Bitwarden FreeOTP andOTP")
    data("create", R.string.backup_create, "local encrypted password Aegis")
    data("restore", R.string.backup_restore, "local encrypted kami recovery")
    data("recovery", R.string.recovery_title, "restore backup recover accounts", R.drawable.ic_lock_keyhole)
    data("trash", R.string.backup_trash, "recently deleted recycle bin", R.drawable.ic_trash_line)
    data("duplicates", R.string.backup_duplicates, "duplicate accounts")
    add(SearchEntry("about", context.getString(R.string.title_about), context.getString(R.string.about_label),
        R.drawable.ic_info, "${context.getString(R.string.privacy_policy)} ${context.getString(R.string.terms_of_service)} " +
            "${context.getString(R.string.github_title)} GitHub source available licenses licences credits"))
}

private val spaces = Regex("\\s+")
private fun String.normalized() = trim().lowercase().replace('–', '-').replace(spaces, " ")

/** A direct label match (e.g. Trash) comes before a shortcut or a keyword match. */
internal fun List<SearchEntry>.searchFor(query: String): List<SearchEntry> {
    val phrase = query.normalized()
    if (phrase.isBlank()) return emptyList()
    val words = phrase.split(' ')
    return mapNotNull { item ->
        val label = item.title.normalized()
        val terms = "$label ${item.section} ${item.keywords}".normalized()
        val rank = when {
            label == phrase -> 0
            label.startsWith(phrase) -> 1
            words.all { it in label } -> 2
            words.all { it in terms } -> 3
            else -> return@mapNotNull null
        }
        rank to item
    }.sortedBy { it.first }.map { it.second }
}
