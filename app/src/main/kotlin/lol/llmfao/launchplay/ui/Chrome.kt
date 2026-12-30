package lol.llmfao.launchplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import lol.llmfao.launchplay.ui.theme.Accent
import lol.llmfao.launchplay.ui.theme.Display
import lol.llmfao.launchplay.ui.theme.Ink
import lol.llmfao.launchplay.ui.theme.Mist
import lol.llmfao.launchplay.ui.theme.Mono
import lol.llmfao.launchplay.ui.theme.Muted
import lol.llmfao.launchplay.ui.theme.PaletteState
import lol.llmfao.launchplay.ui.theme.Paper

@Composable
fun Hard(
  modifier: Modifier = Modifier,
  fill: Color = Paper,
  content: @Composable () -> Unit,
) {
  val skin = PaletteState.active
  if (!skin.hardShadow) {
    Box(modifier.border(1.dp, Ink).background(fill).padding(10.dp)) { content() }
  } else {
    Box(modifier.padding(end = 4.dp, bottom = 4.dp)) {
      Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(Ink))
      Box(Modifier.border(2.dp, Ink).background(fill).padding(10.dp)) { content() }
    }
  }
}

@Composable
fun Pill(text: String, on: Boolean = false, onClick: () -> Unit) {
  val skin = PaletteState.active
  val stroke = if (skin.hardShadow) 2.dp else 1.dp
  Text(
    text = text.uppercase(),
    modifier = Modifier
      .border(stroke, Ink)
      .background(if (on) Accent else Paper)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 6.dp),
    fontFamily = Mono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    color = if (on && skin.invertOn) Paper else Ink,
    maxLines = 1,
  )
}

object Marks {
  val Play = glyph("M8,5v14l11,-7z")
  val Pause = glyph("M6,19h4V5H6v14zM14,5v14h4V5h-4z")
  val Previous = glyph("M6,6h2v12H6zM9.5,12l8.5,6V6z")
  val Next = glyph("M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
  val Shuffle = glyph("M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4H14.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z")
  val Repeat = glyph("M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2V17z")
  val RepeatOne = glyph("M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2V17zM13,15V9h-1l-2,1v1h1.5v4z")
}

private fun glyph(d: String): ImageVector {
  return ImageVector.Builder("mark", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(ComposeColor.Black))
  }.build()
}

@Composable
fun Key(
  icon: ImageVector,
  description: String,
  on: Boolean = false,
  size: Dp = 44.dp,
  onClick: () -> Unit,
) {
  val skin = PaletteState.active
  val stroke = if (skin.hardShadow) 2.dp else 1.dp
  Box(
    Modifier
      .size(size)
      .clip(CircleShape)
      .border(stroke, Ink, CircleShape)
      .background(if (on) Accent else Paper, CircleShape)
      .clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = description,
      tint = if (on && skin.invertOn) Paper else Ink,
      modifier = Modifier.size(size * 0.55f),
    )
  }
}

@Composable
fun PillRow(content: @Composable RowScope.() -> Unit) {
  Row(
    Modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
  )
}

@Composable
fun Eyebrow(text: String) {
  Text(
    text = text.uppercase(),
    fontFamily = Mono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    color = Muted,
    letterSpacing = 0.6.sp,
  )
}

@Composable
fun InkField(
  value: String,
  onValue: (String) -> Unit,
  hint: String,
  modifier: Modifier = Modifier,
) {
  BasicTextField(
    value = value,
    onValueChange = onValue,
    singleLine = true,
    textStyle = TextStyle(color = Ink, fontFamily = Display, fontSize = 16.sp),
    modifier = modifier.fillMaxWidth().border(if (PaletteState.active.hardShadow) 2.dp else 1.dp, Ink).background(Paper).padding(horizontal = 10.dp, vertical = 10.dp),
    decorationBox = { inner ->
      Box {
        if (value.isEmpty()) {
          Text(hint, color = Muted, fontFamily = Mono, fontSize = 12.sp)
        }
        inner()
      }
    },
  )
}

@Composable
fun Cover(url: String, modifier: Modifier = Modifier, description: String = "") {
  val skin = PaletteState.active
  Box(modifier.border(if (skin.hardShadow) 2.dp else 1.dp, Ink).background(Mist)) {
    if (url.isNotBlank()) {
      AsyncImage(
        model = url,
        contentDescription = description,
        contentScale = ContentScale.Crop,
        colorFilter = if (skin.grayscale) EinkFilter else null,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

private val EinkFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun TrackRow(
  title: String,
  artist: String,
  cover: String,
  meta: String,
  liked: Boolean,
  onClick: () -> Unit,
  onLike: (() -> Unit)? = null,
  onAdd: (() -> Unit)? = null,
  onRemove: (() -> Unit)? = null,
) {
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Cover(cover, Modifier.size(48.dp), title)
    Column(Modifier.weight(1f)) {
      Text(title, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Ink)
      Text(artist, fontFamily = Display, fontSize = 13.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Text(meta, fontFamily = Mono, fontSize = 11.sp, color = Muted)
    if (onLike != null) Pill(if (liked) "LIKED" else "LIKE", liked, onLike)
    if (onAdd != null) Pill("ADD", onClick = onAdd)
    if (onRemove != null) Pill("DROP", onClick = onRemove)
  }
}

fun clockSeconds(seconds: Double): String {
  val whole = seconds.toInt().coerceAtLeast(0)
  return "%d:%02d".format(whole / 60, whole % 60)
}

fun clockMs(ms: Long): String {
  val whole = (ms / 1000).toInt().coerceAtLeast(0)
  val hours = whole / 3600
  val minutes = (whole % 3600) / 60
  val secs = whole % 60
  return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs) else "%d:%02d".format(minutes, secs)
}
