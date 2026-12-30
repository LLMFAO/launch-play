package lol.llmfao.launchplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import lol.llmfao.launchplay.data.Album
import lol.llmfao.launchplay.data.Artist
import lol.llmfao.launchplay.data.Card
import lol.llmfao.launchplay.data.Catalog
import lol.llmfao.launchplay.data.Hit
import lol.llmfao.launchplay.data.Playlist
import lol.llmfao.launchplay.data.Track
import lol.llmfao.launchplay.player.PlayerHub
import lol.llmfao.launchplay.player.PlayerSnap
import lol.llmfao.launchplay.ui.theme.Accent
import lol.llmfao.launchplay.ui.theme.Display
import lol.llmfao.launchplay.ui.theme.Ink
import lol.llmfao.launchplay.ui.theme.PaletteState
import lol.llmfao.launchplay.ui.theme.Mist
import lol.llmfao.launchplay.ui.theme.Live
import lol.llmfao.launchplay.ui.theme.Mono
import lol.llmfao.launchplay.ui.theme.Muted
import lol.llmfao.launchplay.ui.theme.Paper

@Composable
fun LaunchApp(model: LaunchModel) {
  val state by model.state.collectAsState()
  val snap by PlayerHub.snap.collectAsState()
  val page = state.stack.lastOrNull()
  Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().imePadding()) {
    Wordmark(page != null, model)
    Banner(state, model::dismiss)
    if (snap.title.isNotBlank()) {
      TransportDock(snap)
      if (page !is Page.Player) NowCard(snap, model::openPlayer)
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
      when {
        page is Page.Player -> PlayerPage(state, snap, model)
        page is Page.Show -> ShowPage(state, model)
        state.focus != null && page != null -> DetailPage(state, model)
        else -> when (state.tab) {
          Tab.Home -> HomePage(state, model)
          Tab.Search -> SearchPage(state, model)
          Tab.Library -> LibraryPage(state, model)
          Tab.Podcasts -> PodcastPage(state, model)
          Tab.Queue -> QueuePage(state)
          Tab.Server -> ServerPage(state, model)
        }
      }
    }
    TabStrip(state.tab, model::setTab)
  }
}

@Composable
private fun Wordmark(canBack: Boolean, model: LaunchModel) {
  Row(
    Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
      Text("LAUNCH", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink)
      Text(
        "PLAY",
        modifier = Modifier.background(Accent).padding(horizontal = 6.dp, vertical = 2.dp),
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = if (PaletteState.active.invertOn) Paper else Ink,
      )
    }
    if (canBack) Pill("BACK", onClick = model::back)
  }
}

@Composable
private fun Banner(state: AppState, dismiss: () -> Unit) {
  Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    if (state.busy.isNotBlank()) {
      Text(
        state.busy.uppercase(),
        modifier = Modifier.background(Accent).padding(8.dp),
        fontFamily = Mono,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        color = if (PaletteState.active.invertOn) Paper else Ink,
      )
    }
    if (state.error.isNotBlank()) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(state.error, modifier = Modifier.weight(1f), fontFamily = Display, color = Ink)
        Pill("OK", onClick = dismiss)
      }
    } else if (state.notice.isNotBlank()) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(state.notice, modifier = Modifier.weight(1f), fontFamily = Display, color = Live)
        Pill("OK", onClick = dismiss)
      }
    }
  }
}

@Composable
private fun TransportDock(snap: PlayerSnap) {
  Row(
    Modifier.fillMaxWidth().height(76.dp).background(Paper),
    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Key(Marks.Previous, "Previous", size = 44.dp) { PlayerHub.controller?.seekToPrevious() }
    Key(if (snap.playing) Marks.Pause else Marks.Play, if (snap.playing) "Pause" else "Play", size = 60.dp) { togglePlay() }
    Key(Marks.Next, "Next", size = 44.dp) { PlayerHub.controller?.seekToNext() }
    Key(Marks.Shuffle, "Shuffle", snap.shuffle, size = 44.dp) {
      val player = PlayerHub.controller ?: return@Key
      player.shuffleModeEnabled = !player.shuffleModeEnabled
    }
    Key(repeatIcon(snap.repeat), repeatLabel(snap.repeat), snap.repeat != Player.REPEAT_MODE_OFF, size = 44.dp) {
      val player = PlayerHub.controller ?: return@Key
      player.repeatMode = when (player.repeatMode) {
        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
        else -> Player.REPEAT_MODE_OFF
      }
    }
  }
}

@Composable
private fun NowCard(snap: PlayerSnap, onOpen: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().height(56.dp).background(Paper).clickable(onClick = onOpen),
    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Cover(snap.art, Modifier.size(44.dp), snap.title)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(snap.title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Ink, textAlign = TextAlign.Center)
      Text(snap.artist, fontFamily = Display, fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
  }
}

@Composable
private fun TabStrip(tab: Tab, onTab: (Tab) -> Unit) {
  Column {
    Box(Modifier.fillMaxWidth().height(if (PaletteState.active.hardShadow) 2.dp else 1.dp).background(Ink))
    PillRow {
      Tab.entries.forEach { item ->
        Pill(tabLabel(item), item == tab) { onTab(item) }
      }
    }
    Box(Modifier.navigationBarsPadding())
  }
}

private fun tabLabel(tab: Tab): String = when (tab) {
  Tab.Home -> "Home"
  Tab.Search -> "Search"
  Tab.Library -> "Library"
  Tab.Podcasts -> "Pods"
  Tab.Queue -> "Queue"
  Tab.Server -> "Server"
}

@Composable
private fun HomePage(state: AppState, model: LaunchModel) {
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Text("${state.tracks.size} songs on ${state.serverName.ifBlank { "Downtify" }}", fontFamily = Display, color = Muted, fontSize = 13.sp)
    }
    if (state.recent.isNotEmpty()) {
      item { Eyebrow("Recent") }
      item { TrackRail(state.recent, model) }
    }
    if (state.chartTracks.isNotEmpty()) {
      item { Eyebrow("Charts") }
      itemsIndexed(state.chartTracks, key = { i, hit -> "c$i:${hit.songId}:${hit.name}" }) { index, hit ->
        HitLine(hit) { model.playHits(state.chartTracks, index) }
      }
    }
    if (state.chartAlbums.isNotEmpty()) {
      item { Eyebrow("Chart albums") }
      item { CardRail(state.chartAlbums) { openCard(model, it) } }
    }
    if (state.chartArtists.isNotEmpty()) {
      item { Eyebrow("Chart artists") }
      item { CardRail(state.chartArtists) { openCard(model, it) } }
    }
    if (state.chartLists.isNotEmpty()) {
      item { Eyebrow("Chart playlists") }
      item { CardRail(state.chartLists) { openCard(model, it) } }
    }
  }
}

@Composable
private fun TrackRail(tracks: List<Track>, model: LaunchModel) {
  LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
    items(tracks, key = { it.id }) { track ->
      Column(Modifier.width(124.dp).clickable { model.playTracks(listOf(track), 0) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Cover(model.cover(track.id), Modifier.size(124.dp), track.title)
        Text(track.title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

@Composable
private fun CardRail(cards: List<Card>, onOpen: (Card) -> Unit) {
  LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
    itemsIndexed(cards, key = { i, card -> "$i:${card.id}:${card.title}" }) { _, card ->
      Column(Modifier.width(124.dp).clickable { onOpen(card) }, horizontalAlignment = Alignment.CenterHorizontally) {
        Cover(card.cover, Modifier.size(124.dp), card.title)
        Text(card.title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(card.subtitle, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

private fun openCard(model: LaunchModel, card: Card) {
  if (card.url.isNotBlank()) model.openCard(card.url, card.title) else model.openRemoteAlbum(card.id)
}

@Composable
private fun SearchPage(state: AppState, model: LaunchModel) {
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item { InkField(state.query, model::onQuery, "Song, artist, or Spotify link") }
    if (state.linkTitle.isNotBlank()) item { Eyebrow(state.linkTitle) }
    if (state.libraryHits.isNotEmpty()) {
      item { Eyebrow("In library") }
      itemsIndexed(state.libraryHits, key = { i, track -> "lib$i:${track.id}" }) { index, track ->
        TrackRow(
          title = track.title,
          artist = track.artist,
          cover = model.cover(track.id),
          meta = clockSeconds(track.duration),
          liked = track.id in state.likes,
          onClick = { model.playTracks(state.libraryHits, index) },
          onLike = { model.toggleLike(track.id) },
        )
      }
    }
    if (state.songHits.isNotEmpty()) {
      item {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Eyebrow("Results")
          Key(Marks.Play, "Play") { model.playAllHits(state.songHits) }
          Pill("SAVE") { model.saveHits(state.songHits) }
        }
      }
      itemsIndexed(state.songHits, key = { i, hit -> "s$i:${hit.songId}:${hit.name}" }) { index, hit ->
        HitLine(hit) { model.playHits(state.songHits, index) }
      }
    }
    if (state.albumHits.isNotEmpty()) {
      item { Eyebrow("Albums") }
      item { CardRail(state.albumHits) { openCard(model, it) } }
    }
    if (state.artistHits.isNotEmpty()) {
      item { Eyebrow("Artists") }
      item { CardRail(state.artistHits) { openCard(model, it) } }
    }
  }
}

@Composable
private fun LibraryPage(state: AppState, model: LaunchModel) {
  val songs = remember(state.tracks, state.genre) {
    if (state.genre.isEmpty()) state.tracks else state.tracks.filter { Catalog.matchesGenre(it, state.genre) }
  }
  val albums = remember(state.albums, songs, state.genre) {
    if (state.genre.isEmpty()) state.albums else Catalog.albumsOf(songs)
  }
  val artists = remember(state.artists, songs, state.genre) {
    if (state.genre.isEmpty()) state.artists else Catalog.artistsOf(songs)
  }
  val genres = remember(state.tracks, state.genre) {
    val top = Catalog.genreChoices(state.tracks)
    if (state.genre.isBlank() || top.any { Catalog.genreKey(it) == Catalog.genreKey(state.genre) }) top
    else listOf(state.genre) + top
  }
  Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PillRow {
      listOf("albums", "artists", "playlists", "songs").forEach { mode ->
        Pill(mode, state.libraryMode == mode) { model.setLibraryMode(mode) }
      }
    }
    if (state.libraryMode != "playlists") {
      PillRow {
        Pill("All", state.genre.isEmpty()) { model.setGenre("") }
        genres.forEach { genre ->
          Pill(genre, Catalog.genreKey(genre) == Catalog.genreKey(state.genre)) { model.setGenre(genre) }
        }
      }
    }
    when (state.libraryMode) {
      "artists" -> ArtistGrid(artists, model)
      "playlists" -> PlaylistList(state, model)
      "songs" -> SongList(songs, state, model)
      else -> AlbumGrid(albums, model)
    }
  }
}

@Composable
private fun AlbumGrid(albums: List<Album>, model: LaunchModel) {
  LazyVerticalGrid(GridCells.Adaptive(148.dp), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    gridItems(albums, key = { it.id }) { album ->
      Column(Modifier.clickable { model.openAlbum(album.id) }) {
        Cover(model.cover(album.coverId), Modifier.fillMaxWidth().aspectRatio(1f), album.title)
        Text(album.title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(album.artist, fontFamily = Display, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

@Composable
private fun ArtistGrid(artists: List<Artist>, model: LaunchModel) {
  LazyVerticalGrid(GridCells.Adaptive(148.dp), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    gridItems(artists, key = { it.id }) { artist ->
      Column(Modifier.clickable { model.openArtist(artist.id) }) {
        Cover(model.cover(artist.coverId), Modifier.fillMaxWidth().aspectRatio(1f), artist.name)
        Text(artist.name, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${artist.tracks.size} songs", fontFamily = Mono, fontSize = 11.sp, color = Muted)
      }
    }
  }
}

@Composable
private fun SongList(songs: List<Track>, state: AppState, model: LaunchModel) {
  LazyColumn(Modifier.fillMaxSize()) {
    itemsIndexed(songs, key = { i, track -> "$i:${track.id}" }) { index, track ->
      TrackRow(
        title = track.title,
        artist = "${track.artist} · ${track.album}",
        cover = model.cover(track.id),
        meta = clockSeconds(track.duration),
        liked = track.id in state.likes,
        onClick = { model.playTracks(songs, index) },
        onLike = { model.toggleLike(track.id) },
        onAdd = firstEditable(state.playlists).takeIf { it.isNotBlank() }?.let { name ->
          { model.addToPlaylist(name, track.id) }
        },
      )
    }
  }
}

private fun firstEditable(playlists: List<Playlist>): String {
  return playlists.firstOrNull { it.canEdit }?.name.orEmpty()
}

@Composable
private fun PlaylistList(state: AppState, model: LaunchModel) {
  var name by remember { mutableStateOf("") }
  LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { InkField(name, { name = it }, "New playlist") }
        Pill("NEW") {
          if (name.isNotBlank()) {
            model.createPlaylist(name)
            name = ""
          }
        }
      }
    }
    items(state.playlists, key = { it.name }) { playlist ->
      Row(
        Modifier.fillMaxWidth().clickable { model.openPlaylist(playlist.name) }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Cover(model.playlistArt(playlist), Modifier.size(56.dp), playlist.name)
        Column(Modifier.weight(1f)) {
          Text(playlist.name, fontFamily = Display, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("${playlist.count} · ${playlist.owner.ifBlank { if (playlist.mine) "mine" else "followed" }}", fontFamily = Mono, fontSize = 11.sp, color = Muted)
        }
      }
    }
  }
}

@Composable
private fun DetailPage(state: AppState, model: LaunchModel) {
  val focus = state.focus ?: return
  var pick by remember { mutableStateOf<String?>(null) }
  var rename by remember(focus.title) { mutableStateOf(focus.title) }
  val playlist = focus.playlist
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cover(focus.cover, Modifier.size(112.dp), focus.title)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(focus.title, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = Ink)
          Text(focus.subtitle, fontFamily = Display, color = Muted)
        }
      }
    }
    item {
      PillRow {
        if (focus.tracks.isNotEmpty()) {
          Key(Marks.Play, "Play") { model.playTracks(focus.tracks, 0) }
          Key(Marks.Shuffle, "Shuffle") { model.playTracks(focus.tracks, focus.tracks.indices.random()) }
        }
        if (focus.hits.isNotEmpty()) {
          Key(Marks.Play, "Play") { model.playAllHits(focus.hits) }
          Pill("SAVE") { model.saveHits(focus.hits) }
        }
        if (focus.kind == "artist") Pill("TOP") { model.loadTopSongs() }
        val radioTrack = focus.tracks.firstOrNull()
        if (radioTrack != null) Pill("RADIO") { model.radio(radioTrack.artist, radioTrack.title) }
        if (playlist != null && !playlist.mine) Pill(if (playlist.followed) "UNFOLLOW" else "FOLLOW") { model.follow(playlist.name, !playlist.followed) }
        if (playlist?.canEdit == true) Pill("DELETE") { model.deletePlaylist(playlist.name) }
      }
    }
    if (playlist?.canEdit == true) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.weight(1f)) { InkField(rename, { rename = it }, "Rename") }
          Pill("RENAME") { if (rename.isNotBlank() && rename != playlist.name) model.renamePlaylist(playlist.name, rename) }
        }
      }
    }
    val chosen = pick
    if (chosen != null) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Eyebrow("Add to")
          PillRow {
            state.playlists.filter { it.canEdit }.forEach { row ->
              Pill(row.name) {
                model.addToPlaylist(row.name, chosen)
                pick = null
              }
            }
            Pill("CLOSE") { pick = null }
          }
        }
      }
    }
    itemsIndexed(focus.tracks, key = { i, track -> "$i:${track.id}" }) { index, track ->
      TrackRow(
        title = track.title,
        artist = track.artist,
        cover = model.cover(track.id),
        meta = clockSeconds(track.duration),
        liked = track.id in state.likes,
        onClick = { model.playTracks(focus.tracks, index) },
        onLike = { model.toggleLike(track.id) },
        onAdd = { pick = track.id },
        onRemove = if (playlist?.canEdit == true) ({ model.removeFromPlaylist(playlist.name, track.id) }) else null,
      )
    }
    itemsIndexed(focus.hits, key = { i, hit -> "h$i:${hit.songId}:${hit.name}" }) { index, hit ->
      HitLine(hit) { model.playHits(focus.hits, index) }
    }
  }
}

@Composable
private fun HitLine(hit: Hit, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Cover(hit.cover, Modifier.size(48.dp), hit.name)
    Column(Modifier.weight(1f)) {
      Text(hit.name, fontFamily = Display, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text("${hit.artists} · ${hit.source}", fontFamily = Display, fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(clockSeconds(hit.duration.toDouble()), fontFamily = Mono, fontSize = 11.sp, color = Muted)
  }
}

@Composable
private fun ShowPage(state: AppState, model: LaunchModel) {
  val focus = state.focus
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item {
      Text(focus?.title ?: "Show", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
      Text(focus?.subtitle.orEmpty(), fontFamily = Display, color = Muted)
    }
    items(state.episodes, key = { it.id }) { episode ->
      TrackRow(
        title = episode.title,
        artist = if (episode.played) "played" else "new",
        cover = focus?.cover.orEmpty(),
        meta = clockSeconds(episode.duration.toDouble()),
        liked = false,
        onClick = { model.playEpisode(episode.id) },
      )
    }
  }
}

@Composable
private fun PlayerPage(state: AppState, snap: PlayerSnap, model: LaunchModel) {
  LaunchedEffect(snap.mediaId) {
    if (snap.mediaId.startsWith("lib:")) model.loadLyrics(snap.mediaId)
  }
  var drag by remember(snap.mediaId) { mutableStateOf<Float?>(null) }
  LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding = PaddingValues(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Cover(snap.art, Modifier.fillMaxWidth(0.78f).aspectRatio(1f), snap.title)
    }
    item {
      Text(snap.title.ifBlank { "Nothing playing" }, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
      Text(snap.artist, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Display, color = Muted, fontSize = 16.sp)
      Text("${snap.index + 1} / ${snap.count}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Mono, fontSize = 12.sp, color = Muted)
    }
    item {
      val duration = snap.duration.coerceAtLeast(0L)
      if (duration > 0L) {
        Slider(
          value = (drag ?: snap.position.toFloat()).coerceIn(0f, duration.toFloat()),
          onValueChange = { drag = it },
          onValueChangeFinished = {
            drag?.let { PlayerHub.controller?.seekTo(it.toLong()) }
            drag = null
          },
          valueRange = 0f..duration.toFloat(),
          colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Ink, inactiveTrackColor = Mist),
        )
        Text("${clockMs(drag?.toLong() ?: snap.position)} / ${clockMs(duration)}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontFamily = Mono, fontSize = 12.sp)
      }
    }
    item {
      val trackId = snap.mediaId.removePrefix("lib:")
      if (snap.mediaId.startsWith("lib:")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
          Pill(if (trackId in state.likes) "LIKED" else "LIKE", trackId in state.likes) { model.toggleLike(trackId) }
          Pill("LYRICS") { model.loadLyrics(snap.mediaId) }
          Pill("RADIO") { model.radio(snap.artist, snap.title) }
        }
      }
    }
    item {
      Text("VOL", fontFamily = Mono, fontSize = 11.sp, color = Muted)
      Slider(
        value = snap.volume.coerceIn(0f, 1f),
        onValueChange = { PlayerHub.controller?.volume = it },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Ink, inactiveTrackColor = Mist),
      )
    }
    if (state.lyrics.isNotBlank()) {
      item {
        Text(state.lyrics, fontFamily = Display, fontSize = 15.sp, color = Ink)
      }
    }
  }
}

private fun togglePlay() {
  val player = PlayerHub.controller ?: return
  if (player.isPlaying) player.pause() else player.play()
}

private fun repeatIcon(mode: Int) = if (mode == Player.REPEAT_MODE_ONE) Marks.RepeatOne else Marks.Repeat

private fun repeatLabel(mode: Int): String = when (mode) {
  Player.REPEAT_MODE_ONE -> "ONE"
  Player.REPEAT_MODE_ALL -> "ALL"
  else -> "OFF"
}

@Composable
private fun PodcastPage(state: AppState, model: LaunchModel) {
  var query by remember { mutableStateOf("") }
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    item {
      InkField(query, { query = it }, "Podcast")
      Pill("SEARCH") { if (query.isNotBlank()) model.searchPodcasts(query) }
    }
    itemsIndexed(state.podcastResults, key = { i, hit -> "$i:${hit.feedUrl}" }) { _, hit ->
      Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(hit.artwork, Modifier.size(48.dp), hit.name)
        Column(Modifier.weight(1f)) {
          Text(hit.name, fontFamily = Display, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(hit.author, fontFamily = Display, fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Pill("SUB") { model.subscribe(hit) }
      }
    }
    item { Eyebrow("Shows") }
    items(state.shows, key = { it.id }) { show ->
      Row(Modifier.fillMaxWidth().clickable { model.openShow(show) }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Cover(show.artwork, Modifier.size(48.dp), show.name)
        Column {
          Text(show.name, fontFamily = Display, fontWeight = FontWeight.Bold)
          Text("${show.author} · ${show.episodeCount}", fontFamily = Mono, fontSize = 11.sp, color = Muted)
        }
      }
    }
  }
}

@Composable
private fun QueuePage(state: AppState) {
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (state.jobs.isEmpty()) {
      item { Text("Download queue is clear.", fontFamily = Display, color = Muted) }
    }
    itemsIndexed(state.jobs, key = { i, job -> "$i:${job.title}:${job.status}" }) { _, job ->
      Column {
        Text(job.title, fontFamily = Display, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${job.status} ${job.progress}%  ${job.message}", fontFamily = Mono, fontSize = 11.sp, color = Muted)
      }
    }
  }
}

@Composable
private fun ServerPage(state: AppState, model: LaunchModel) {
  var url by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
  var code by remember { mutableStateOf("") }
  LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Hard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Eyebrow(state.serverName.ifBlank { "Server" })
          Text("Downtify ${state.version}", fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp)
          Text("${state.tracks.size} songs · ${state.albums.size} albums · ${state.playlists.size} playlists", fontFamily = Mono, fontSize = 12.sp, color = Muted)
          Text(if (state.paired) "Paired ${state.username}" else "Open server. Pair to name this phone.", fontFamily = Display, color = Muted)
        }
      }
    }
    item {
      Eyebrow("Address")
      InkField(url, { url = it }, "https://host:8540")
      Pill("CONNECT") { model.connect(url) }
    }
    item {
      Eyebrow("Pair code")
      InkField(code, { code = it }, "Code from the Downtify settings")
      PillRow {
        Pill("PAIR") { if (code.isNotBlank()) model.pair(code) }
        if (state.paired) Pill("FORGET") { model.forget() }
      }
    }
    item {
      Eyebrow("Quality")
      PillRow {
        listOf("auto", "original", "opus").forEach { mode ->
          Pill(mode, state.quality == mode) { model.setQuality(mode) }
        }
      }
    }
    item {
      Eyebrow("Skin")
      PillRow {
        Pill("E-ink", state.skin == "eink") { model.setSkin("eink") }
        Pill("Launch", state.skin == "launch") { model.setSkin("launch") }
      }
    }
    item {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Eyebrow("Other devices")
        Pill("RELOAD") { model.loadDevices() }
      }
    }
    items(state.devices, key = { it.id }) { device ->
      Column(Modifier.padding(vertical = 4.dp)) {
        Text(device.title.ifBlank { device.client }, fontFamily = Display, fontWeight = FontWeight.Bold)
        Text("${device.client} · ${device.artist}", fontFamily = Mono, fontSize = 11.sp, color = Muted)
        Pill("CONTINUE") { model.continueDevice(device.id) }
      }
    }
  }
}
