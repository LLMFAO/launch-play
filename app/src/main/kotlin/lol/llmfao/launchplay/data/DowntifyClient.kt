package lol.llmfao.launchplay.data

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class DowntifyClient(private val store: SessionStore, private val http: OkHttpClient) {
  private val jsonType = "application/json; charset=utf-8".toMediaType()

  fun serverInfo(): JSONObject = JSONObject(get("/api/server/info"))

  fun authStatus(): JSONObject = JSONObject(get("/api/auth/status"))

  fun pair(code: String, deviceName: String): PairResult {
    val body = JSONObject()
      .put("code", code.trim())
      .put("device_name", deviceName)
      .put("platform", "android")
    val parsed = JSONObject(post("/api/auth/pair", body.toString()))
    val token = parsed.optString("token")
    if (token.isBlank()) throw ApiException(401, "Pairing did not return a token")
    val user = parsed.optJSONObject("user")?.optString("username").orEmpty()
    return PairResult(token, user)
  }

  fun library(): List<Track> {
    val parsed = JSONObject(get("/api/v1/library", mapOf("since" to "0")))
    val rows = parsed.optJSONArray("tracks") ?: JSONArray()
    val out = ArrayList<Track>(rows.length())
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      out.add(parseTrack(row))
    }
    return out
  }

  fun playlists(): List<Playlist> {
    val rows = JSONArray(get("/api/v1/playlists"))
    val out = ArrayList<Playlist>(rows.length())
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      out.add(parsePlaylist(row))
    }
    return out
  }

  fun likes(): Set<String> {
    val rows = JSONObject(get("/api/v1/likes")).optJSONArray("track_ids") ?: JSONArray()
    return buildSet {
      for (i in 0 until rows.length()) {
        val id = rows.optString(i)
        if (id.isNotBlank()) add(id)
      }
    }
  }

  fun setLiked(trackId: String, liked: Boolean) {
    val body = JSONObject().put("track_id", trackId).put("liked", liked)
    post("/api/v1/likes", body.toString(), method = "PUT")
  }

  fun searchSongs(query: String): List<Hit> {
    val text = get("/api/songs/search", mapOf("query" to query))
    return parseHits(JSONArray(text))
  }

  fun finder(query: String): Triple<List<Hit>, List<Card>, List<Card>> {
    val parsed = JSONObject(get("/api/finder/search", mapOf("query" to query, "limit" to "20")))
    val songs = parseHits(parsed.optJSONArray("songs") ?: JSONArray())
    val albums = parseCards(parsed.optJSONArray("albums") ?: JSONArray(), "album_id", "name", "artist")
    val artists = parseCards(parsed.optJSONArray("artists") ?: JSONArray(), "artist_id", "name", "fans")
    return Triple(songs, albums, artists)
  }

  fun chart(): ChartBundle {
    val parsed = JSONObject(get("/api/discover/chart", mapOf("limit" to "20")))
    return ChartBundle(
      tracks = parseHits(parsed.optJSONArray("tracks") ?: JSONArray()),
      albums = parseCards(parsed.optJSONArray("albums") ?: JSONArray(), "album_id", "name", "artist"),
      artists = parseCards(parsed.optJSONArray("artists") ?: JSONArray(), "artist_id", "name", ""),
      playlists = parseCards(parsed.optJSONArray("playlists") ?: JSONArray(), "playlist_id", "name", "owner"),
    )
  }

  fun resolve(url: String): ResolvedLink {
    val parsed = JSONObject(get("/api/url/resolve", mapOf("url" to Catalog.normalizeLink(url))))
    val tracks = parsed.optJSONArray("tracks") ?: JSONArray()
    return ResolvedLink(
      kind = parsed.optString("kind"),
      name = parsed.optString("name"),
      subtitle = parsed.optString("subtitle"),
      cover = parsed.optString("cover_url"),
      hits = parseHits(tracks),
    )
  }

  fun finderAlbum(albumId: String): ResolvedLink {
    val parsed = JSONObject(get("/api/finder/album", mapOf("album_id" to albumId)))
    val tracks = parsed.optJSONArray("tracks") ?: JSONArray()
    return ResolvedLink(
      kind = "album",
      name = parsed.optString("name"),
      subtitle = parsed.optString("artist"),
      cover = parsed.optString("cover_url"),
      hits = parseHits(tracks),
    )
  }

  fun similar(artist: String, track: String): List<Hit> {
    val parsed = JSONObject(get("/api/similar/tracks", mapOf("artist" to artist, "track" to track, "limit" to "20")))
    return parseHits(parsed.optJSONArray("tracks") ?: JSONArray())
  }

  fun topSongsByName(name: String): List<Hit> {
    val parsed = JSONObject(get("/api/artists/top_songs/spotify", mapOf("name" to name)))
    return parseHits(parsed.optJSONArray("songs") ?: JSONArray())
  }

  fun lyrics(trackId: String): String {
    val parsed = JSONObject(get("/api/v1/tracks/$trackId/lyrics"))
    val synced = parsed.optString("synced")
    if (synced.isNotBlank()) return synced
    return parsed.optString("plain")
  }

  fun createPlaylist(name: String) {
    post("/api/v1/playlists", JSONObject().put("name", name).toString())
  }

  fun renamePlaylist(name: String, newName: String) {
    val body = JSONObject().put("name", name).put("new_name", newName)
    post("/api/v1/playlists/rename", body.toString())
  }

  fun deletePlaylist(name: String) {
    delete("/api/v1/playlists", JSONObject().put("name", name).toString())
  }

  fun addTracks(name: String, ids: List<String>) {
    val body = JSONObject().put("name", name).put("add", JSONArray(ids))
    post("/api/v1/playlists/tracks", body.toString())
  }

  fun removeTracks(name: String, ids: List<String>) {
    val body = JSONObject().put("name", name).put("remove", JSONArray(ids))
    post("/api/v1/playlists/tracks", body.toString())
  }

  fun follow(name: String, on: Boolean) {
    val body = JSONObject().put("name", name).toString()
    if (on) post("/api/v1/playlists/follow", body) else delete("/api/v1/playlists/follow", body)
  }

  fun downloadSongs(rawSongs: List<String>) {
    val songs = JSONArray()
    rawSongs.forEach { songs.put(JSONObject(it)) }
    val body = JSONObject()
      .put("songs", songs)
      .put("skip_if_in_library", true)
      .put("generate_m3u", false)
    post("/api/download/batch", body.toString())
  }

  fun downloadAlbum(url: String) {
    post("/api/download/album", "{}", mapOf("url" to url, "wait" to "false", "skip_if_in_library" to "true"))
  }

  fun queueJobs(): List<JobRow> {
    val rows = JSONArray(get("/api/queue"))
    val out = ArrayList<JobRow>()
    for (i in 0 until rows.length()) {
      if (out.size >= 40) break
      val row = rows.optJSONObject(i) ?: continue
      val status = row.optString("status")
      if (status == "done") continue
      val song = row.optJSONObject("song")
      val title = song?.optString("name").orEmpty().ifBlank { row.optString("filename") }.ifBlank { "Download" }
      out.add(
        JobRow(
          title = title,
          status = status,
          message = row.optString("message"),
          progress = row.optInt("progress"),
        ),
      )
    }
    return out
  }

  fun shows(): List<ShowRow> {
    val rows = JSONArray(get("/api/podcasts/shows"))
    val out = ArrayList<ShowRow>(rows.length())
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      out.add(
        ShowRow(
          id = row.optInt("id"),
          name = row.optString("name"),
          author = row.optString("author"),
          artwork = row.optString("artwork_url"),
          episodeCount = row.optInt("episode_count"),
        ),
      )
    }
    return out
  }

  fun episodes(showId: Int): List<EpisodeRow> {
    val parsed = JSONObject(get("/api/podcasts/shows/$showId/episodes"))
    val rows = parsed.optJSONArray("episodes") ?: JSONArray()
    val out = ArrayList<EpisodeRow>()
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      val file = row.optString("filename")
      val audio = when {
        file.isNotBlank() -> store.baseUrl().trimEnd('/') + "/media/" + Uri.encode(file, "/")
        else -> row.optString("enclosure_url")
      }
      if (audio.isBlank()) continue
      out.add(
        EpisodeRow(
          id = row.optInt("id"),
          title = row.optString("title"),
          audio = audio,
          duration = row.optInt("duration_seconds"),
          played = row.optBoolean("played"),
        ),
      )
    }
    return out
  }

  fun searchPodcasts(query: String): List<PodcastHit> {
    val parsed = JSONObject(get("/api/podcasts/search", mapOf("q" to query)))
    val rows = parsed.optJSONArray("results") ?: JSONArray()
    val out = ArrayList<PodcastHit>()
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      out.add(
        PodcastHit(
          name = row.optString("name"),
          author = row.optString("author"),
          feedUrl = row.optString("feed_url"),
          artwork = row.optString("artwork_url"),
        ),
      )
    }
    return out
  }

  fun subscribe(hit: PodcastHit) {
    val body = JSONObject()
      .put("feed_url", hit.feedUrl)
      .put("name", hit.name)
      .put("author", hit.author)
      .put("artwork_url", hit.artwork)
      .put("source_url", hit.feedUrl)
      .put("retention", 0)
      .put("interval_minutes", 720)
    post("/api/podcasts/subscribe", body.toString())
  }

  fun sessions(playerId: String): List<DevicePlay> {
    val rows = JSONArray(get("/api/playback/sessions", mapOf("player" to playerId)))
    val out = ArrayList<DevicePlay>()
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      if (row.optBoolean("current")) continue
      val track = row.optJSONObject("track")
      val queue = row.optJSONObject("queue")
      val items = queue?.optJSONArray("items") ?: JSONArray()
      val ids = ArrayList<String>()
      for (n in 0 until items.length()) {
        val id = items.optJSONObject(n)?.optString("track_id").orEmpty()
        if (id.isNotBlank()) ids.add(id)
      }
      out.add(
        DevicePlay(
          id = row.optString("id"),
          client = row.optString("client"),
          title = track?.optString("title").orEmpty(),
          artist = track?.optString("artist").orEmpty(),
          position = row.optDouble("position"),
          paused = row.optBoolean("paused"),
          trackIds = ids,
          index = queue?.optInt("index") ?: 0,
        ),
      )
    }
    return out
  }

  fun transfer(sessionId: String) {
    post("/api/playback/transfer", JSONObject().put("id", sessionId).toString())
  }

  fun reportPlayback(playerId: String, state: String, track: JSONObject, positionSec: Long, volume: Float) {
    val body = JSONObject()
      .put("player", playerId)
      .put("state", state)
      .put("track", track)
      .put("position", positionSec)
      .put("volume", volume.toDouble())
    post("/api/activity/playback", body.toString())
  }

  fun reportListen(trackId: String, playId: String, playedAt: String) {
    val body = JSONObject()
      .put("track_id", trackId)
      .put("play_id", playId)
      .put("played_at", playedAt)
    post("/api/discover/listens", body.toString())
  }

  fun prefetch(videoId: String) {
    post("/api/stream/prefetch", JSONObject().put("video_id", videoId).toString())
  }

  fun mediaForTrack(track: Track, opus: Boolean): MediaItem {
    val base = store.baseUrl()
    return MediaItem.Builder()
      .setMediaId("lib:${track.id}")
      .setUri(Catalog.streamUrl(base, track.id, opus))
      .setMediaMetadata(meta(track.title, track.artist, track.album, track.duration, Catalog.coverUrl(base, track.id, 600)))
      .build()
  }

  fun mediaForHit(hit: Hit): MediaItem? {
    if (hit.videoId.isBlank()) return null
    return MediaItem.Builder()
      .setMediaId("yt:${hit.videoId}")
      .setUri(Catalog.fileStreamUrl(store.baseUrl(), hit.videoId))
      .setMediaMetadata(meta(hit.name, hit.artists, hit.album, hit.duration.toDouble(), hit.cover))
      .build()
  }

  fun mediaForEpisode(episode: EpisodeRow): MediaItem {
    return MediaItem.Builder()
      .setMediaId("pod:${episode.id}")
      .setUri(episode.audio)
      .setMediaMetadata(meta(episode.title, "Podcast", "", episode.duration.toDouble(), ""))
      .build()
  }

  fun matchVideo(hit: Hit): Hit? {
    if (hit.videoId.isNotBlank()) return hit
    val query = listOf(hit.artists, hit.name).filter { it.isNotBlank() }.joinToString(" ")
    if (query.isBlank()) return null
    return searchSongs(query).firstOrNull { it.videoId.isNotBlank() }
  }

  private fun meta(title: String, artist: String, album: String, durationSec: Double, art: String): MediaMetadata {
    val builder = MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
    if (durationSec > 0) builder.setDurationMs((durationSec * 1000).toLong())
    if (art.startsWith("http")) builder.setArtworkUri(Uri.parse(art))
    return builder.build()
  }

  private fun parseTrack(row: JSONObject): Track {
    return Track(
      id = row.optString("id"),
      title = row.optString("title").ifBlank { row.optString("file") },
      artist = artistsOf(row).ifBlank { "Unknown" },
      album = row.optString("album"),
      albumArtist = row.optString("album_artist"),
      albumId = row.optString("album_id"),
      artistId = row.optString("artist_id"),
      trackNumber = row.optInt("track_number"),
      year = row.optString("year"),
      duration = row.optDouble("duration"),
      hasCover = row.optBoolean("has_cover"),
      explicit = row.optBoolean("explicit"),
      added = row.optLong("added"),
      genre = row.optString("genre"),
    )
  }

  private fun parsePlaylist(row: JSONObject): Playlist {
    val ids = row.optJSONArray("track_ids") ?: JSONArray()
    val trackIds = ArrayList<String>(ids.length())
    for (i in 0 until ids.length()) {
      val id = ids.optString(i)
      if (id.isNotBlank()) trackIds.add(id)
    }
    return Playlist(
      name = row.optString("name"),
      liked = row.optBoolean("liked"),
      manual = row.optBoolean("manual"),
      count = row.optInt("count", trackIds.size),
      cover = row.optString("cover"),
      trackIds = trackIds,
      owner = row.optString("owner"),
      visibility = row.optString("visibility"),
      mine = row.optBoolean("mine"),
      followed = row.optBoolean("followed"),
      canEdit = row.optBoolean("can_edit_tracks"),
    )
  }

  private fun parseHits(rows: JSONArray): List<Hit> {
    val out = ArrayList<Hit>(rows.length())
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      val url = row.optString("url")
      val songId = row.optString("song_id").ifBlank { row.optString("youtube_id") }
      val explicitVideo = row.optString("youtube_id")
      out.add(
        Hit(
          name = row.optString("name").ifBlank { row.optString("title") },
          artists = artistsOf(row),
          album = row.optString("album_name").ifBlank { row.optString("album") },
          cover = row.optString("cover_url"),
          duration = row.optInt("duration"),
          url = url,
          source = row.optString("source"),
          songId = songId,
          videoId = explicitVideo.ifBlank { Catalog.videoId(songId, url) },
          raw = row.toString(),
        ),
      )
    }
    return out
  }

  private fun parseCards(rows: JSONArray, idKey: String, titleKey: String, subKey: String): List<Card> {
    val out = ArrayList<Card>(rows.length())
    for (i in 0 until rows.length()) {
      val row = rows.optJSONObject(i) ?: continue
      val sub = if (subKey == "fans") {
        val fans = row.optLong("fans")
        if (fans > 0) "$fans fans" else ""
      } else {
        row.optString(subKey)
      }
      out.add(
        Card(
          id = row.optString(idKey),
          title = row.optString(titleKey),
          subtitle = sub,
          cover = row.optString("cover_url"),
          url = row.optString("url"),
        ),
      )
    }
    return out
  }

  private fun artistsOf(row: JSONObject): String {
    if (!row.has("artists")) return row.optString("artist")
    when (val value = row.get("artists")) {
      is String -> return value
      is JSONArray -> {
        val names = ArrayList<String>()
        for (i in 0 until value.length()) {
          when (val item = value.get(i)) {
            is String -> if (item.isNotBlank()) names.add(item)
            is JSONObject -> {
              val name = item.optString("name")
              if (name.isNotBlank()) names.add(name)
            }
          }
        }
        if (names.isNotEmpty()) return names.joinToString(", ")
      }
    }
    return row.optString("artist")
  }

  private fun get(path: String, query: Map<String, String> = emptyMap()): String {
    return call(Request.Builder().url(url(path, query)).get())
  }

  private fun post(path: String, body: String, query: Map<String, String> = emptyMap(), method: String = "POST"): String {
    val request = Request.Builder().url(url(path, query))
    val payload = body.toRequestBody(jsonType)
    when (method) {
      "PUT" -> request.put(payload)
      else -> request.post(payload)
    }
    return call(request)
  }

  private fun delete(path: String, body: String): String {
    return call(Request.Builder().url(url(path)).delete(body.toRequestBody(jsonType)))
  }

  private fun url(path: String, query: Map<String, String> = emptyMap()) = buildUrl(store.baseUrl(), path, query)

  private fun call(builder: Request.Builder): String {
    val token = store.token()
    builder.header("Accept", "application/json")
    builder.header("User-Agent", "LaunchPlay/1.0")
    if (token.isNotBlank()) builder.header("Authorization", "Bearer $token")
    http.newCall(builder.build()).execute().use { response ->
      val text = response.body?.string().orEmpty()
      if (response.code == 401 && token.isNotBlank()) {
        store.clearToken()
      }
      if (!response.isSuccessful) {
        throw ApiException(response.code, snippet(text).ifBlank { "HTTP ${response.code}" })
      }
      return text.ifBlank { "{}" }
    }
  }

  private fun snippet(text: String): String {
    val trimmed = text.replace('\n', ' ').trim()
    if (trimmed.length <= 180) return trimmed
    return trimmed.take(180)
  }

  companion object {
    fun buildUrl(base: String, path: String, query: Map<String, String> = emptyMap()): okhttp3.HttpUrl {
      val root = if (base.endsWith("/")) base.dropLast(1) else base
      val built = (root + path).toHttpUrl().newBuilder()
      query.forEach { (key, value) -> built.addQueryParameter(key, value) }
      return built.build()
    }
  }
}

data class ChartBundle(
  val tracks: List<Hit>,
  val albums: List<Card>,
  val artists: List<Card>,
  val playlists: List<Card>,
)

data class ResolvedLink(
  val kind: String,
  val name: String,
  val subtitle: String,
  val cover: String,
  val hits: List<Hit>,
)
