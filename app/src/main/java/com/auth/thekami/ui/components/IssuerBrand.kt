package com.auth.thekami.ui.components

import com.auth.thekami.R
import java.util.Locale

internal enum class IssuerBrand(val drawable: Int, val useOriginalColor: Boolean, vararg val aliases: String) {
    GOOGLE(R.drawable.ic_brand_google, true, "google", "google.com", "accounts.google.com", "gmail", "gmail.com", "mail.google.com", "google mail"),
    MICROSOFT(R.drawable.ic_brand_microsoft, true, "microsoft", "microsoft.com", "microsoft account", "outlook", "live.com"),
    GITHUB(R.drawable.ic_brand_github, false, "github", "github.com"),
    INSTAGRAM(R.drawable.ic_brand_instagram, false, "instagram", "instagram.com"),
    DISCORD(R.drawable.ic_brand_discord, true, "discord", "discord.com", "discordapp.com"),
    GITLAB(R.drawable.ic_brand_gitlab, true, "gitlab", "gitlab.com"),
    DROPBOX(R.drawable.ic_brand_dropbox, true, "dropbox", "dropbox.com"),
    TWITCH(R.drawable.ic_brand_twitch, true, "twitch", "twitch.tv"),
    PROTON(R.drawable.ic_brand_proton, true, "proton", "proton mail", "proton.me", "protonmail", "protonmail.com"),
    BITWARDEN(R.drawable.ic_brand_bitwarden, true, "bitwarden", "bitwarden.com", "vault.bitwarden.com"),
    FACEBOOK(R.drawable.ic_brand_facebook, true, "facebook", "facebook.com", "m.facebook.com", "fb.com"),
    LINKEDIN(R.drawable.ic_brand_linkedin, true, "linkedin", "linkedin.com"),
    AMAZON(R.drawable.ic_brand_amazon, true, "amazon", "amazon.com", "amazon.co.uk", "amazon.de", "amazon.ca", "amazon.in", "amazon.co.jp"),
    AWS(R.drawable.ic_brand_aws, true, "aws", "amazon web services", "amazon/aws", "aws.amazon.com", "signin.aws.amazon.com"),
    NOTION(R.drawable.ic_brand_notion, false, "notion", "notion.so", "notion.com"),
    CLOUDFLARE(R.drawable.ic_brand_cloudflare, true, "cloudflare", "cloudflare.com", "dash.cloudflare.com"),
    FIREFOX(R.drawable.ic_brand_firefox, true, "firefox", "firefox browser", "mozilla firefox", "firefox accounts", "accounts.firefox.com", "mozilla account"),
    REDDIT(R.drawable.ic_brand_reddit, true, "reddit", "reddit.com", "old.reddit.com");

    companion object {
        private val byAlias = entries.flatMap { brand -> brand.aliases.map { it to brand } }.toMap()
        private val webScheme = Regex("^https?://")

        fun match(issuer: String?, accountName: String? = null): IssuerBrand? {
            val label = issuer?.trim()?.takeIf(String::isNotEmpty) ?: accountName?.trim()
            return label?.lowercase(Locale.ROOT)?.replaceFirst(webScheme, "")
                ?.removePrefix("www.")?.trimEnd('/')?.let(byAlias::get)
        }
    }
}
