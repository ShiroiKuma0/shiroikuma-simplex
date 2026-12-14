package chat.simplex.common.views.usersettings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.model.ChatModel
import chat.simplex.common.platform.*
import chat.simplex.common.ui.sk.*
import chat.simplex.common.ui.theme.*
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.launch
import java.net.URI

/**
 * downstream (shiroikuma, 白い熊 2026-12-14): the picture shown on one's own messages
 * (SkBorderAvatar.kt). It is a preference of this device only — never part of a profile, never
 * sent to anyone — so it also shows in incognito chats. Without one the profile picture is used.
 */
@Composable
fun SkOwnAvatarView() {
  val own = remember { appPrefs.skOwnAvatar.state }.value
  // The picture just picked, waiting for its cutout to be chosen.
  var picked by remember { mutableStateOf<ImageBitmap?>(null) }
  // 白い熊, 2026-12-14: a directory browser, not the gallery's all-pictures view — so any file type
  // is asked for, as for a font, which opens the system's file browser; what is not a picture is refused.
  val pictureLauncher = rememberFileChooserLauncher(true) { uri: URI? ->
    if (uri != null) picked = getBitmapFromUri(uri)
  }
  ColumnWithScrollBar {
    AppBarTitle(stringResource(MR.strings.sk_ui_own_avatar))
    val pending = picked
    if (pending != null) {
      SkAvatarCutout(
        pending,
        use = { cut -> appPrefs.skOwnAvatar.set(resizeImageToStrSize(cut, maxDataSize = 12500)); picked = null },
        cancel = { picked = null }
      )
    } else {
      Column(
        Modifier.fillMaxWidth().padding(horizontal = DEFAULT_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        SkRoundProfileImage(96.dp, own ?: ChatModel.currentUser.value?.image)
        Text(
          stringResource(if (own != null) MR.strings.sk_ui_own_avatar_state_own else MR.strings.sk_ui_own_avatar_state_profile),
          fontSize = 13.sp, color = skRole(SkRole.DIM_GOLD)
        )
        SkPill(stringResource(MR.strings.sk_ui_own_avatar_choose), onClick = { withLongRunningApi { pictureLauncher.launch("*/*") } }, main = true)
        if (own != null) {
          SkPill(stringResource(MR.strings.sk_ui_own_avatar_remove), onClick = { appPrefs.skOwnAvatar.set(null) }, destructive = true)
        }
        Text(stringResource(MR.strings.sk_ui_own_avatar_note), fontSize = 13.sp, color = skRole(SkRole.DIM_GOLD))
      }
    }
    Spacer(Modifier.height(DEFAULT_PADDING))
  }
}

/**
 * The cutout of a picked picture: it is moved with one finger and zoomed with two, and what lies
 * inside the circle becomes the avatar. The picture always covers the circle.
 */
@Composable
fun SkAvatarCutout(image: ImageBitmap, use: (ImageBitmap) -> Unit, cancel: () -> Unit) {
  val accent = MaterialTheme.colors.primary
  var zoom by remember(image) { mutableStateOf(1f) }
  var offset by remember(image) { mutableStateOf(Offset.Zero) }
  var view by remember { mutableStateOf(0f) }   // the side of the square view, px
  // At zoom 1 the shorter side of the picture fills the view.
  fun scale(): Float = if (view <= 0f) 1f else view / minOf(image.width, image.height) * zoom
  fun clamp(o: Offset): Offset {
    val mx = ((image.width * scale() - view) / 2f).coerceAtLeast(0f)
    val my = ((image.height * scale() - view) / 2f).coerceAtLeast(0f)
    return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
  }
  Column(
    Modifier.fillMaxWidth().padding(horizontal = DEFAULT_PADDING),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Canvas(
      Modifier
        .widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f)
        .clipToBounds()
        .onSizeChanged { view = it.width.toFloat(); offset = clamp(offset) }
        .pointerInput(image) {
          detectTransformGestures { _, pan, gestureZoom, _ ->
            val z = (zoom * gestureZoom).coerceIn(1f, 10f)
            val ratio = z / zoom
            zoom = z
            offset = clamp(offset * ratio + pan)
          }
        }
    ) {
      val s = scale()
      val w = image.width * s
      val h = image.height * s
      drawImage(
        image,
        dstOffset = IntOffset(((size.width - w) / 2f + offset.x).roundToInt(), ((size.height - h) / 2f + offset.y).roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt())
      )
      // Dim what falls outside the circle, and outline the circle.
      val outside = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addOval(Rect(Offset.Zero, size))
      }
      drawPath(outside, SkScrim.copy(alpha = 0.65f))
      drawCircle(accent, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
    }
    Text(stringResource(MR.strings.sk_ui_own_avatar_cut_hint), fontSize = 13.sp, color = skRole(SkRole.DIM_GOLD))
    SkPill(stringResource(MR.strings.sk_ui_own_avatar_cut_use), onClick = {
      if (view > 0f) {
        val s = scale()
        val side = (view / s).coerceAtMost(minOf(image.width, image.height).toFloat())
        val left = (image.width / 2f - offset.x / s - side / 2f).coerceIn(0f, image.width - side)
        val top = (image.height / 2f - offset.y / s - side / 2f).coerceIn(0f, image.height - side)
        val px = side.roundToInt().coerceIn(1, minOf(image.width, image.height))
        val x = left.roundToInt().coerceIn(0, image.width - px)
        val y = top.roundToInt().coerceIn(0, image.height - px)
        val cut = skCropSquare(image, x, y, px, px.coerceAtMost(512))
        use(cut)
      }
    }, main = true)
    SkPill(stringResource(MR.strings.cancel_verb), onClick = cancel)
  }
}

/** What [rememberSkAvatarPicker] hands a page: [launch] opens the file browser, [picked] is the picture waiting for its cutout. */
class SkAvatarPicker(val launch: () -> Unit, val picked: MutableState<ImageBitmap?>)

/**
 * The same way of choosing a picture for any avatar (白い熊, 2026-12-14): the system's file browser,
 * then the move-and-zoom cutout. The page shows [SkAvatarCutout] itself while [SkAvatarPicker.picked]
 * is set — in its own composition, because a page under another modal is disposed and would lose
 * the result (as build +009 did on the profile page).
 */
@Composable
fun rememberSkAvatarPicker(): SkAvatarPicker {
  val picked = remember { mutableStateOf<ImageBitmap?>(null) }
  val launcher = rememberFileChooserLauncher(true) { uri: URI? ->
    if (uri != null) picked.value = getBitmapFromUri(uri)
  }
  return remember(launcher) { SkAvatarPicker({ withLongRunningApi { launcher.launch("*/*") } }, picked) }
}
