package lol.llmfao.launchplay.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

data class Skin(
  val id: String,
  val ink: Color,
  val paper: Color,
  val mist: Color,
  val muted: Color,
  val accent: Color,
  val live: Color,
  val serif: Boolean,
  val grayscale: Boolean,
  val hardShadow: Boolean,
  val invertOn: Boolean,
)

object PaletteState {
  val eink = Skin(
    id = "eink",
    ink = Color(0xFF1A1A1A),
    paper = Color(0xFFE7E2D4),
    mist = Color(0xFFD3CDBF),
    muted = Color(0xFF5E5A50),
    accent = Color(0xFF1A1A1A),
    live = Color(0xFF1A1A1A),
    serif = true,
    grayscale = true,
    hardShadow = false,
    invertOn = true,
  )

  val launch = Skin(
    id = "launch",
    ink = Color(0xFF09090B),
    paper = Color(0xFFFFFFFF),
    mist = Color(0xFFFAFAFA),
    muted = Color(0xFF52525B),
    accent = Color(0xFFFACC15),
    live = Color(0xFF16A34A),
    serif = false,
    grayscale = false,
    hardShadow = true,
    invertOn = false,
  )

  var active by mutableStateOf(eink)
    private set

  fun apply(id: String): String {
    val next = if (id == launch.id) launch else eink
    active = next
    return next.id
  }
}
