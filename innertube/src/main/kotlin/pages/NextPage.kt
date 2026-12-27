// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.pages

import com.jin.bitperfect.innertube.models.Album
import com.jin.bitperfect.innertube.models.Artist
import com.jin.bitperfect.innertube.models.BrowseEndpoint
import com.jin.bitperfect.innertube.models.PlaylistPanelVideoRenderer
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.models.WatchEndpoint
import com.jin.bitperfect.innertube.models.oddElements
import com.jin.bitperfect.innertube.models.splitBySeparator
import com.jin.bitperfect.innertube.utils.parseTime

data class NextResult(
    val title: String? = null,
    val items: List<SongItem>,
    val currentIndex: Int? = null,
    val lyricsEndpoint: BrowseEndpoint? = null,
    val relatedEndpoint: BrowseEndpoint? = null,
    val continuation: String?,
    val endpoint: WatchEndpoint, // current or continuation next endpoint
)

object NextPage {
    fun fromPlaylistPanelVideoRenderer(renderer: PlaylistPanelVideoRenderer): SongItem? {
        if (renderer.unplayableText != null) return null
        val id = renderer.videoId ?: renderer.navigationEndpoint?.watchEndpoint?.videoId ?: return null
        val byline = renderer.longBylineText ?: renderer.shortBylineText
        val longByLineRuns = byline?.runs?.splitBySeparator().orEmpty()
        return SongItem(
            id = id,
            title =
                renderer.title
                    ?.runs
                    ?.firstOrNull()
                    ?.text ?: return null,
            artists =
                longByLineRuns.firstOrNull()?.oddElements()?.map {
                    Artist(
                        name = it.text,
                        id = it.navigationEndpoint?.browseEndpoint?.browseId,
                    )
                }.orEmpty(),
            album =
                longByLineRuns
                    .getOrNull(1)
                    ?.firstOrNull()
                    ?.takeIf {
                        it.navigationEndpoint?.browseEndpoint != null
                    }?.let {
                        Album(
                            name = it.text,
                            id = it.navigationEndpoint?.browseEndpoint?.browseId!!,
                        )
                    },
            duration =
                renderer.lengthText
                    ?.runs
                    ?.firstOrNull()
                    ?.text
                    ?.parseTime(),
            thumbnail =
                renderer.thumbnail?.thumbnails
                    ?.lastOrNull()
                    ?.url ?: "https://i.ytimg.com/vi/$id/mqdefault.jpg",
            explicit =
                renderer.badges?.find {
                    it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                } != null,
        )
    }
}
