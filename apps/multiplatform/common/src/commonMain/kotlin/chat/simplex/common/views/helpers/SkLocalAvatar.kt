package chat.simplex.common.views.helpers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.fontFamilyFromFile
import chat.simplex.common.platform.fontsDir
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * downstream (shiroikuma, 白い熊 2026-12-14): an avatar one gives a contact or a group member
 * oneself — one character drawn in an imported font (a heavy Sumō face, say). It lives in this
 * device's preferences only, replaces that person's picture wherever the app shows it, and is
 * never sent to anyone.
 */
const val SK_GLYPH_ZOOM_MIN = 0.5f
const val SK_GLYPH_ZOOM_MAX = 2f

@Serializable
data class SkLocalAvatar(
  val glyph: String,
  val font: String? = null,
  /** The character's size against the default one: 1 = 62 % of the circle. */
  val zoom: Float = 1f,
  /** The thin circle around the character. */
  val border: Boolean = true
)

object SkLocalAvatars {
  private val state by lazy { mutableStateOf(load()) }
  private val fonts = HashMap<String, FontFamily?>()

  fun contactKey(contactId: Long) = "c$contactId"
  fun memberKey(groupMemberId: Long) = "m$groupMemberId"

  /** Reads Compose state: a composable that calls it follows every change. */
  fun get(key: String): SkLocalAvatar? = state.value[key]

  fun set(key: String, avatar: SkLocalAvatar?) {
    val m = state.value.toMutableMap()
    if (avatar == null || avatar.glyph.isEmpty()) m.remove(key) else m[key] = avatar
    state.value = m
    appPrefs.skLocalAvatars.set(if (m.isEmpty()) null else Json.encodeToString(m as Map<String, SkLocalAvatar>))
  }

  fun fontFamily(name: String?): FontFamily? {
    if (name.isNullOrEmpty()) return null
    return fonts.getOrPut(name) { File(fontsDir, name).takeIf { it.exists() }?.let { fontFamilyFromFile(it) } }
  }

  /** The first character of what was typed — a whole code point, so a rare kanji is not cut in two. */
  fun firstGlyph(text: String): String {
    val t = text.trim()
    if (t.isEmpty()) return ""
    return t.substring(0, Character.charCount(t.codePointAt(0)))
  }

  private fun load(): Map<String, SkLocalAvatar> =
    try {
      appPrefs.skLocalAvatars.get()?.let { Json.decodeFromString<Map<String, SkLocalAvatar>>(it) } ?: emptyMap()
    } catch (e: Exception) {
      emptyMap()
    }
}

/** The character in its font, in the accent colour inside a thin outlined circle — never filled. */
@Composable
fun SkGlyphAvatar(size: Dp, avatar: SkLocalAvatar, modifier: Modifier = Modifier) {
  val ink = MaterialTheme.colors.primary
  val family = remember(avatar.font) { SkLocalAvatars.fontFamily(avatar.font) }
  val fontSize = with(LocalDensity.current) { (size * 0.62f * avatar.zoom.coerceIn(SK_GLYPH_ZOOM_MIN, SK_GLYPH_ZOOM_MAX)).toSp() }
  val disc = modifier.size(size).clip(CircleShape).background(MaterialTheme.colors.background, CircleShape)
  Box(
    if (avatar.border) disc.border((size / 24).coerceIn(1.dp, 2.dp), ink, CircleShape) else disc,
    contentAlignment = Alignment.Center
  ) {
    // Unbounded: a character zoomed beyond the circle is cut by the circle, not shrunk or wrapped.
    Text(avatar.glyph, Modifier.wrapContentSize(unbounded = true), color = ink, fontSize = fontSize, lineHeight = fontSize, fontFamily = family, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
  }
}

/**
 * A profile picture that is a circle whatever the app's shape setting says (白い熊, 2026-12-14:
 * "It should be round"). Clipping [ProfileImage] is not enough: its rounded square is drawn
 * smaller than the circle, so the flat sides would stay. Without a picture: the usual placeholder.
 */
@Composable
fun SkRoundProfileImage(
  size: Dp,
  image: String?,
  modifier: Modifier = Modifier,
  placeholder: @Composable () -> Unit = { ProfileImage(size, null) }
) {
  if (image == null) {
    Box(modifier.size(size)) { placeholder() }
    return
  }
  val bitmap = remember(image) { chat.simplex.common.platform.base64ToBitmap(image) }
  androidx.compose.foundation.Image(
    bitmap = bitmap,
    contentDescription = null,
    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
    modifier = modifier.size(size).clip(CircleShape)
  )
}
