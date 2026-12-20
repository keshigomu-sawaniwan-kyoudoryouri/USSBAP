// GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.models.Artist
import com.jin.bitperfect.innertube.models.PlaylistItem
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.models.WatchEndpoint
import com.jin.bitperfect.innertube.pages.HomePage
import com.jin.bitperfect.innertube.pages.accountMixes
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
}
