package com.maar.shield

/**
 * What counts as a companion AI (friend / girlfriend / boyfriend characters) or an adult game.
 * General assistants (ChatGPT, Gemini, Grok, Claude, Copilot) are deliberately not listed.
 * Add new apps here.
 */
object ContentRules {
    private val packages = setOf("ai.replika.app", "ai.character.app")

    // Matched against the whole name, or the part before ":" / " - " (so "Chai: Chat AI" matches "chai")
    private val names = setOf(
        "replika", "character.ai", "character ai", "c.ai", "chai", "talkie", "polybuzz", "poly.ai", "linky",
        "anima", "kindroid", "nomi", "paradot", "joyland", "crushon", "crushon.ai", "janitor ai", "janitorai",
        "spicychat", "spicychat ai", "candy.ai", "candy ai", "dreamgf", "eva ai", "romantic ai", "nutaku"
    )

    // Matched anywhere in an app name or store page
    private val phrases = listOf(
        "ai girlfriend", "ai boyfriend", "ai waifu", "virtual girlfriend", "virtual boyfriend", "ai soulmate",
        "romantic ai", "roleplay companion", "hentai", "eroge", "erotic", "strip poker", "adult game",
        "sexy girls", "nsfw"
    )

    // Age rating descriptors: only trusted on store pages
    private val storeOnly = listOf("sexual content", "nudity")

    // VPN and proxy apps whose names may not say "VPN"
    private val vpnWords = listOf(
        "vpn", "psiphon", "windscribe", "tunnelbear", "surfshark", "mullvad", "hotspot shield", "orbot",
        "tor browser", "1.1.1.1", "cloudflare warp", "cloudflare one"
    )

    fun vpn(text: String): Boolean = vpnWords.any { text.lowercase().contains(it) }

    private val separators = Regex(":| - | – | — |\\|")

    fun blockedName(text: String): Boolean {
        val t = text.lowercase().trim()
        return t in names || t.split(separators)[0].trim() in names || phrases.any { t.contains(it) }
    }

    fun blockedApp(pkg: String, label: String) = pkg in packages || blockedName(label)

    fun blockedStoreText(text: String) = blockedName(text) || storeOnly.any { text.lowercase().contains(it) }
}
