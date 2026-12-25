package com.music.bitchord.data.spotify

import android.content.Context
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.TrackMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** Spotify playlist contents matched to playable YouTube Music tracks. */
internal data class SpotifyPlaylistTransferResult(
    val tracks: List<Song>,
    val unmatchedCount: Int,
    val sourceTrackCount: Int,
)

/**
 * Reads a listener's Spotify playlist and resolves each entry to a matching
 * YouTube Music track. Work is bounded to four concurrent searches and the
 * source order is retained when the result is saved as a local playlist.
 */
internal object SpotifyPlaylistTransfer {
    suspend fun resolve(
        context: Context,
        playlist: SpItem,
        onProgress: suspend (completed: Int, total: Int) -> Unit,
    ): SpotifyPlaylistTransferResult {
        require(playlist.kind == SpKind.PLAYLIST) { "Not a Spotify playlist" }

        val sourceTracks = withContext(Dispatchers.IO) {
            val tracks = mutableListOf<SpItem>()
            var offset = 0
            while (true) {
                val page = SpotifyApi.playlistTracks(context, playlist.id, offset)
                tracks += page.items.filter { it.kind == SpKind.TRACK }
                if (!page.next || page.items.isEmpty()) break
                offset += SpotifyApi.PAGE
            }
            tracks
        }
        if (sourceTracks.isEmpty()) return SpotifyPlaylistTransferResult(emptyList(), 0, 0)

        val resolved = mutableListOf<Song>()
        var unmatched = 0
        sourceTracks.chunked(4).forEachIndexed { chunkIndex, chunk ->
            val matches = coroutineScope {
                chunk.map { source ->
                    async(Dispatchers.IO) {
                        val query = listOf(source.title, source.sub).filter(String::isNotBlank).joinToString(" ")
                        val candidates = YtMusicRepository.search(query, SearchFilter.SONGS).getOrNull()
                            ?.filterIsInstance<SearchResult.Track>()
                            ?.map { it.song }
                            .orEmpty()
                        val target = TrackMatcher.Target(
                            title = source.title,
                            artist = source.sub,
                            durationSec = source.durationMs.takeIf { it > 0 }?.div(1_000L)?.toInt(),
                            album = source.albumName,
                        )
                        TrackMatcher.best(candidates, target) ?: candidates.firstOrNull()
                    }
                }.awaitAll()
            }
            matches.forEach { song ->
                if (song == null) unmatched++ else resolved += song
            }
            onProgress(minOf((chunkIndex + 1) * 4, sourceTracks.size), sourceTracks.size)
        }

        return SpotifyPlaylistTransferResult(resolved, unmatched, sourceTracks.size)
    }
}
