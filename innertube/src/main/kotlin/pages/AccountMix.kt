// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.pages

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
                )
            )
            if (result.size >= limit) return result
        }
    }
    return result
}
