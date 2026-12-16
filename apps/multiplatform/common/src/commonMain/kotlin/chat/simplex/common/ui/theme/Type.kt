package chat.simplex.common.ui.theme

import androidx.compose.material.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.fontFamilyFromFile
import chat.simplex.common.platform.fontsDir
import java.io.File

// Set of Material typography styles to start with
val Typography = Typography(
  h1 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Bold,
    fontSize = 33.5.sp,
  ),
  h2 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 24.sp
  ),
  h3 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 18.5.sp
  ),
  h4 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 17.5.sp
  ),
  body1 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp
  ),
  body2 = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp
  ),
  button = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
  ),
  caption = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp
  )
)

// downstream (shiroikuma): app-wide font family override (白い熊 Simplex UI page).
// Empty means Ubuntu, Jami's own font (2026-12-16); SK_FONT_SYSTEM is the phone's font;
// SK_FONT_INTER keeps SimpleX's bundled Inter; any other value names an imported font file.
const val SK_FONT_INTER = "@inter"
const val SK_FONT_SYSTEM = "@system"

fun skFontFamily(fontName: String?): FontFamily? = when {
  fontName.isNullOrEmpty() -> Ubuntu
  fontName == SK_FONT_SYSTEM -> FontFamily.Default
  fontName == SK_FONT_INTER -> null
  else -> File(fontsDir, fontName).takeIf { it.exists() }?.let { fontFamilyFromFile(it) }
}

/** Size of a message's time and status (Jami-sized by default; UI page → Chat view). */
val skMetaSize get() = appPrefs.skMsgTimeSize.state.value.coerceIn(8f, 30f).sp

/** The weights offered for ordinary text on the UI page. */
val SK_FONT_WEIGHTS = listOf(300, 400, 500, 700)

@Composable
fun appTypography(): Typography {
  val fontName = remember { appPrefs.appFontFamily.state }.value
  val weight = remember { appPrefs.skFontWeight.state }.value
  val family = remember(fontName) { skFontFamily(fontName) }
  if (family == null && weight == 400) return Typography
  return remember(family, weight) {
    val f = family ?: Inter
    val w = FontWeight(weight.coerceIn(100, 900))
    fun TextStyle.sk() = copy(fontFamily = f, fontWeight = if (fontWeight == FontWeight.Normal) w else fontWeight)
    Typography(
      defaultFontFamily = f,
      h1 = Typography.h1.sk(),
      h2 = Typography.h2.sk(),
      h3 = Typography.h3.sk(),
      h4 = Typography.h4.sk(),
      body1 = Typography.body1.sk(),
      body2 = Typography.body2.sk(),
      button = Typography.button.sk(),
      caption = Typography.caption.sk(),
    )
  }
}
