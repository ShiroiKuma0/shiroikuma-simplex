package chat.simplex.common.views.call

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.base64ToBitmap
import chat.simplex.common.ui.sk.Icon
import chat.simplex.common.ui.theme.*
import chat.simplex.common.views.helpers.ProfileImage
import dev.icerock.moko.resources.ImageResource
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.math.max
import kotlin.math.min

// downstream (shiroikuma): the call screens of every sister app with calls — “the poster” (白い熊,
// 2026-12-30, chosen from a sheet of variants; first built in 臨電話, whose
// SkCallScreenLayout/SkPosterView are Android Views — the measures and the behaviour are taken
// over here, not the code).
//
// - The caller's picture is a poster: whole, never cropped, no frame; it runs to the edges and
//   fades into the black ground where it does not lie on the screen's edge; the name stands over
//   its faded lower end. No picture: a round stand-in.
// - From 600 dp wide (or on its side): the picture at the left, name and buttons in a pane at the
//   right.
// - The text, in order: name, the ORIGIN line (this app's own launcher icon and name — so it is
//   plain which app a call is in), the profile the call came in on, the status that becomes the
//   running time.
// - Answer, Decline, End and a control that is ON are the only filled buttons — on call screens
//   only (白い熊, 2026-12-30: “Yes.”).

/** This app's launcher icon, in its own colours; null where there is none to show. */
expect fun skAppIcon(): ImageBitmap?

/** This app's name, as the launcher shows it. */
expect fun skAppName(): String

private const val WIDE_DP = 600
private const val PANE_DP = 420
private const val PANE_GAP_DP = 28
private const val OVERLAP_DP = 48
private const val BLEED_DP = 28
private const val STAND_IN_DP = 200

/** The ground of every call screen. */
@Composable
fun skCallGround(): Color = skRole(SkRole.CALL_GROUND)

/**
 * The one arrangement of a call screen. [aspect] is the picture's width / height, or null when
 * there is no picture (the stand-in is shown) — [picture] is then given a box to centre it in.
 * [pictureHidden]: video lies behind this screen; no picture, the text stands above the controls.
 */
@Composable
fun SkCallScreenLayout(
  aspect: Float?,
  pictureHidden: Boolean,
  modifier: Modifier = Modifier,
  picture: @Composable (fades: SkFades) -> Unit,
  text: @Composable () -> Unit,
  controls: @Composable () -> Unit,
) {
  val fades = remember { mutableStateOf(SkFades()) }
  Layout(
    contents = listOf({ if (!pictureHidden) picture(fades.value) }, text, controls),
    modifier = modifier.fillMaxSize()
  ) { (pictureM, textM, controlsM), c ->
    val w = c.maxWidth
    val h = c.maxHeight
    val overlap = if (aspect != null) OVERLAP_DP.dp.roundToPx() else 0
    layout(w, h) {
      if (w >= WIDE_DP.dp.roundToPx() || w > h) {
        val pane = min(PANE_DP.dp.roundToPx(), w / 2)
        val left = w - pane
        val gap = PANE_GAP_DP.dp.roundToPx()
        val ctl = controlsM.map { it.measure(Constraints(maxWidth = pane, maxHeight = h)) }
        val ctlH = ctl.sumOf { it.height }
        val txt = textM.map { it.measure(Constraints(maxWidth = pane, maxHeight = h)) }
        val txtH = txt.sumOf { it.height }
        val total = txtH + gap + ctlH
        var y = max(0, (h - total) / 2)
        txt.forEach { it.place(left + (pane - it.width) / 2, y); y += it.height }
        y += gap
        ctl.forEach { it.place(left + (pane - it.width) / 2, y); y += it.height }
        val boxW = left + if (aspect != null) BLEED_DP.dp.roundToPx() else 0
        val (pw, ph) = fit(aspect, boxW, h)
        val px = (boxW - pw) / 2
        val py = (h - ph) / 2
        val newFades = SkFades(left = px > 1, top = py > 1, right = true, bottom = py + ph < h - 1)
        if (fades.value != newFades) fades.value = newFades
        pictureM.forEach { m ->
          if (aspect != null) m.measure(Constraints.fixed(pw, ph)).place(px, py)
          else m.measure(Constraints.fixed(boxW, h)).place(0, 0)
        }
      } else {
        val ctl = controlsM.map { it.measure(Constraints(maxWidth = w, maxHeight = h)) }
        val ctlH = ctl.sumOf { it.height }
        val ctlTop = h - ctlH
        ctl.forEach { it.place((w - it.width) / 2, ctlTop) }
        val txt = textM.map { it.measure(Constraints(maxWidth = w, maxHeight = h)) }
        val txtH = txt.sumOf { it.height }
        val free = ctlTop - txtH
        if (pictureHidden) {
          var y = free
          txt.forEach { it.place((w - it.width) / 2, y); y += it.height }
          return@layout
        }
        val space = (free + overlap).coerceAtLeast(0)
        val (pw, ph) = fit(aspect, w, space)
        val end = if (aspect != null) ph else space
        val newFades = SkFades(left = (w - pw) / 2 > 1, top = false, right = (w - pw) / 2 > 1, bottom = true)
        if (fades.value != newFades) fades.value = newFades
        pictureM.forEach { m ->
          if (aspect != null) m.measure(Constraints.fixed(pw, ph)).place((w - pw) / 2, 0)
          else m.measure(Constraints.fixed(w, space)).place(0, 0)
        }
        var y = min(end - overlap, free).coerceAtLeast(0)
        txt.forEach { it.place((w - it.width) / 2, y); y += it.height }
      }
    }
  }
}

/** The picture's size inside a box of [w] × [h]: whole, the largest that fits. */
private fun fit(aspect: Float?, w: Int, h: Int): Pair<Int, Int> {
  if (aspect == null || aspect <= 0f || w <= 0 || h <= 0) return w to h
  return if (w / aspect <= h) w to (w / aspect).toInt() else (h * aspect).toInt() to h
}

/** Which edges of the poster fade into the ground. */
data class SkFades(val left: Boolean = false, val top: Boolean = false, val right: Boolean = false, val bottom: Boolean = true)

/** The decoded picture of a profile, or null. */
@Composable
fun rememberSkPoster(image: String?): ImageBitmap? = remember(image) {
  if (image == null) null else runCatching { base64ToBitmap(image) }.getOrNull()?.takeIf { it.width > 0 && it.height > 0 }
}

/** The poster: the whole picture, fading at [fades] into the ground, with a veil at the top. */
@Composable
fun SkPoster(bitmap: ImageBitmap, fades: SkFades) {
  Image(
    bitmap, null,
    Modifier
      .fillMaxSize()
      .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
      .drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        fun fade(from: Offset, to: Offset) =
          drawRect(Brush.linearGradient(listOf(Color.Transparent, SkScrim), from, to), blendMode = BlendMode.DstIn)
        if (fades.bottom) fade(Offset(0f, h * 0.93f), Offset(0f, h * 0.45f))
        if (fades.top) fade(Offset(0f, 0f), Offset(0f, h * 0.14f))
        if (fades.left) fade(Offset(0f, 0f), Offset(w * 0.22f, 0f))
        if (fades.right) fade(Offset(w, 0f), Offset(w * 0.68f, 0f))
      },
    contentScale = ContentScale.FillBounds
  )
}

/** The round stand-in of a caller without a picture, centred in its box. */
@Composable
fun SkStandIn(image: String?, icon: ImageResource) {
  BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    val size = minOf(STAND_IN_DP.dp, maxWidth * 0.7f, maxHeight * 0.7f).coerceAtLeast(0.dp)
    ProfileImage(size = size, image = image, icon = icon, color = skRole(SkRole.CALL_LABEL).copy(alpha = 0.6f))
  }
}

/** Name, origin, profile, status — in that order; [status] is shown once. */
@Composable
fun SkCallText(name: String, profile: String?, status: String, detail: String? = null) {
  val nameSize = remember { appPrefs.skCallNameSize.state }.value
  val originSize = remember { appPrefs.skCallOriginSize.state }.value
  val statusSize = remember { appPrefs.skCallStatusSize.state }.value
  val shadow = Shadow(skCallGround(), Offset(0f, 2f), 8f)
  Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      name, color = skRole(SkRole.CALL_NAME), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
      style = MaterialTheme.typography.h2.copy(fontSize = nameSize.sp, fontWeight = FontWeight.Bold, lineHeight = (nameSize * 1.15f).sp, shadow = shadow)
    )
    SkOriginLine(originSize)
    if (!profile.isNullOrEmpty()) {
      Text(profile, color = skRole(SkRole.CALL_PROFILE), fontSize = (originSize * 0.85f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, style = LocalTextStyle.current.copy(shadow = shadow))
    }
    Text(status, Modifier.padding(top = 6.dp), color = skRole(SkRole.CALL_STATUS), fontSize = statusSize.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, style = LocalTextStyle.current.copy(shadow = shadow))
    if (!detail.isNullOrEmpty()) {
      Text(detail, color = skRole(SkRole.CALL_PROFILE), fontSize = (originSize * 0.75f).sp, textAlign = TextAlign.Center)
    }
  }
}

/** Which app the call is in: its launcher icon, in its own colours, and its name. */
@Composable
fun SkOriginLine(size: Float = remember { appPrefs.skCallOriginSize.state }.value) {
  val icon = remember { skAppIcon() }
  Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    if (icon != null) {
      Image(icon, null, Modifier.size((size * 1.55f).dp))
      Spacer(Modifier.width(8.dp))
    }
    Text(remember { skAppName() }, color = skRole(SkRole.CALL_ORIGIN), fontSize = size.sp, maxLines = 1)
  }
}

/** The running time of a call that started at [since]: m:ss, or h:mm:ss. */
@Composable
fun skRunningTime(since: Instant): String {
  var now by remember { mutableStateOf(Clock.System.now()) }
  LaunchedEffect(since) {
    while (true) {
      now = Clock.System.now()
      delay(1000L - now.toEpochMilliseconds() % 1000L)
    }
  }
  val s = ((now - since).inWholeSeconds).coerceAtLeast(0)
  return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/**
 * A round call control with its label beneath. [on]: filled in the accent, icon in the ground's
 * colour; off: outlined. [fill] gives a filled colour of its own (Answer, Decline, End).
 */
@Composable
fun SkCallButton(
  icon: Painter,
  label: String,
  size: Dp,
  on: Boolean = false,
  fill: Color? = null,
  iconTint: Color? = null,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val ground = when {
    fill != null -> fill
    on -> skRole(SkRole.CALL_CONTROL_ON)
    else -> Color.Transparent
  }
  val tint = iconTint ?: if (on) skRole(SkRole.CALL_CONTROL_ON_ICON) else skRole(SkRole.CALL_CONTROL_ICON)
  Column(Modifier.width(maxOf(size + 16.dp, 76.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
      Modifier
        .size(size)
        .clip(CircleShape)
        .background(ground, CircleShape)
        .then(if (fill == null && !on) Modifier.border(1.5.dp, skRole(SkRole.CALL_CONTROL_FRAME), CircleShape) else Modifier)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
      contentAlignment = Alignment.Center
    ) {
      Icon(icon, label, Modifier.size(size * 0.45f), tint = if (enabled) tint else tint.copy(alpha = 0.4f))
    }
    Text(
      label, Modifier.padding(top = 6.dp), color = skRole(SkRole.CALL_LABEL),
      fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
    )
  }
}

/** Sizes of the call buttons, as set on the UI page. */
object SkCallSize {
  val decision: Dp @Composable get() = remember { appPrefs.skCallDecisionSize.state }.value.dp
  val control: Dp @Composable get() = remember { appPrefs.skCallControlSize.state }.value.dp
  val small: Dp @Composable get() = remember { appPrefs.skCallSmallSize.state }.value.dp
}

/** Set by “On speaker” on the ringing screen; the running call switches to the speaker once. */
object SkAnswerOnSpeaker {
  @Volatile var wanted = false
}
