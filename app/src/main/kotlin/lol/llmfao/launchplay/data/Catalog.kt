package lol.llmfao.launchplay.data

object Catalog {
  private val videoId = Regex("^[A-Za-z0-9_-]{11}$")
  private val watch = Regex("[?&]v=([A-Za-z0-9_-]{11})")
  private val short = Regex("youtu\\.be/([A-Za-z0-9_-]{11})")
  private val spotifyUri = Regex("^spotify:(track|album|playlist|artist|episode|show):([A-Za-z0-9]+)")

  fun videoId(songId: String, url: String): String {
    if (videoId.matches(songId)) return songId
    watch.find(url)?.let { return it.groupValues[1] }
    short.find(url)?.let { return it.groupValues[1] }
    return ""
  }

  fun isLink(query: String): Boolean {
    val s = query.trim()
    return s.startsWith("http://") || s.startsWith("https://") || s.startsWith("spotify:")
  }

  fun normalizeLink(query: String): String {
    val s = query.trim()
    val match = spotifyUri.find(s) ?: return s
    return "https://open.spotify.com/${match.groupValues[1]}/${match.groupValues[2]}"
  }

  fun streamUrl(base: String, trackId: String, opus: Boolean): String {
    val root = base.trimEnd('/')
    val path = "$root/api/v1/tracks/$trackId/stream"
    return if (opus) "$path?format=opus&bitrate=160" else path
  }

  fun coverUrl(base: String, trackId: String, size: Int = 300): String {
    return base.trimEnd('/') + "/api/v1/tracks/$trackId/cover?size=$size"
  }

  fun fileStreamUrl(base: String, videoId: String): String {
    return base.trimEnd('/') + "/api/stream/file?video_id=$videoId"
  }

  fun albumsOf(tracks: List<Track>): List<Album> {
    return tracks
      .filter { it.albumId.isNotBlank() }
      .groupBy { it.albumId }
      .map { (id, rows) ->
        val ordered = rows.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
        val head = ordered.first()
        Album(
          id = id,
          title = head.album.ifBlank { "Untitled" },
          artist = head.albumArtist.ifBlank { head.artist },
          year = head.year,
          coverId = ordered.firstOrNull { it.hasCover }?.id ?: head.id,
          tracks = ordered,
        )
      }
      .sortedBy { it.title.lowercase() }
  }

  fun artistsOf(tracks: List<Track>): List<Artist> {
    return tracks
      .groupBy { it.artistId.ifBlank { it.artist.lowercase() } }
      .map { (id, rows) ->
        val head = rows.first()
        Artist(
          id = id,
          name = head.albumArtist.ifBlank { head.artist }.ifBlank { "Unknown" },
          coverId = rows.firstOrNull { it.hasCover }?.id ?: head.id,
          tracks = rows.sortedByDescending { it.added },
        )
      }
      .sortedBy { it.name.lowercase() }
  }

  fun recent(tracks: List<Track>, limit: Int = 24): List<Track> {
    return tracks.sortedByDescending { it.added }.take(limit)
  }

  fun genreKey(raw: String): String = raw.trim().lowercase()

  fun matchesGenre(track: Track, genre: String): Boolean {
    if (genre.isEmpty()) return true
    return genreKey(track.genre) == genreKey(genre)
  }

  fun genreChoices(tracks: List<Track>, limit: Int = 24): List<String> {
    val counts = LinkedHashMap<String, Int>()
    val label = HashMap<String, String>()
    for (track in tracks) {
      val raw = track.genre.trim()
      if (raw.isEmpty()) continue
      val key = raw.lowercase()
      counts[key] = (counts[key] ?: 0) + 1
      if (!label.containsKey(key)) label[key] = raw
    }
    return counts.entries
      .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
      .take(limit)
      .map { label[it.key] ?: it.key }
  }

  fun filterTracks(tracks: List<Track>, query: String, limit: Int = 40): List<Track> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return emptyList()
    return tracks
      .asSequence()
      .filter {
        it.title.lowercase().contains(needle) ||
          it.artist.lowercase().contains(needle) ||
          it.album.lowercase().contains(needle)
      }
      .take(limit)
      .toList()
  }
}
