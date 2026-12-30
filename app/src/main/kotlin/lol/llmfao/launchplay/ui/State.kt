package lol.llmfao.launchplay.ui

import androidx.media3.common.MediaItem
import lol.llmfao.launchplay.data.Card
import lol.llmfao.launchplay.data.DevicePlay
import lol.llmfao.launchplay.data.EpisodeRow
import lol.llmfao.launchplay.data.Hit
import lol.llmfao.launchplay.data.JobRow
import lol.llmfao.launchplay.data.Playlist
import lol.llmfao.launchplay.data.PodcastHit
import lol.llmfao.launchplay.data.ShowRow
import lol.llmfao.launchplay.data.Track

enum class Tab { Home, Search, Library, Podcasts, Queue, Server }

sealed interface Page {
  data class Album(val id: String) : Page
  data class Artist(val id: String) : Page
  data class ListPage(val name: String) : Page
  data class Hits(val focus: Focus) : Page
  data class Show(val id: Int) : Page
  data object Player : Page
}

data class Focus(
  val title: String,
  val subtitle: String,
  val cover: String,
  val tracks: List<Track> = emptyList(),
  val hits: List<Hit> = emptyList(),
  val playlist: Playlist? = null,
  val kind: String = "",
)

data class PlayLoad(val items: List<MediaItem>, val index: Int, val positionMs: Long = 0)

data class AppState(
  val tab: Tab = Tab.Home,
  val stack: List<Page> = emptyList(),
  val focus: Focus? = null,
  val libraryMode: String = "albums",
  val genre: String = "",
  val skin: String = "eink",
  val baseUrl: String = "",
  val serverName: String = "",
  val version: String = "",
  val username: String = "",
  val authDisabled: Boolean = true,
  val paired: Boolean = false,
  val busy: String = "",
  val error: String = "",
  val notice: String = "",
  val tracks: List<Track> = emptyList(),
  val albums: List<lol.llmfao.launchplay.data.Album> = emptyList(),
  val artists: List<lol.llmfao.launchplay.data.Artist> = emptyList(),
  val playlists: List<Playlist> = emptyList(),
  val likes: Set<String> = emptySet(),
  val recent: List<Track> = emptyList(),
  val chartTracks: List<Hit> = emptyList(),
  val chartAlbums: List<Card> = emptyList(),
  val chartArtists: List<Card> = emptyList(),
  val chartLists: List<Card> = emptyList(),
  val query: String = "",
  val libraryHits: List<Track> = emptyList(),
  val songHits: List<Hit> = emptyList(),
  val albumHits: List<Card> = emptyList(),
  val artistHits: List<Card> = emptyList(),
  val linkTitle: String = "",
  val quality: String = "auto",
  val jobs: List<JobRow> = emptyList(),
  val shows: List<ShowRow> = emptyList(),
  val episodes: List<EpisodeRow> = emptyList(),
  val podcastResults: List<PodcastHit> = emptyList(),
  val lyrics: String = "",
  val devices: List<DevicePlay> = emptyList(),
)
