package com.jin.bitperfect

data class Playlist(
    val id: Long,
    var name: String,
    val songs: MutableList<MusicItem>,
    /** YouTube playlist id the list was imported from; blank for local lists. */
    var sourceID: String = ""
) {
    var updatedAt: Double = 0.0
}
