package lol.llmfao.launchplay.player

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import lol.llmfao.launchplay.data.DowntifyClient
import lol.llmfao.launchplay.data.Net
import lol.llmfao.launchplay.data.Quality
import lol.llmfao.launchplay.data.SessionBus
import lol.llmfao.launchplay.data.SessionStore
import lol.llmfao.launchplay.data.Track
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

class PlaybackService : MediaSessionService() {
  private lateinit var store: SessionStore
  private lateinit var client: DowntifyClient
  private lateinit var player: ExoPlayer
  private var session: MediaSession? = null
  private var socket: WebSocket? = null
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val main = Handler(Looper.getMainLooper())
  private var listened = false
  private var playId = UUID.randomUUID().toString()
  private var lastReport = 0L
  private var retryMs = 5_000L
  private var socketJob: Job? = null

  override fun onCreate() {
    super.onCreate()
    store = SessionStore(this)
    client = DowntifyClient(store, Net.http)
    player = ExoPlayer.Builder(this)
      .setAudioAttributes(
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
        true,
      )
      .setMediaSourceFactory(DefaultMediaSourceFactory(AuthSource(store)))
      .build()
    player.addListener(object : Player.Listener {
      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        listened = false
        playId = UUID.randomUUID().toString()
        reportNow()
        prefetchNext()
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        reportNow()
      }
    })
    session = MediaSession.Builder(this, player).setId(store.playerId()).build()
    scope.launch {
      while (isActive) {
        delay(5_000)
        tickListen()
        if (android.os.SystemClock.elapsedRealtime() - lastReport > 30_000) reportNow()
      }
    }
    scope.launch {
      SessionBus.ticks.collect { openSocket() }
    }
    openSocket()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

  override fun onDestroy() {
    socket?.cancel()
    socket = null
    scope.cancel()
    session?.release()
    session = null
    player.release()
    super.onDestroy()
  }

  private fun openSocket() {
    socketJob?.cancel()
    socket?.cancel()
    val base = store.baseUrl()
    if (!base.startsWith("http")) return
    val ws = when {
      base.startsWith("https://") -> "wss://" + base.removePrefix("https://").trimEnd('/')
      else -> "ws://" + base.removePrefix("http://").trimEnd('/')
    } + "/api/ws?client_id=" + Uri.encode(store.playerId())
    val builder = Request.Builder().url(ws).header("User-Agent", "LaunchPlay/1.0")
    val token = store.token()
    if (token.isNotBlank()) builder.header("Authorization", "Bearer $token")
    socket = Net.sockets.newWebSocket(builder.build(), object : WebSocketListener() {
      override fun onOpen(webSocket: WebSocket, response: Response) {
        retryMs = 5_000
      }

      override fun onMessage(webSocket: WebSocket, text: String) {
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (val type = obj.optString("type")) {
          "library_changed", "playlists_changed", "likes", "queue_reload", "podcasts" -> LiveBus.events.tryEmit(type)
          "playback_transferred" -> if (obj.optString("player") == store.playerId()) {
            main.post { player.pause() }
            LiveBus.events.tryEmit("transferred:" + obj.optString("to"))
          }
          "playback_command" -> if (obj.optString("player") == store.playerId()) command(obj)
        }
      }

      override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
        socketJob = scope.launch {
          delay(retryMs)
          retryMs = (retryMs * 2).coerceAtMost(30_000)
          if (isActive) openSocket()
        }
      }
    })
  }

  private fun command(obj: JSONObject) {
    main.post {
      when (obj.optString("action")) {
        "play" -> player.play()
        "pause" -> player.pause()
        "next" -> if (player.hasNextMediaItem()) player.seekToNextMediaItem()
        "previous" -> if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        "seek" -> player.seekTo((obj.optDouble("position") * 1000).toLong())
        "volume" -> {
          val level = obj.optDouble("level", -1.0)
          if (level in 0.0..1.0) player.volume = level.toFloat()
        }
        "load" -> load(obj)
      }
      reportNow()
    }
  }

  private fun load(obj: JSONObject) {
    val queue = obj.optJSONObject("queue") ?: return
    val items = queue.optJSONArray("items") ?: JSONArray()
    val media = ArrayList<MediaItem>()
    val opus = Quality.opus(this, store.quality())
    for (i in 0 until items.length()) {
      val row = items.optJSONObject(i) ?: continue
      val id = row.optString("track_id")
      if (id.isBlank()) continue
      val track = Track(
        id = id,
        title = row.optString("title"),
        artist = row.optString("artist"),
        album = row.optString("album"),
        albumArtist = "",
        albumId = "",
        artistId = "",
        trackNumber = 0,
        year = "",
        duration = row.optDouble("duration"),
        hasCover = true,
        explicit = false,
        added = 0,
        genre = "",
      )
      media.add(client.mediaForTrack(track, opus))
    }
    if (media.isEmpty()) return
    val index = queue.optInt("index").coerceIn(0, media.lastIndex)
    val position = (obj.optDouble("position") * 1000).toLong()
    player.setMediaItems(media, index, position)
    player.prepare()
    player.play()
  }

  private fun prefetchNext() {
    val index = player.currentMediaItemIndex
    if (index < 0 || index + 1 >= player.mediaItemCount) return
    val next = player.getMediaItemAt(index + 1).mediaId
    if (!next.startsWith("yt:")) return
    val video = next.removePrefix("yt:")
    scope.launch(Dispatchers.IO) { runCatching { client.prefetch(video) } }
  }

  private fun tickListen() {
    if (listened || !player.isPlaying) return
    val pos = player.currentPosition
    val dur = player.duration
    val half = dur > 0 && pos > dur / 2
    if (pos < 240_000 && !half) return
    listened = true
    val mediaId = player.currentMediaItem?.mediaId.orEmpty()
    if (!mediaId.startsWith("lib:")) return
    val trackId = mediaId.removePrefix("lib:")
    val id = playId
    scope.launch(Dispatchers.IO) {
      runCatching { client.reportListen(trackId, id, Instant.now().toString()) }
    }
  }

  private fun reportNow() {
    lastReport = android.os.SystemClock.elapsedRealtime()
    val item = player.currentMediaItem
    val state = when {
      item == null -> "stopped"
      player.isPlaying -> "playing"
      else -> "paused"
    }
    val meta = player.mediaMetadata
    val track = JSONObject()
    if (item != null) {
      val mediaId = item.mediaId
      if (mediaId.startsWith("lib:")) track.put("track_id", mediaId.removePrefix("lib:"))
      track.put("title", meta.title?.toString().orEmpty())
      track.put("artist", meta.artist?.toString().orEmpty())
      track.put("album", meta.albumTitle?.toString().orEmpty())
      if (player.duration > 0) track.put("duration", player.duration / 1000.0)
    }
    val position = player.currentPosition.coerceAtLeast(0) / 1000
    val volume = player.volume
    val playerId = store.playerId()
    scope.launch(Dispatchers.IO) {
      runCatching { client.reportPlayback(playerId, state, track, position, volume) }
    }
  }
}

private class AuthSource(private val store: SessionStore) : DataSource.Factory {
  override fun createDataSource(): DataSource {
    val factory = DefaultHttpDataSource.Factory()
      .setUserAgent("LaunchPlay/1.0")
      .setConnectTimeoutMs(20_000)
      .setReadTimeoutMs(90_000)
      .setAllowCrossProtocolRedirects(true)
    val token = store.token()
    if (token.isNotBlank()) factory.setDefaultRequestProperties(mapOf("Authorization" to "Bearer $token"))
    return factory.createDataSource()
  }
}
