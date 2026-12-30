package lol.llmfao.launchplay.data

data class Track(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val albumArtist: String,
  val albumId: String,
  val artistId: String,
  val trackNumber: Int,
  val year: String,
  val duration: Double,
  val hasCover: Boolean,
  val explicit: Boolean,
  val added: Long,
  val genre: String,
)

data class Album(
  val id: String,
  val title: String,
  val artist: String,
  val year: String,
  val coverId: String,
  val tracks: List<Track>,
)

data class Artist(
  val id: String,
  val name: String,
  val coverId: String,
  val tracks: List<Track>,
)

data class Playlist(
  val name: String,
  val liked: Boolean,
  val manual: Boolean,
  val count: Int,
  val cover: String,
  val trackIds: List<String>,
  val owner: String,
  val visibility: String,
  val mine: Boolean,
  val followed: Boolean,
  val canEdit: Boolean,
)

data class Hit(
  val name: String,
  val artists: String,
  val album: String,
  val cover: String,
  val duration: Int,
  val url: String,
  val source: String,
  val songId: String,
  val videoId: String,
  val raw: String,
)

data class Card(
  val id: String,
  val title: String,
  val subtitle: String,
  val cover: String,
  val url: String,
)

data class JobRow(
  val title: String,
  val status: String,
  val message: String,
  val progress: Int,
)

data class ShowRow(
  val id: Int,
  val name: String,
  val author: String,
  val artwork: String,
  val episodeCount: Int,
)

data class EpisodeRow(
  val id: Int,
  val title: String,
  val audio: String,
  val duration: Int,
  val played: Boolean,
)

data class PodcastHit(
  val name: String,
  val author: String,
  val feedUrl: String,
  val artwork: String,
)

data class DevicePlay(
  val id: String,
  val client: String,
  val title: String,
  val artist: String,
  val position: Double,
  val paused: Boolean,
  val trackIds: List<String>,
  val index: Int,
)

data class PairResult(val token: String, val username: String)

class ApiException(val code: Int, message: String) : Exception(message)
