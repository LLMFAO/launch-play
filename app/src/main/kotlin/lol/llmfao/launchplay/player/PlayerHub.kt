package lol.llmfao.launchplay.player

import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.flow.MutableStateFlow

data class PlayerSnap(
  val title: String = "",
  val artist: String = "",
  val art: String = "",
  val playing: Boolean = false,
  val position: Long = 0,
  val duration: Long = 0,
  val index: Int = 0,
  val count: Int = 0,
  val shuffle: Boolean = false,
  val repeat: Int = Player.REPEAT_MODE_OFF,
  val mediaId: String = "",
  val volume: Float = 1f,
)

object PlayerHub {
  val snap = MutableStateFlow(PlayerSnap())
  val ready = MutableStateFlow(false)
  var controller: MediaController? = null

  fun publish(player: Player) {
    val meta: MediaMetadata? = player.mediaMetadata
    val art = meta?.artworkUri?.toString().orEmpty()
    snap.value = PlayerSnap(
      title = meta?.title?.toString().orEmpty(),
      artist = meta?.artist?.toString().orEmpty(),
      art = art,
      playing = player.isPlaying,
      position = player.currentPosition.coerceAtLeast(0),
      duration = player.duration.coerceAtLeast(0),
      index = player.currentMediaItemIndex.coerceAtLeast(0),
      count = player.mediaItemCount,
      shuffle = player.shuffleModeEnabled,
      repeat = player.repeatMode,
      mediaId = player.currentMediaItem?.mediaId.orEmpty(),
      volume = player.volume,
    )
  }
}
