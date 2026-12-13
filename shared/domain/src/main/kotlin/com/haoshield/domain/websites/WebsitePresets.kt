package com.haoshield.domain.websites

/** A named set of sites, offered as a starting point. Edit it, or add sites of your own. */
data class WebsiteGroup(
    val id: String,
    val displayName: String,
    val hosts: List<String>,
)

/**
 * The curated groups. Social media is what rests when nothing has been customised; video is
 * offered beside it, off until chosen, because the same sites hold talks and teaching as well as
 * the endless scroll.
 */
object WebsitePresets {
    const val SOCIAL = "social"
    const val VIDEO = "video"

    val groups: List<WebsiteGroup> = listOf(
        WebsiteGroup(
            id = SOCIAL,
            displayName = "Social media",
            hosts = listOf(
                "instagram.com",
                "facebook.com",
                "tiktok.com",
                "x.com",
                "twitter.com",
                "reddit.com",
                "snapchat.com",
                "pinterest.com",
                "pinterest.com.au",
                "threads.net",
                "threads.com",
            ),
        ),
        WebsiteGroup(
            id = VIDEO,
            displayName = "Video & streaming",
            hosts = listOf(
                "youtube.com",
                "youtu.be",
                "twitch.tv",
                "netflix.com",
            ),
        ),
    )

    /** What rests before anyone has chosen: the social media group. */
    val defaultHosts: Set<String> = groups.first { it.id == SOCIAL }.hosts.toSet()

    fun byId(id: String): WebsiteGroup? = groups.firstOrNull { it.id == id }
}
