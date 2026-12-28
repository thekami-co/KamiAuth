package com.auth.thekami.ui.about

import com.auth.thekami.R

internal const val ProjectUrl = "https://github.com/thekami-co/KamiAuth"
internal const val HowToUseUrl = "https://blog.thekami.tech/posts/kamiauth-how-to-use"
internal const val TermsUrl = "https://blog.thekami.tech/posts/kamiauth-terms"
internal const val PrivacyPolicyUrl = "https://blog.thekami.tech/posts/kamiauth-privacy-policy"
internal const val SupportKoriUrl = "https://supportkori.com/thekami"
internal const val SupportGuideUrl = "https://blog.thekami.tech/posts/support-thekami/support-thekami/"

internal data class SocialLink(val label: String, val icon: Int, val url: String)

internal val TheKamiSocialLinks = listOf(
    SocialLink("Instagram", R.drawable.ic_brand_instagram, "https://www.instagram.com/thekami.tech/"),
    SocialLink("LinkedIn", R.drawable.ic_brand_linkedin, "https://www.linkedin.com/company/thekamiofficial/"),
    SocialLink("X", R.drawable.ic_social_x, "https://x.com/thekamiofficial"),
    SocialLink("Discord", R.drawable.ic_brand_discord, "https://www.thekami.tech/discord")
)
