// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.pages

import com.jin.bitperfect.innertube.models.Album
import com.jin.bitperfect.innertube.models.AlbumItem
import com.jin.bitperfect.innertube.models.Artist
import com.jin.bitperfect.innertube.models.ArtistItem
import com.jin.bitperfect.innertube.models.MusicResponsiveListItemRenderer
import com.jin.bitperfect.innertube.models.MusicTwoRowItemRenderer
import com.jin.bitperfect.innertube.models.PlaylistItem
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.models.YTItem
import com.jin.bitperfect.innertube.models.oddElements
import com.jin.bitperfect.innertube.utils.parseTime

data class LibraryAlbumsPage(
    val albums: List<AlbumItem>,
    val continuation: String?,
) {
    companion object {
        fun fromMusicTwoRowItemRenderer(renderer: MusicTwoRowItemRenderer): AlbumItem? {
            return AlbumItem(
                        browseId = renderer.navigationEndpoint.browseEndpoint?.browseId ?: return null,
                        playlistId = renderer.thumbnailOverlay?.musicItemThumbnailOverlayRenderer?.content
                            ?.musicPlayButtonRenderer?.playNavigationEndpoint
                            ?.watchPlaylistEndpoint?.playlistId ?: return null,
                        title = renderer.title.runs?.firstOrNull()?.text ?: return null,
                        artists = null,
                        year = renderer.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
                        thumbnail = renderer.thumbnailRenderer.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
                        explicit = renderer.subtitleBadges?.find {
                            it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                        } != null
                    )
        }
    }
}
