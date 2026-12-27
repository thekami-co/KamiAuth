package com.auth.thekami.ui.about

internal const val ProjectUrl = "https://github.com/thekami-co/KamiAuth"
internal const val HowToUseUrl = "https://blog.thekami.tech/posts/kamiauth-how-to-use"
internal const val TermsUrl = "https://blog.thekami.tech/posts/kamiauth-terms"
internal const val PrivacyPolicyUrl = "https://blog.thekami.tech/posts/kamiauth-privacy-policy"
internal const val DiscordUrl = "https://discord.gg/BG8WUr3ace"
internal const val SupportKoriUrl = "https://www.supportkori.com/thekami"
internal const val SupportGuideUrl = "https://blog.thekami.tech/posts/support-thekami/support-thekami/"

internal data class SocialLink(val label: String, val handle: String, val url: String)

internal val TheKamiSocialLinks = listOf(
    SocialLink("GitHub", "thekami-co", "https://github.com/thekami-co"),
    SocialLink("Discord", "TheKami community", DiscordUrl),
    SocialLink("YouTube", "@thekamiofficial", "https://youtube.com/@thekamiofficial"),
    SocialLink("X", "@thekamiofficial", "https://x.com/thekamiofficial"),
    SocialLink("Instagram", "@thekami.tech", "https://www.instagram.com/thekami.tech/"),
    SocialLink("Facebook", "TheKami on Facebook", "https://www.facebook.com/share/1JRRfhoeC4/")
)
