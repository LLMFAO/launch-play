package lol.llmfao.launchplay.player

import kotlinx.coroutines.flow.MutableSharedFlow

object LiveBus {
  val events = MutableSharedFlow<String>(extraBufferCapacity = 32)
}
