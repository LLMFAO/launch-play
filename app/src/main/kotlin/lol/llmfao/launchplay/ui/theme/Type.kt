package lol.llmfao.launchplay.ui.theme

import androidx.compose.material3.Typography as MaterialType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import lol.llmfao.launchplay.R

private val Inter = FontFamily(
  Font(R.font.inter_regular, FontWeight.Normal),
  Font(R.font.inter_extrabold, FontWeight.Bold),
  Font(R.font.inter_extrabold, FontWeight.ExtraBold),
)

val Display: FontFamily
  get() = if (PaletteState.active.serif) FontFamily.Serif else Inter

val Mono = FontFamily(
  Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
  Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

val Typography: MaterialType
  get() = MaterialType(
    bodyLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.4).sp),
    labelLarge = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.4.sp),
  )
