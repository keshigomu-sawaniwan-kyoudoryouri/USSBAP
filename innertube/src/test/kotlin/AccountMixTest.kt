// GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.models.AlbumItem
import com.jin.bitperfect.innertube.models.Artist
import com.jin.bitperfect.innertube.models.PlaylistItem
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.models.WatchEndpoint
import com.jin.bitperfect.innertube.pages.HomePage
import com.jin.bitperfect.innertube.pages.accountMixes
import com.jin.bitperfect.innertube.pages.libraryAccountMixes
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountMixTest {
    private fun playlist(id: String, title: String, author: String?, playId: String? = id) = PlaylistItem(
        id = id,
        title = title,
        author = author?.let { Artist(it, null) },
        songCountText = null,
        thumbnail = "https://example.invalid/$id.jpg",
        playEndpoint = playId?.let { WatchEndpoint(playlistId = it) },
        shuffleEndpoint = null,
        radioEndpoint = null,
    )

    @Test
    fun extractsPlaylistCardsInOrderAndSkipsSongRowsAndDuplicates() {
        val home = HomePage(
            sections = listOf(
                HomePage.Section(
                    title = "Quick picks",
                    label = null,
                    thumbnail = null,
                    endpoint = null,
                    items = listOf(
                        SongItem(
                            id = "song0000001",
                            title = "Song",
                            artists = emptyList(),
                            thumbnail = "https://example.invalid/song.jpg",
                        )
                    ),
                    isList = true,
                ),
                HomePage.Section(
                    title = "Mixed for you",
                    label = "Mixes for you",
                    thumbnail = null,
                    endpoint = null,
                    items = listOf(
                        playlist("VLPLfirst", "My Supermix", "Mix", "RDfirst"),
                        playlist("VLPLfirst", "Duplicate", "Mix", "RDfirst"),
                        playlist("PLsecond", "Replay Mix", null, null),
                    ),
                ),
            )
        )
        val mixes = home.accountMixes()
        assertEquals(listOf("RDfirst", "PLsecond"), mixes.map { it.playlistId })
        assertEquals("My Supermix", mixes[0].title)
        assertEquals("Mix", mixes[0].subtitle)
        assertEquals("Mixes for you", mixes[1].subtitle)
    }

    @Test
    fun libraryEntriesCombinePlaylistsAndAlbumsAndSkipSpecialEntries() {
        val special = PlaylistItem(
            id = "SE", title = "Special", author = null, songCountText = null,
            thumbnail = "https://example.invalid/se.jpg", playEndpoint = WatchEndpoint(playlistId = "SE"),
            shuffleEndpoint = null, radioEndpoint = null,
        )
        val album = AlbumItem(
            browseId = "MPREb1", playlistId = "OLAK5uy_album1", title = "Album One",
            artists = listOf(Artist("Album Artist", "UC1")), year = 2020,
            thumbnail = "https://example.invalid/album.jpg",
        )
        val result = libraryAccountMixes(
            playlists = listOf(
                playlist("VLPLlib1", "Library Playlist", "Owner", "PLlib1"),
                special,
                playlist("PLlib2", "Second Playlist", null, "PLlib2"),
            ),
            albums = listOf(album),
        )
        assertEquals(listOf("PLlib1", "PLlib2", "OLAK5uy_album1"), result.map { it.playlistId })
        assertEquals("Owner", result[0].subtitle)
        assertEquals("プレイリスト", result[1].subtitle)
        assertEquals("Album Artist", result[2].subtitle)
        assertEquals("https://example.invalid/album.jpg", result[2].thumbnailUrl)
    }
}
