package com.jin.bitperfect.recommend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Offline unit tests for the recommendation engine primitives. */
class RecommendationEngineTest {

    // MARK: precheck

    @Test
    fun precheckDeduplicatesByVideoId() {
        val tracks = listOf(
            RecTrack("abc", "Song A", "Artist X", "", 0),
            RecTrack("abc", "Song A", "Artist X", "", 0),
            RecTrack("def", "Song B", "Artist X", "", 0),
        )
        val result = RecommendationEngine.precheck(tracks)
        assertEquals(listOf("abc", "def"), result.map { it.videoId })
    }

    @Test
    fun precheckCapsArtistConcentrationAtThree() {
        val tracks = ('a'..'f').mapIndexed { index, c ->
            RecTrack("id$index", "Song $index", "Artist Y", "", 0)
        }
        val result = RecommendationEngine.precheck(tracks)
        assertEquals(3, result.size)
        assertTrue(result.all { it.artist == "Artist Y" })
    }

    @Test
    fun precheckTreatsBlankArtistAsUnknownAndCaps() {
        val tracks = (0..5).map { RecTrack("v$it", "Song $it", "", "", 0) }
        val result = RecommendationEngine.precheck(tracks)
        assertEquals(3, result.size)
    }

    @Test
    fun precheckKeepsDifferentArtistsBeyondThree() {
        val tracks = listOf(
            RecTrack("v1", "S1", "A", "", 0),
            RecTrack("v2", "S2", "B", "", 0),
            RecTrack("v3", "S3", "C", "", 0),
            RecTrack("v4", "S4", "D", "", 0),
        )
        assertEquals(4, RecommendationEngine.precheck(tracks).size)
    }

    @Test
    fun precheckHandlesEmptyAndBlankIds() {
        assertEquals(0, RecommendationEngine.precheck(emptyList()).size)
        val tracks = listOf(RecTrack("", "No id", "A", "", 0), RecTrack("ok", "Good", "B", "", 0))
        assertEquals(listOf("ok"), RecommendationEngine.precheck(tracks).map { it.videoId })
    }

    // MARK: RDAMVM playlist id

    @Test
    fun radioPlaylistIdPrefixesSeedVideoId() {
        assertEquals("RDAMVMdQw4w9WgXcQ", RecommendationEngine.radioPlaylistId("dQw4w9WgXcQ"))
    }

    // MARK: seed extraction from stream history URLs

    @Test
    fun watchUrlYieldsVideoId() {
        assertEquals("dQw4w9WgXcQ", RecommendationSeeds.seedVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    }

    @Test
    fun watchUrlWithExtraParamsYieldsVideoId() {
        assertEquals(
            "dQw4w9WgXcQ",
            RecommendationSeeds.seedVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s&list=RD")
        )
    }

    @Test
    fun shortOrMalformedIdsAreRejected() {
        assertEquals(null, RecommendationSeeds.seedVideoId("https://www.youtube.com/watch?v=short"))
        assertEquals(null, RecommendationSeeds.seedVideoId("https://www.youtube.com/playlist?list=RDCLAK5uy_kLwIrLgvvm"))
        assertEquals(null, RecommendationSeeds.seedVideoId("https://www.youtube.com/channel/UCxxxx"))
    }
}
