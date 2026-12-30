package lol.llmfao.launchplay.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogTest {
  @Test
  fun videoIdAcceptsYoutubeId() {
    assertEquals("F6e2rM2-oLY", Catalog.videoId("F6e2rM2-oLY", ""))
  }

  @Test
  fun videoIdReadsWatchAndShortUrls() {
    assertEquals("dQw4w9WgVcQ", Catalog.videoId("", "https://www.youtube.com/watch?v=dQw4w9WgVcQ"))
    assertEquals("dQw4w9WgVcQ", Catalog.videoId("", "https://youtu.be/dQw4w9WgVcQ"))
    assertEquals("", Catalog.videoId("not-a-youtube-id", "https://open.spotify.com/track/abc"))
  }

  @Test
  fun spotifyUriBecomesHttps() {
    assertEquals(
      "https://open.spotify.com/track/abc123",
      Catalog.normalizeLink("spotify:track:abc123"),
    )
    assertEquals(true, Catalog.isLink("spotify:album:xyz"))
    assertEquals(false, Catalog.isLink("daft punk"))
  }

  @Test
  fun albumsGroupAndOrderTracks() {
    val albums = Catalog.albumsOf(listOf(track("2", "B", 2), track("1", "A", 1)))
    assertEquals(1, albums.size)
    assertEquals(listOf("1", "2"), albums[0].tracks.map { it.id })
    assertEquals("https://host/api/v1/tracks/9/stream?format=opus&bitrate=160", Catalog.streamUrl("https://host/", "9", true))
    assertEquals("https://host/api/v1/tracks/9/stream", Catalog.streamUrl("https://host", "9", false))
    assertEquals("https://host/api/stream/file?video_id=dQw4w9WgVcQ", Catalog.fileStreamUrl("https://host", "dQw4w9WgVcQ"))
  }

  @Test
  fun genreChoicesKeepFirstSpellingAndSkipBlank() {
    val tracks = listOf(
      track("1", "A", 1, "Hip-Hop/Rap"),
      track("2", "B", 2, "hip-hop/rap"),
      track("3", "C", 3, "  "),
      track("4", "D", 4, "Rock"),
      track("5", "E", 5, "Rock"),
      track("6", "F", 6, "Rock"),
    )
    assertEquals(listOf("Rock", "Hip-Hop/Rap"), Catalog.genreChoices(tracks))
    assertEquals(true, Catalog.matchesGenre(tracks[1], "HIP-HOP/RAP"))
    assertEquals(true, Catalog.matchesGenre(tracks[2], ""))
    assertEquals(false, Catalog.matchesGenre(tracks[3], "Hip-Hop/Rap"))
  }

  @Test
  fun genreChoicesCapByCount() {
    val tracks = (1..3).map { track("$it", "t", it, "Pop") } +
      (4..5).map { track("$it", "t", it, "Jazz") } +
      listOf(track("6", "t", 6, "Metal"))
    assertEquals(listOf("Pop", "Jazz"), Catalog.genreChoices(tracks, limit = 2))
  }

  private fun track(id: String, title: String, number: Int, genre: String = "") = Track(
    id = id,
    title = title,
    artist = "Artist",
    album = "Album",
    albumArtist = "Artist",
    albumId = "album-1",
    artistId = "artist-1",
    trackNumber = number,
    year = "2020",
    duration = 180.0,
    hasCover = true,
    explicit = false,
    added = number.toLong(),
    genre = genre,
  )
}
