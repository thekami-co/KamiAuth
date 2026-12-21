package com.auth.thekami.ui.components

import com.auth.thekami.R
import java.util.Locale

internal enum class IssuerBrand(val drawable: Int, val useOriginalColor: Boolean, vararg val aliases: String) {
    GOOGLE(R.drawable.ic_brand_google, true, "google", "google.com", "accounts.google.com", "gmail"),
    MICROSOFT(R.drawable.ic_brand_microsoft, true, "microsoft", "microsoft.com", "microsoft account", "outlook", "live.com"),
    GITHUB(R.drawable.ic_brand_github, false, "github", "github.com"),
    INSTAGRAM(R.drawable.ic_brand_instagram, false, "instagram", "instagram.com"),
    DISCORD(R.drawable.ic_brand_discord, true, "discord", "discord.com", "discordapp.com"),
    GITLAB(R.drawable.ic_brand_gitlab, true, "gitlab", "gitlab.com"),
    DROPBOX(R.drawable.ic_brand_dropbox, true, "dropbox", "dropbox.com"),
    TWITCH(R.drawable.ic_brand_twitch, true, "twitch", "twitch.tv"),
    PROTON(R.drawable.ic_brand_proton, true, "proton", "proton mail", "proton.me", "protonmail", "protonmail.com"),
    BITWARDEN(R.drawable.ic_brand_bitwarden, true, "bitwarden", "bitwarden.com", "vault.bitwarden.com");

    companion object {
        private val byAlias = entries.flatMap { brand -> brand.aliases.map { it to brand } }.toMap()
        private val webScheme = Regex("^https?://")

        fun match(issuer: String?): IssuerBrand? = issuer?.trim()?.lowercase(Locale.ROOT)
            ?.replaceFirst(webScheme, "")?.removePrefix("www.")?.trimEnd('/')?.let(byAlias::get)
    }
}
