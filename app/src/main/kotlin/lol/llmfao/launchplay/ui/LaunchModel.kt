package lol.llmfao.launchplay.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lol.llmfao.launchplay.data.Catalog
import lol.llmfao.launchplay.data.DowntifyClient
import lol.llmfao.launchplay.data.Hit
import lol.llmfao.launchplay.data.Net
import lol.llmfao.launchplay.data.Playlist
import lol.llmfao.launchplay.data.PodcastHit
import lol.llmfao.launchplay.data.Quality
import lol.llmfao.launchplay.data.SessionStore
import lol.llmfao.launchplay.data.ShowRow
import lol.llmfao.launchplay.data.Track
import lol.llmfao.launchplay.player.LiveBus
import lol.llmfao.launchplay.ui.theme.PaletteState

class LaunchModel(app: Application) : AndroidViewModel(app) {
  private val store = SessionStore(app)
  private val client = DowntifyClient(store, Net.http)
  private val _state = MutableStateFlow(
    AppState(
      baseUrl = store.baseUrl(),
      quality = store.quality(),
      skin = store.skin(),
      paired = store.token().isNotBlank(),
    ),
  )
  val state = _state.asStateFlow()
  private val _plays = MutableSharedFlow<PlayLoad>(extraBufferCapacity = 1)
  val plays = _plays.asSharedFlow()

  init {
    PaletteState.apply(store.skin())
    val saved = store.baseUrl()
    if (saved.isNotBlank()) viewModelScope.launch { connect(saved) }
    viewModelScope.launch {
      LiveBus.events.collect { event ->
        when {
          event == "library_changed" -> quiet { refreshLibrary() }
          event == "playlists_changed" -> quiet { refreshPlaylists() }
          event == "likes" -> quiet { refreshLikes() }
          event == "queue_reload" -> quiet { refreshJobs() }
          event == "podcasts" -> quiet { refreshShows() }
          event.startsWith("transferred:") ->
            edit { it.copy(notice = "Playback moved to " + event.removePrefix("transferred:")) }
        }
      }
    }
  }

  fun setTab(tab: Tab) {
    edit { it.copy(tab = tab, stack = emptyList(), focus = null, error = "") }
    when (tab) {
      Tab.Server -> loadDevices()
      Tab.Queue -> viewModelScope.launch(Dispatchers.IO) { quiet { refreshJobs() } }
      Tab.Podcasts -> viewModelScope.launch(Dispatchers.IO) { quiet { refreshShows() } }
      else -> Unit
    }
  }

  fun setLibraryMode(mode: String) {
    edit { it.copy(libraryMode = mode) }
  }

  fun setGenre(genre: String) {
    edit { it.copy(genre = genre.trim()) }
  }

  fun setSkin(id: String) {
    val saved = PaletteState.apply(id)
    store.setSkin(saved)
    edit { it.copy(skin = saved) }
  }

  fun back() {
    val stack = _state.value.stack
    if (stack.isEmpty()) return
    val next = stack.dropLast(1)
    val focus = when (val page = next.lastOrNull()) {
      is Page.Album -> albumFocus(page.id)
      is Page.Artist -> artistFocus(page.id)
      is Page.ListPage -> playlistFocus(page.name)
      is Page.Hits -> page.focus
      is Page.Show -> _state.value.focus
      Page.Player -> focusFor(next.dropLast(1).lastOrNull()) ?: _state.value.focus
      null -> null
    }
    edit { it.copy(stack = next, focus = if (next.isEmpty()) null else focus, lyrics = "") }
  }

  fun dismiss() {
    edit { it.copy(error = "", notice = "") }
  }

  fun connect(url: String) {
    viewModelScope.launch(Dispatchers.IO) {
      edit { it.copy(busy = "Checking server", error = "", baseUrl = url.trim()) }
      try {
        store.setBaseUrl(url)
        val info = client.serverInfo()
        if (info.optString("product") != "Downtify") error("That address is not Downtify")
        val status = client.authStatus()
        val user = status.optJSONObject("user")?.optString("username").orEmpty()
        edit {
          it.copy(
            serverName = info.optString("name"),
            version = info.optString("version"),
            username = user,
            authDisabled = status.optBoolean("auth_disabled"),
            paired = store.token().isNotBlank(),
            baseUrl = store.baseUrl(),
            busy = "Loading library",
          )
        }
        refreshLibrary()
        refreshPlaylists()
        refreshLikes()
        val chart = runCatching { client.chart() }.getOrNull()
        val shows = runCatching { client.shows() }.getOrDefault(emptyList())
        edit {
          it.copy(
            busy = "",
            chartTracks = chart?.tracks ?: it.chartTracks,
            chartAlbums = chart?.albums ?: it.chartAlbums,
            chartArtists = chart?.artists ?: it.chartArtists,
            chartLists = chart?.playlists ?: it.chartLists,
            shows = shows,
          )
        }
      } catch (e: Exception) {
        edit { it.copy(busy = "", error = e.message ?: "Could not reach the server") }
      }
    }
  }

  fun pair(code: String) {
    io("Pairing") {
      val result = client.pair(code, android.os.Build.MODEL ?: "Android")
      store.setToken(result.token)
      edit { it.copy(paired = true, username = result.username, notice = "Paired as ${result.username}") }
    }
  }

  fun forget() {
    store.clearToken()
    edit { it.copy(paired = false, notice = "Device token cleared") }
  }

  fun setQuality(mode: String) {
    store.setQuality(mode)
    edit { it.copy(quality = mode) }
  }

  fun onQuery(query: String) {
    edit { it.copy(query = query, libraryHits = Catalog.filterTracks(it.tracks, query)) }
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
      edit { it.copy(songHits = emptyList(), albumHits = emptyList(), artistHits = emptyList(), linkTitle = "") }
      return
    }
    searchJob = viewModelScope.launch(Dispatchers.IO) {
      kotlinx.coroutines.delay(320)
      try {
        if (Catalog.isLink(trimmed)) {
          val resolved = client.resolve(trimmed)
          edit {
            it.copy(
              linkTitle = resolved.name,
              songHits = resolved.hits,
              albumHits = emptyList(),
              artistHits = emptyList(),
              error = "",
            )
          }
          return@launch
        }
        val songs = runCatching { client.searchSongs(trimmed) }.getOrDefault(emptyList())
        val finder = runCatching { client.finder(trimmed) }.getOrNull()
        edit {
          it.copy(
            linkTitle = "",
            songHits = songs,
            albumHits = finder?.second ?: emptyList(),
            artistHits = finder?.third ?: emptyList(),
            error = "",
          )
        }
      } catch (e: Exception) {
        edit { it.copy(error = e.message ?: "Search failed") }
      }
    }
  }

  private var searchJob: kotlinx.coroutines.Job? = null

  fun openAlbum(id: String) {
    val focus = albumFocus(id) ?: return
    edit { it.copy(stack = it.stack + Page.Album(id), focus = focus) }
  }

  fun openArtist(id: String) {
    val focus = artistFocus(id) ?: return
    edit { it.copy(stack = it.stack + Page.Artist(id), focus = focus) }
  }

  fun openPlaylist(name: String) {
    val focus = playlistFocus(name) ?: return
    edit { it.copy(stack = it.stack + Page.ListPage(name), focus = focus) }
  }

  fun openPlayer() {
    if (_state.value.stack.lastOrNull() is Page.Player) return
    edit { it.copy(stack = it.stack + Page.Player) }
  }

  fun openRemoteAlbum(id: String) {
    io("Album") {
      val resolved = client.finderAlbum(id)
      pushHits(resolved.name, resolved.subtitle, resolved.hits, resolved.cover)
    }
  }

  fun openCard(url: String, title: String) {
    if (url.isBlank()) return
    io("Opening") {
      val resolved = client.resolve(url)
      pushHits(resolved.name.ifBlank { title }, resolved.subtitle, resolved.hits, resolved.cover)
    }
  }

  fun loadTopSongs() {
    val name = _state.value.focus?.title ?: return
    io("Top songs") {
      val hits = client.topSongsByName(name)
      edit { it.copy(focus = it.focus?.copy(hits = hits)) }
    }
  }

  fun playTracks(tracks: List<Track>, index: Int) {
    if (tracks.isEmpty()) return
    val opus = Quality.opus(getApplication(), store.quality())
    val items = tracks.map { client.mediaForTrack(it, opus) }
    _plays.tryEmit(PlayLoad(items, index.coerceIn(0, items.lastIndex)))
  }

  fun playHits(hits: List<Hit>, index: Int) {
    viewModelScope.launch(Dispatchers.IO) {
      edit { it.copy(busy = "Finding audio", error = "") }
      val chosen = hits.getOrNull(index)
      if (chosen == null) {
        edit { it.copy(busy = "", error = "Nothing to play") }
        return@launch
      }
      val ready = client.matchVideo(chosen)
      val first = ready?.let { client.mediaForHit(it) }
      if (first == null) {
        edit { it.copy(busy = "", error = "No playable audio for that song") }
        return@launch
      }
      val rest = hits.mapIndexedNotNull { i, hit ->
        if (i == index || hit.videoId.isBlank()) null else client.mediaForHit(hit)
      }
      _plays.tryEmit(PlayLoad(listOf(first) + rest, 0))
      edit { it.copy(busy = "") }
    }
  }

  fun playAllHits(hits: List<Hit>) {
    viewModelScope.launch(Dispatchers.IO) {
      edit { it.copy(busy = "Building queue", error = "") }
      val items = ArrayList<androidx.media3.common.MediaItem>()
      for (hit in hits.take(12)) {
        val ready = client.matchVideo(hit) ?: continue
        val item = client.mediaForHit(ready) ?: continue
        items.add(item)
      }
      if (items.isEmpty()) edit { it.copy(busy = "", error = "No playable audio in that list") }
      else {
        _plays.tryEmit(PlayLoad(items, 0))
        edit { it.copy(busy = "") }
      }
    }
  }

  fun playEpisode(id: Int) {
    val episode = _state.value.episodes.find { it.id == id } ?: return
    _plays.tryEmit(PlayLoad(listOf(client.mediaForEpisode(episode)), 0))
  }

  fun toggleLike(trackId: String) {
    val liked = trackId in _state.value.likes
    viewModelScope.launch(Dispatchers.IO) {
      try {
        client.setLiked(trackId, !liked)
        edit { it.copy(likes = if (liked) it.likes - trackId else it.likes + trackId) }
        quiet { refreshPlaylists() }
      } catch (e: Exception) {
        edit { it.copy(error = e.message ?: "Like failed") }
      }
    }
  }

  fun createPlaylist(name: String) {
    io("Creating playlist") {
      client.createPlaylist(name.trim())
      refreshPlaylists()
      edit { it.copy(notice = "Created $name") }
    }
  }

  fun renamePlaylist(name: String, newName: String) {
    io("Renaming") {
      client.renamePlaylist(name, newName.trim())
      refreshPlaylists()
      val focus = playlistFocus(newName.trim())
      edit { it.copy(focus = focus, notice = "Renamed") }
    }
  }

  fun deletePlaylist(name: String) {
    io("Deleting") {
      client.deletePlaylist(name)
      refreshPlaylists()
      edit { it.copy(stack = it.stack.dropLast(1), focus = null, notice = "Deleted $name") }
    }
  }

  fun addToPlaylist(name: String, trackId: String) {
    io("Adding") {
      client.addTracks(name, listOf(trackId))
      refreshPlaylists()
      edit { it.copy(notice = "Added to $name") }
    }
  }

  fun removeFromPlaylist(name: String, trackId: String) {
    io("Removing") {
      client.removeTracks(name, listOf(trackId))
      refreshPlaylists()
      edit { it.copy(focus = playlistFocus(name)) }
    }
  }

  fun follow(name: String, on: Boolean) {
    io(if (on) "Following" else "Unfollowing") {
      client.follow(name, on)
      refreshPlaylists()
      edit { it.copy(focus = playlistFocus(name)) }
    }
  }

  fun saveHits(hits: List<Hit>) {
    io("Queueing download") {
      val raw = hits.map { it.raw }.filter { it.isNotBlank() }
      if (raw.isEmpty()) error("Nothing to download")
      client.downloadSongs(raw)
      edit { it.copy(notice = "Queued ${raw.size} download${if (raw.size == 1) "" else "s"}") }
    }
  }

  fun saveAlbumUrl(url: String) {
    io("Queueing album") {
      if (url.contains("music.youtube.com") || url.contains("youtube.com")) client.downloadAlbum(url)
      else {
        val resolved = client.resolve(url)
        val raw = resolved.hits.map { it.raw }.filter { it.isNotBlank() }
        if (raw.isEmpty()) error("That link has no tracks")
        client.downloadSongs(raw)
      }
      edit { it.copy(notice = "Download queued") }
    }
  }

  fun radio(artist: String, title: String) {
    io("Radio") {
      val hits = client.similar(artist, title)
      if (hits.isEmpty()) error("No similar tracks")
      pushHits("Radio", "$artist — $title", hits, hits.first().cover)
    }
  }

  fun loadLyrics(mediaId: String) {
    if (!mediaId.startsWith("lib:")) {
      edit { it.copy(lyrics = "") }
      return
    }
    val id = mediaId.removePrefix("lib:")
    viewModelScope.launch(Dispatchers.IO) {
      val text = runCatching { client.lyrics(id) }.getOrDefault("")
      edit { it.copy(lyrics = text) }
    }
  }

  fun searchPodcasts(query: String) {
    io("Podcasts") {
      val rows = client.searchPodcasts(query)
      edit { it.copy(podcastResults = rows) }
    }
  }

  fun subscribe(hit: PodcastHit) {
    io("Subscribe") {
      client.subscribe(hit)
      refreshShows()
      edit { it.copy(notice = "Subscribed to ${hit.name}") }
    }
  }

  fun openShow(show: ShowRow) {
    io("Episodes") {
      val rows = client.episodes(show.id)
      edit {
        it.copy(
          stack = it.stack + Page.Show(show.id),
          episodes = rows,
          focus = Focus(show.name, show.author, show.artwork, kind = "show"),
        )
      }
    }
  }

  fun loadDevices() {
    viewModelScope.launch(Dispatchers.IO) {
      val rows = runCatching { client.sessions(store.playerId()) }.getOrDefault(emptyList())
      edit { it.copy(devices = rows) }
    }
  }

  fun continueDevice(id: String) {
    val device = _state.value.devices.find { it.id == id } ?: return
    val byId = _state.value.tracks.associateBy { it.id }
    val tracks = device.trackIds.mapNotNull { byId[it] }
    if (tracks.isEmpty()) {
      edit { it.copy(error = "That queue is not in the library yet") }
      return
    }
    val opus = Quality.opus(getApplication(), store.quality())
    val items = tracks.map { client.mediaForTrack(it, opus) }
    val index = device.index.coerceIn(0, items.lastIndex)
    _plays.tryEmit(PlayLoad(items, index, (device.position * 1000).toLong()))
    viewModelScope.launch(Dispatchers.IO) { runCatching { client.transfer(device.id) } }
  }

  fun cover(trackId: String): String = Catalog.coverUrl(store.baseUrl(), trackId, 300)

  fun playlistArt(playlist: Playlist): String {
    if (playlist.cover.startsWith("http")) return playlist.cover
    if (playlist.cover.isNotBlank()) {
      val file = URLEncoder.encode(playlist.cover, "UTF-8")
      return store.baseUrl().trimEnd('/') + "/playlist-cover?file=$file"
    }
    val id = playlist.trackIds.firstOrNull() ?: return ""
    return cover(id)
  }

  private fun albumFocus(id: String): Focus? {
    val album = _state.value.albums.find { it.id == id } ?: return null
    return Focus(album.title, album.artist, cover(album.coverId), album.tracks, kind = "album")
  }

  private fun artistFocus(id: String): Focus? {
    val artist = _state.value.artists.find { it.id == id } ?: return null
    return Focus(artist.name, "${artist.tracks.size} songs", cover(artist.coverId), artist.tracks, kind = "artist")
  }

  private fun playlistFocus(name: String): Focus? {
    val playlist = _state.value.playlists.find { it.name == name } ?: return null
    val byId = _state.value.tracks.associateBy { it.id }
    val tracks = playlist.trackIds.mapNotNull { byId[it] }
    return Focus(playlist.name, playlist.owner.ifBlank { "${tracks.size} songs" }, playlistArt(playlist), tracks, playlist = playlist, kind = "playlist")
  }

  private fun focusFor(page: Page?): Focus? {
    return when (page) {
      is Page.Album -> albumFocus(page.id)
      is Page.Artist -> artistFocus(page.id)
      is Page.ListPage -> playlistFocus(page.name)
      is Page.Hits -> page.focus
      else -> null
    }
  }

  private fun pushHits(title: String, subtitle: String, hits: List<Hit>, cover: String) {
    val focus = Focus(title, subtitle, cover, hits = hits, kind = "hits")
    edit { it.copy(stack = it.stack + Page.Hits(focus), focus = focus) }
  }

  private suspend fun refreshLibrary() {
    val tracks = client.library()
    edit {
      it.copy(
        tracks = tracks,
        albums = Catalog.albumsOf(tracks),
        artists = Catalog.artistsOf(tracks),
        recent = Catalog.recent(tracks),
        libraryHits = Catalog.filterTracks(tracks, it.query),
      )
    }
  }

  private suspend fun refreshPlaylists() {
    val rows = client.playlists()
    edit { it.copy(playlists = rows) }
  }

  private suspend fun refreshLikes() {
    val ids = client.likes()
    edit { it.copy(likes = ids) }
  }

  private suspend fun refreshJobs() {
    val rows = client.queueJobs()
    edit { it.copy(jobs = rows) }
  }

  private suspend fun refreshShows() {
    val rows = client.shows()
    edit { it.copy(shows = rows) }
  }

  private fun io(label: String, block: suspend () -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      edit { it.copy(busy = label, error = "") }
      try {
        block()
        edit { it.copy(busy = "") }
      } catch (e: Exception) {
        edit { it.copy(busy = "", error = e.message ?: "Request failed") }
      }
    }
  }

  private suspend fun quiet(block: suspend () -> Unit) {
    try {
      block()
    } catch (_: Exception) {
    }
  }

  private fun edit(block: (AppState) -> AppState) {
    _state.update(block)
  }
}
