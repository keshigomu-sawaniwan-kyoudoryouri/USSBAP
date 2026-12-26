// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.pages

import com.jin.bitperfect.innertube.models.AlbumItem
import com.jin.bitperfect.innertube.models.PlaylistItem

/**
 * An account-dependent mix/playlist card from the logged-in home feed.
 * Playback resolves tracks through InnerTube's queue endpoint and then uses
 * the existing streaming path.
 */
data class AccountMix(
    val playlistId: String,
    val title: String,
    val subtitle: String?,
    val thumbnailUrl: String,
    val fromHomeFeed: Boolean = false,
    val shelfTitle: String? = null,
)

/**
 * Extract playlist/mix cards from a personalized home feed while preserving
 * the feed order. Song rows (Quick picks etc.) are not mixes and are skipped.
 */
fun HomePage.accountMixes(limit: Int = 20): List<AccountMix> {
    val result = mutableListOf<AccountMix>()
    val seen = mutableSetOf<String>()
    for (section in sections) {
        for (item in section.items) {
            if (item !is PlaylistItem) continue
            val playlistId = item.playEndpoint?.playlistId
                ?.takeIf { it.isNotBlank() }
                ?: item.id.removePrefix("VL").takeIf { it.isNotBlank() }
                ?: continue
            if (!seen.add(playlistId)) continue
            if (item.title.isBlank()) continue
            val subtitle = item.author?.name?.takeIf { it.isNotBlank() }
                ?: section.label?.takeIf { it.isNotBlank() }
                ?: section.title.takeIf { it.isNotBlank() }
            result.add(
                AccountMix(
                    playlistId = playlistId,
                    title = item.title,
                    subtitle = subtitle,
                    thumbnailUrl = item.thumbnail,
                    fromHomeFeed = true,
                )
            )
            if (result.size >= limit) return result
        }
    }
    return result
}

/**
 * Build account library entries from the Web Library tab's playlists and
 * albums (FEmusic_liked_playlists / FEmusic_liked_albums). Artists are
 * deliberately not included.
 */
fun libraryAccountMixes(
    playlists: List<PlaylistItem>,
    albums: List<AlbumItem>,
    limit: Int = 40,
): List<AccountMix> {
    val result = mutableListOf<AccountMix>()
    val seen = mutableSetOf<String>()

    fun add(playlistId: String?, title: String, subtitle: String?, thumbnail: String) {
        val id = playlistId?.takeIf { it.isNotBlank() } ?: return
        if (title.isBlank() || !seen.add(id)) return
        result.add(AccountMix(playlistId = id, title = title, subtitle = subtitle, thumbnailUrl = thumbnail))
    }

    for (item in playlists) {
        if (item.id == "SE") continue
        val playlistId = item.playEndpoint?.playlistId?.takeIf { it.isNotBlank() }
            ?: item.id.removePrefix("VL").takeIf { it.isNotBlank() }
        val subtitle = item.author?.name?.takeIf { it.isNotBlank() }
            ?: item.songCountText?.takeIf { it.isNotBlank() }
            ?: "プレイリスト"
        add(playlistId, item.title, subtitle, item.thumbnail)
        if (result.size >= limit) return result
    }

    for (item in albums) {
        val subtitle = item.artists.orEmpty().joinToString(", ") { it.name }
            .takeIf { it.isNotBlank() }
            ?: item.year?.toString()
            ?: "アルバム"
        add(item.playlistId, item.title, subtitle, item.thumbnail)
        if (result.size >= limit) return result
    }
    return result
}
