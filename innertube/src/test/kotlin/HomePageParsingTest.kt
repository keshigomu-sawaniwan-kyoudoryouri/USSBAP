// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.models.MusicCarouselShelfRenderer
import com.jin.bitperfect.innertube.models.SongItem
import com.jin.bitperfect.innertube.pages.HomePage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Offline parsing test for the personalized home feed: a small fixture of one
 * musicCarouselShelfRenderer (the shape browse(FEmusic_home) returns) must
 * decode and map into a HomePage.Section with song items.
 */
class HomePageParsingTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun carouselShelfWithSongCardBecomesSectionWithSongItem() {
        val fixture = """
        {
          "header": {
            "musicCarouselShelfBasicHeaderRenderer": {
              "title": { "runs": [ { "text": "Quick picks" } ] },
              "strapline": { "runs": [ { "text": "Mixes for you" } ] }
            }
          },
          "contents": [
            {
              "musicTwoRowItemRenderer": {
                "title": { "runs": [ { "text": "Fixture Song" } ] },
                "subtitle": { "runs": [ { "text": "Fixture Artist" } ] },
                "subtitleBadges": null,
                "menu": null,
                "thumbnailRenderer": {
                  "musicThumbnailRenderer": {
                    "thumbnail": {
                      "thumbnails": [ { "url": "https://example.invalid/home-song.png" } ]
                    }
                  }
                },
                "navigationEndpoint": {
                  "watchEndpoint": { "videoId": "fixture0001" }
                },
                "thumbnailOverlay": null
              }
            }
          ],
          "itemSize": "AUTO_SIZE"
        }
        """.trimIndent()

        val renderer = json.decodeFromString<MusicCarouselShelfRenderer>(fixture)
        val section = HomePage.Section.fromMusicCarouselShelfRenderer(renderer)
        val song = requireNotNull(section).items.single() as SongItem
        assertEquals("Quick picks", section.title)
        assertEquals("Mixes for you", section.label)
        assertEquals("fixture0001", song.id)
        assertEquals("Fixture Song", song.title)
        assertEquals("Fixture Artist", song.artists.single().name)
        assertEquals("https://example.invalid/home-song.png", song.thumbnail)
    }

    @Test
    fun shelfWithoutTitleOrItemsIsRejected() {
        val noTitle = """
        {
          "header": {
            "musicCarouselShelfBasicHeaderRenderer": {
              "title": { "runs": [] }
            }
          },
          "contents": [],
          "itemSize": "AUTO_SIZE"
        }
        """.trimIndent()
        val renderer = json.decodeFromString<MusicCarouselShelfRenderer>(noTitle)
        assertNull(HomePage.Section.fromMusicCarouselShelfRenderer(renderer))
        assertTrue(HomePage(emptyList(), null).sections.isEmpty())
    }
}
