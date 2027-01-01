package chat.simplex.common.ui.sk

import chat.simplex.common.ui.sk.Icon
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.AlertManager
import chat.simplex.common.views.helpers.generalGetString
import chat.simplex.common.views.usersettings.showShiroikumaUIModal
import chat.simplex.res.*
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.serialization.json.*
import kotlin.math.roundToInt

/*
 * downstream (shiroikuma): the one look of every list that is narrowed — the black-yellow skill,
 * “Filters” (settled 2026-12-15; 白い熊, 2026-12-16: “Go.” for the chat list and the new chat
 * sheet). Ported from 白い熊 自由作業盤's `ui/components/FilterHead.kt`.
 *
 * The parts: [SkFilterCount] (inside the screen's own search field: “found / total” and, while a
 * filter is on, a small ✕ that clears every filter); [SkFilterShareBar] where the items fall into
 * exclusive states (a tap chooses one, a tap on the chosen one goes back to “All”; held, it shows
 * the state's name and count); [SkFilterRow] (only what is on, as tokens with ✕ — or the pinned
 * filters as thin chips — and the fold button with the number of things that are on);
 * [SkFilterFoldUnder], in place beside the row, one line per group, “All” / “Less”, “Clear”, open
 * until folded. Filtering is live: there is no Apply.
 *
 * With the one-hand UI the head sits at the bottom of the screen and is mirrored: the search field
 * nearest the thumb, then the share bar, the row, and the fold-under opening upwards; the fold
 * button's chevron points the way the fold-under opens.
 *
 * DRAGGING ([SkFilterHeadState]): held and carried, a chip moves, the others making room under the
 * finger; held and let go, it says what it does. In the fold-under a chip moves only within its own
 * group, and the group lines are reordered by dragging their heading; carried into the row, a filter
 * is pinned, carried out of the row, unpinned. Fixed: “All” first. Order and pins are kept per
 * screen in `appPrefs.skFilterLayout` ([SkFilterLayout]), which travels in the UI page's export.
 *
 * MEASURES and COLOURS are the UI page's, section “Filters”. On = a thick frame in the filter's
 * colour, bold text and a soft glow; never a fill.
 */

/** One filter: a chip in the fold-under, a token in the row when it is on. */
data class SkFilterItem(
  val key: String,
  val label: String,
  val color: Color,
  val icon: ImageResource? = null,
  val count: Int? = null,
  val on: Boolean = false,
  /** “All”: stays first in its group, cannot be pinned. */
  val fixed: Boolean = false,
  /** What it does, in a sentence — said when it is held and let go. */
  val note: String? = null,
  /** An action rather than a filter (“Edit lists”): never pinned, never a token. */
  val action: Boolean = false,
  val onToggle: () -> Unit,
)

/** One line of the fold-under: a heading in the group's colour, then its chips. */
data class SkFilterGroup(
  val key: String,
  val name: String,
  val color: Color,
  val icon: ImageResource,
  val items: List<SkFilterItem>,
)

/** One exclusive state, a segment of the share bar. */
data class SkFilterState(
  val key: String,
  val label: String,
  val color: Color,
  val icon: ImageResource,
  val count: Int,
)

/**
 * The order of a head's groups and chips, and its pins — per screen. Stored as JSON:
 * `{"<screen>": {"g": [group keys], "i": {"<group>": [item keys]}, "p": [pinned item keys]}}`.
 * Keys that no longer exist are ignored, new ones follow in their built-in order, so a stored
 * layout never hides a filter added later.
 */
object SkFilterLayout {
  data class Screen(
    val groups: List<String> = emptyList(),
    val items: Map<String, List<String>> = emptyMap(),
    val pins: List<String>? = null,
  )

  fun read(encoded: String?, screen: String): Screen = runCatching {
    if (encoded.isNullOrBlank()) return Screen()
    val o = Json.parseToJsonElement(encoded).jsonObject[screen]?.jsonObject ?: return Screen()
    fun list(e: JsonElement?) = (e as? JsonArray)?.map { it.jsonPrimitive.content }
    val items = (o["i"] as? JsonObject)?.mapValues { (_, v) -> list(v).orEmpty() }.orEmpty()
    Screen(list(o["g"]).orEmpty(), items, list(o["p"]))
  }.getOrDefault(Screen())

  fun write(encoded: String?, screen: String, layout: Screen): String {
    val root = runCatching { Json.parseToJsonElement(encoded ?: "").jsonObject }.getOrDefault(JsonObject(emptyMap()))
    fun arr(l: List<String>) = JsonArray(l.map { JsonPrimitive(it) })
    val fields = mutableMapOf<String, JsonElement>(
      "g" to arr(layout.groups),
      "i" to JsonObject(layout.items.mapValues { (_, v) -> arr(v) }),
    )
    layout.pins?.let { fields["p"] = arr(it) }
    return JsonObject(root + (screen to JsonObject(fields))).toString()
  }

  /** [items] in the stored [order]: known ones first as stored, the rest in their own order. */
  fun <T> arrange(items: List<T>, order: List<String>, key: (T) -> String, fixedFirst: (T) -> Boolean = { false }): List<T> {
    val byKey = items.associateBy(key)
    val head = items.filter(fixedFirst)
    val free = items.filter { !fixedFirst(it) }
    val stored = order.mapNotNull { byKey[it] }.filter { it in free }.distinct()
    return head + stored + free.filter { it !in stored }
  }

  /** [list] with [key] moved to [index] (counted in the list without it). */
  fun moved(list: List<String>, key: String, index: Int): List<String> {
    val rest = list.filter { it != key }
    val at = index.coerceIn(0, rest.size)
    return rest.subList(0, at) + key + rest.subList(at, rest.size)
  }
}

private fun idSet(stored: String?): Set<String> = stored?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

/** The measures of the head, from the UI page. */
private class Measures(
  val thick: Dp, val thin: Dp, val glow: Float, val bar: Dp, val barChosen: Dp,
  val dim: Float, val badge: Dp, val chip: Dp, val panel: Dp,
)

@Composable
private fun measures(): Measures = Measures(
  thick = remember { appPrefs.skFilterOnFrame.state }.value.dp,
  thin = remember { appPrefs.skFilterOffFrame.state }.value.dp,
  glow = remember { appPrefs.skFilterGlow.state }.value / 100f,
  bar = remember { appPrefs.skFilterBar.state }.value.dp,
  barChosen = remember { appPrefs.skFilterBarChosen.state }.value.dp,
  dim = remember { appPrefs.skFilterDim.state }.value / 100f,
  badge = remember { appPrefs.skFilterBadge.state }.value.dp,
  chip = remember { appPrefs.skFilterChip.state }.value.dp,
  panel = remember { appPrefs.skFilterPanelFrame.state }.value.dp,
)

/** The soft light round something chosen: three strokes, fading outwards. */
private fun Modifier.glow(color: Color, on: Boolean, corner: Dp, strength: Float): Modifier = if (!on || strength <= 0f) this else drawBehind {
  val r = corner.toPx()
  for ((i, alpha) in listOf(0.30f, 0.16f, 0.07f).withIndex()) {
    val grow = (i + 1) * 2.5.dp.toPx()
    drawRoundRect(
      color = color.copy(alpha = (alpha * strength).coerceIn(0f, 1f)),
      topLeft = Offset(-grow, -grow),
      size = Size(size.width + 2 * grow, size.height + 2 * grow),
      cornerRadius = CornerRadius(r + grow, r + grow),
      style = Stroke(width = 2.5.dp.toPx()),
    )
  }
}

/** [color] darkened towards black by [factor] (1 = as it is): dimmed, never faded. */
private fun dim(color: Color, factor: Float) = Color(color.red * factor, color.green * factor, color.blue * factor, color.alpha)

// ───────────────────────── the head's state ─────────────────────────

private const val ZONE_ROW = "\u0000row"
private const val ZONE_HEADING = "\u0000heading"

class SkFilterHeadState internal constructor(val screen: String, private val defaultPins: List<String>) {
  val open: Boolean get() = screen in idSet(appPrefs.skFilterOpen.state.value)
  val wide: Boolean get() = screen in idSet(appPrefs.skFilterWide.state.value)

  fun toggle() = setIn(appPrefs.skFilterOpen, !open)
  fun setWideTo(value: Boolean) = setIn(appPrefs.skFilterWide, value)

  private fun setIn(pref: chat.simplex.common.model.SharedPreference<String?>, on: Boolean) {
    val ids = idSet(pref.get())
    val next = if (on) ids + screen else ids - screen
    pref.set(next.joinToString(",").ifEmpty { null })
  }

  /** The layout as stored, or as it stands while a drag rearranges it. */
  internal var layout by mutableStateOf(SkFilterLayout.read(appPrefs.skFilterLayout.get(), screen))
  val pins: List<String> get() = layout.pins ?: defaultPins

  // A drag in progress.
  internal var dragKey by mutableStateOf<String?>(null)
  internal var dragZone by mutableStateOf<String?>(null)
  internal var pointer by mutableStateOf(Offset.Zero)
  private var startPointer = Offset.Zero
  internal var ghost by mutableStateOf<SkFilterItem?>(null)
  internal var ghostHeading by mutableStateOf<SkFilterGroup?>(null)
  internal val bounds = mutableStateMapOf<String, Rect>()
  internal var rowBounds by mutableStateOf(Rect.Zero)

  internal val shownItems = mutableMapOf<String, List<String>>()
  internal var shownGroups: List<String> = emptyList()
  internal val fixedKeys = mutableMapOf<String, Set<String>>()

  internal fun boundsKey(zone: String, key: String) = "$zone|$key"
  private fun isFixed(zone: String, key: String) = key in (fixedKeys[zone] ?: emptySet())

  internal fun start(zone: String, key: String, localOffset: Offset, item: SkFilterItem?, heading: SkFilterGroup?) {
    val b = bounds[boundsKey(zone, key)] ?: return
    dragZone = zone
    dragKey = key
    pointer = b.topLeft + localOffset
    startPointer = pointer
    ghost = item
    ghostHeading = heading
  }

  internal fun move(by: Offset) {
    val key = dragKey ?: return
    val zone = dragZone ?: return
    pointer += by
    when (zone) {
      ZONE_HEADING -> {
        // Group lines: by the pointer's height among the other headings' centres.
        val others = shownGroups.filter { it != key }
        val index = others.count { other -> (bounds[boundsKey(ZONE_HEADING, other)]?.center?.y ?: Float.MAX_VALUE) < pointer.y }
        val next = SkFilterLayout.moved(shownGroups, key, index)
        if (next != layout.groups) layout = layout.copy(groups = next)
      }
      ZONE_ROW -> {
        if (!rowBounds.inflate(24f).contains(pointer)) return
        val others = pins.filter { it != key }
        val index = others.count { other -> (bounds[boundsKey(ZONE_ROW, other)]?.center?.x ?: Float.MAX_VALUE) < pointer.x }
        val next = SkFilterLayout.moved(pins, key, index)
        if (next != pins) layout = layout.copy(pins = next)
      }
      else -> {
        // Within its own group only: the others make room under the finger.
        if (rowBounds.contains(pointer)) return
        val order = shownItems[zone] ?: return
        val movable = order.filter { k -> k != key && bounds[boundsKey(zone, k)] != null && !isFixed(zone, k) }
        val index = movable.count { other ->
          val c = bounds[boundsKey(zone, other)]!!
          c.bottom < pointer.y || (c.top <= pointer.y && c.center.x < pointer.x)
        }
        val free = order.filter { !isFixed(zone, it) }
        val next = SkFilterLayout.moved(free, key, index)
        if (next != free) layout = layout.copy(items = layout.items + (zone to next))
      }
    }
  }

  internal fun end(density: Float) {
    val key = dragKey ?: return
    val zone = dragZone ?: return
    val moved = (pointer - startPointer).getDistance() > 12f * density
    if (!moved) {
      // Held and let go: it says what it does.
      if (zone == ZONE_HEADING) ghostHeading?.let { showHeadingHelp(it) } else ghost?.let { showItemHelp(it) }
    } else when (zone) {
      ZONE_ROW -> if (!rowBounds.inflate(24f * density).contains(pointer)) {
        layout = layout.copy(pins = pins - key) // carried out of the row: unpinned
      }
      ZONE_HEADING -> Unit
      else -> if (rowBounds.inflate(12f * density).contains(pointer) && ghost?.fixed != true && ghost?.action != true) {
        // Carried into the row: pinned, where it was dropped among the pins.
        val others = pins.filter { it != key }
        val index = others.count { other -> (bounds[boundsKey(ZONE_ROW, other)]?.center?.x ?: Float.MAX_VALUE) < pointer.x }
        layout = layout.copy(pins = SkFilterLayout.moved(pins, key, index))
      }
    }
    dragKey = null
    dragZone = null
    ghost = null
    ghostHeading = null
    if (moved) save()
  }

  /** A tap on [item]. The chip sees the lifting finger before the drag does: one that was held and never moved says what it does. */
  internal fun tapped(item: SkFilterItem) {
    if (dragKey == null) item.onToggle() else { val held = ghost; cancel(); held?.let { showItemHelp(it) } }
  }

  internal fun cancel() {
    dragKey = null
    dragZone = null
    ghost = null
    ghostHeading = null
    layout = SkFilterLayout.read(appPrefs.skFilterLayout.get(), screen)
  }

  private fun save() {
    appPrefs.skFilterLayout.set(SkFilterLayout.write(appPrefs.skFilterLayout.get(), screen, layout))
  }

  /** Pick up a change made elsewhere (Maintenance → “Reset filter order”, an import). */
  internal fun reload(encoded: String?) {
    if (dragKey == null) layout = SkFilterLayout.read(encoded, screen)
  }
}

/** The head's state for [screen]: fold-under, order and pins, drag. [defaultPins]: the row's chips before any pinning. */
@Composable
fun rememberSkFilterHead(screen: String, defaultPins: List<String>): SkFilterHeadState {
  val head = remember(screen) { SkFilterHeadState(screen, defaultPins) }
  val stored = remember { appPrefs.skFilterLayout.state }.value
  LaunchedEffect(stored) { head.reload(stored) }
  return head
}

private fun showItemHelp(item: SkFilterItem) {
  val how = generalGetString(if (item.action) MR.strings.sk_fl_help_action else if (item.fixed) MR.strings.sk_fl_help_fixed else MR.strings.sk_fl_help_chip)
  showHelp(item.label, (item.note?.let { "$it\n\n" } ?: "") + how)
}

private fun showHeadingHelp(group: SkFilterGroup) = showHelp(group.name, generalGetString(MR.strings.sk_fl_help_heading))

private fun showHelp(title: String, text: String) {
  AlertManager.shared.showAlertDialog(
    title = title,
    text = text,
    confirmText = generalGetString(MR.strings.sk_fl_ui_page),
    onConfirm = { showShiroikumaUIModal() },
    dismissText = generalGetString(MR.strings.ok),
    parseHtml = false,
  )
}

/** Hold, carry, let go — on a chip ([zone] = its group or the row) or a group heading. */
private fun Modifier.draggableFilter(
  head: SkFilterHeadState,
  zone: String,
  key: String,
  item: SkFilterItem?,
  heading: SkFilterGroup?,
  density: Float,
  onHold: () -> Unit,
): Modifier = this
  .onGloballyPositioned { head.bounds[head.boundsKey(zone, key)] = it.boundsInWindow() }
  .pointerInput(zone, key, item, heading) {
    detectDragGesturesAfterLongPress(
      onDragStart = { offset -> onHold(); head.start(zone, key, offset, item, heading) },
      onDrag = { change, amount -> change.consume(); head.move(amount) },
      onDragEnd = { head.end(density) },
      onDragCancel = { head.cancel() },
    )
  }
  .alpha(if (head.dragKey == key && head.dragZone == zone) 0.25f else 1f)

// ───────────────────────── the parts ─────────────────────────

/**
 * What the filter look adds inside a screen's own search field, at its right: the count (found
 * bold, total dim) and, while a filter is on, a small ✕ that clears every filter. The field's own
 * ✕ (upstream's) empties the text only.
 */
@Composable
fun SkFilterCount(found: Int, total: Int?, anythingOn: Boolean, onClearAll: () -> Unit) {
  val countColor = skRole(SkRole.FILTER_COUNT)
  val dimText = skRole(SkRole.FILTER_HELP)
  if (anythingOn) {
    Icon(
      painterResource(MR.images.ic_close),
      contentDescription = stringResource(MR.strings.sk_fl_clear_all),
      tint = skRole(SkRole.FILTER_ON),
      modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onClearAll).padding(6.dp),
    )
  }
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = countColor)) { append(found.toString()) }
      if (total != null) withStyle(SpanStyle(color = dimText)) { append(" / $total") }
    },
    fontSize = 14.sp,
    maxLines = 1,
    modifier = Modifier.padding(start = 4.dp, end = 12.dp),
  )
}

/** The frame round a screen's search field: rounded, thin, in the filters' “off” colour. */
@Composable
fun Modifier.skFilterFieldFrame(): Modifier {
  val m = measures()
  val shape = RoundedCornerShape(50)
  return this
    .padding(horizontal = 8.dp, vertical = 4.dp)
    .border(BorderStroke(m.thin, skRole(SkRole.FILTER_OFF)), shape)
    .clip(shape)
}

/**
 * The share bar: one rounded segment per state, as wide as its share, at least wide enough to hit.
 * A tap chooses that state, a tap on the chosen one goes back to “All”; held, it shows the state's
 * name and count. The chosen segment is thicker and glows, the others dim.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SkFilterShareBar(
  states: List<SkFilterState>,
  chosen: String?,
  onChoose: (String?) -> Unit,
  modifier: Modifier = Modifier,
  bubbleAbove: Boolean = true,
) {
  val m = measures()
  val shown = states.filter { it.count > 0 || it.key == chosen }
  if (shown.isEmpty()) return
  val total = shown.sumOf { maxOf(it.count, 1) }.toFloat()
  var held by remember { mutableStateOf<String?>(null) }
  Box(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
    Layout(
      content = {
        shown.forEach { state ->
          val isChosen = state.key == chosen
          val colour = if (chosen != null && !isChosen) dim(state.color, m.dim) else state.color
          Box(
            Modifier
              .height(maxOf(22.dp, m.barChosen + 10.dp))
              .combinedClickable(
                onClick = { held = null; onChoose(if (isChosen) null else state.key) },
                onLongClick = { held = if (held == state.key) null else state.key },
              )
              .semantics { contentDescription = "${state.label} ${state.count}" },
            contentAlignment = Alignment.Center,
          ) {
            val h = if (isChosen) m.barChosen else m.bar
            Box(
              Modifier
                .fillMaxWidth()
                .height(h)
                .glow(state.color, isChosen, h / 2, m.glow)
                .clip(RoundedCornerShape(h / 2))
                .background(colour),
            )
          }
        }
      },
    ) { measurables, constraints ->
      val gap = 4.dp.roundToPx()
      val least = 18.dp.roundToPx()
      val free = (constraints.maxWidth - gap * (shown.size - 1)).coerceAtLeast(least * shown.size)
      val widths = shown.map { (free * maxOf(it.count, 1) / total).toInt().coerceAtLeast(least) }.toMutableList()
      val over = widths.sum() - free
      if (over > 0) {
        val big = widths.indices.maxBy { widths[it] }
        widths[big] = (widths[big] - over).coerceAtLeast(least)
      } else if (over < 0) {
        widths[widths.lastIndex] -= over
      }
      val placeables = measurables.mapIndexed { i, mm -> mm.measure(constraints.copy(minWidth = widths[i], maxWidth = widths[i])) }
      val height = placeables.maxOf { it.height }
      layout(constraints.maxWidth, height) {
        var x = 0
        placeables.forEach { p -> p.place(x, 0); x += p.width + gap }
      }
    }
    val heldState = shown.firstOrNull { it.key == held }
    if (heldState != null) {
      Row(
        Modifier
          .align(Alignment.TopEnd)
          .offset(y = if (bubbleAbove) (-30).dp else 26.dp)
          .background(MaterialTheme.colors.background, RoundedCornerShape(14.dp))
          .border(BorderStroke(m.thin, heldState.color), RoundedCornerShape(14.dp))
          .clickable { held = null }
          .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(painterResource(heldState.icon), contentDescription = null, tint = heldState.color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("${heldState.label} ${heldState.count}", color = heldState.color, fontSize = 13.sp)
      }
    }
  }
}

/** A filter chip, or a token in the row (with ✕). Outlined, never filled; on = thick, bold, glow. */
@Composable
fun SkFilterChip(
  label: String,
  color: Color,
  on: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageResource? = null,
  count: Int? = null,
  closable: Boolean = false,
  iconRotation: Float = 0f,
) {
  val m = measures()
  val shape = RoundedCornerShape(50)
  val offFrame = skRole(SkRole.FILTER_OFF)
  val frame = if (on) color else dim(color, 0.75f).takeIf { color != skRole(SkRole.FILTER_ON) } ?: offFrame
  Row(
    modifier = modifier
      .heightIn(min = m.chip)
      .glow(color, on, m.chip / 2, m.glow)
      .clip(shape)
      .border(BorderStroke(if (on) m.thick else m.thin, frame), shape)
      .clickable(onClick = onClick)
      .padding(horizontal = 11.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(16.dp).rotate(iconRotation))
      Spacer(Modifier.width(6.dp))
    }
    Text(
      label,
      color = if (on) color else skRole(SkRole.FILTER_LABEL),
      fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
      fontSize = 14.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.widthIn(max = 220.dp),
    )
    if (count != null) {
      Spacer(Modifier.width(7.dp))
      Box(Modifier.width(1.dp).height(14.dp).background(dim(color, 0.7f)))
      Spacer(Modifier.width(7.dp))
      Text(count.toString(), color = color, fontSize = 13.sp)
    }
    if (closable) {
      Spacer(Modifier.width(6.dp))
      Icon(painterResource(MR.images.ic_close), contentDescription = stringResource(MR.strings.sk_fl_switch_off), tint = color, modifier = Modifier.size(14.dp))
    }
  }
}

/** The pinned items of [groups], in the order they were pinned. */
private fun pinnedItems(head: SkFilterHeadState, groups: List<SkFilterGroup>): List<SkFilterItem> {
  val all = groups.flatMap { it.items }.associateBy { it.key }
  return head.pins.mapNotNull { all[it] }.filter { !it.fixed && !it.action }
}

/**
 * The filter row: in the middle only what is on, as tokens — or, when nothing is, the pinned
 * filters as thin chips (carried here from the fold-under; carried back out, unpinned), or the
 * words “No filter is on”; at the right the fold button, with the number of things that are on.
 * [opensUp]: the fold-under opens above the row (one-hand UI).
 */
@Composable
fun SkFilterRow(
  head: SkFilterHeadState,
  tokens: List<SkFilterItem>,
  groups: List<SkFilterGroup>,
  opensUp: Boolean,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current.density
  val haptic = LocalHapticFeedback.current
  val pinned = pinnedItems(head, groups)
  Row(
    modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp)
      .onGloballyPositioned { head.rowBounds = it.boundsInWindow() },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 6.dp, horizontal = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      when {
        tokens.isNotEmpty() -> tokens.forEach {
          key(it.key) { SkFilterChip(it.label, it.color, on = true, onClick = it.onToggle, icon = it.icon, closable = true) }
        }
        pinned.isNotEmpty() -> pinned.forEach { item ->
          key(item.key) {
            SkFilterChip(
              item.label, item.color, on = false, onClick = { head.tapped(item) }, icon = item.icon, count = item.count,
              modifier = Modifier.draggableFilter(head, ZONE_ROW, item.key, item, null, density) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              },
            )
          }
        }
        else -> Text(stringResource(MR.strings.sk_fl_no_filter), color = skRole(SkRole.FILTER_HELP), fontSize = 14.sp)
      }
    }
    Spacer(Modifier.width(8.dp))
    FoldButton(open = head.open, opensUp = opensUp, badge = tokens.size, onClick = { head.toggle() })
  }
}

@Composable
private fun FoldButton(open: Boolean, opensUp: Boolean, badge: Int, onClick: () -> Unit) {
  val m = measures()
  val accent = skRole(SkRole.FILTER_ON)
  val badgeColor = skRole(SkRole.FILTER_BADGE)
  // the chevron points the way the fold-under will move: out when folded, back when open
  val pointsUp = if (opensUp) !open else open
  Box {
    Box(
      Modifier
        .size(38.dp)
        .glow(skRole(SkRole.FILTER_GLOW), open, 19.dp, m.glow)
        .clip(CircleShape)
        .border(BorderStroke(if (open) m.thick else m.thin, if (open) accent else skRole(SkRole.FILTER_OFF)), CircleShape)
        .clickable(onClick = onClick)
        .semantics { contentDescription = generalGetString(if (open) MR.strings.sk_fl_fold else MR.strings.sk_fl_unfold) },
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(MR.images.ic_keyboard_arrow_down), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp).rotate(if (pointsUp) 180f else 0f))
    }
    if (badge > 0) {
      Box(
        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(m.badge).background(badgeColor, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          badge.toString(),
          color = if (badgeColor.red * 0.299f + badgeColor.green * 0.587f + badgeColor.blue * 0.114f > 0.5f) Color.Black else Color.White,
          fontSize = (m.badge.value * 0.62f).sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/**
 * What the fold button opens, in place beside the row: one line per group (sideways scrolling, or
 * wrapped when “All” is chosen at the foot), one dim line of help and “Clear”. Chips and headings
 * are dragged as [SkFilterHeadState] says.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkFilterFoldUnder(
  head: SkFilterHeadState,
  groups: List<SkFilterGroup>,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val m = measures()
  val accent = skRole(SkRole.FILTER_ON)
  val density = LocalDensity.current.density
  val haptic = LocalHapticFeedback.current
  val wide = head.wide
  val arranged = SkFilterLayout.arrange(groups, head.layout.groups, { it.key })
  head.shownGroups = arranged.map { it.key }
  Column(
    modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 4.dp)
      .background(MaterialTheme.colors.background, RoundedCornerShape(14.dp))
      .border(BorderStroke(m.panel, skRole(SkRole.FILTER_OFF)), RoundedCornerShape(14.dp))
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    arranged.forEach { group ->
      key(group.key) {
        val items = SkFilterLayout.arrange(group.items, head.layout.items[group.key].orEmpty(), { it.key }, fixedFirst = { it.fixed })
        head.shownItems[group.key] = items.map { it.key }
        head.fixedKeys[group.key] = items.filter { it.fixed }.map { it.key }.toSet()
        Row(verticalAlignment = if (wide) Alignment.Top else Alignment.CenterVertically) {
          Row(
            Modifier
              .width(96.dp)
              .padding(top = if (wide) 6.dp else 0.dp)
              .draggableFilter(head, ZONE_HEADING, group.key, null, group, density) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(painterResource(group.icon), contentDescription = null, tint = group.color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(group.name, color = group.color, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
          }
          val chip: @Composable (SkFilterItem) -> Unit = { item ->
            key(item.key) {
              SkFilterChip(
                item.label, item.color, item.on, { if (item.fixed) item.onToggle() else head.tapped(item) }, icon = item.icon, count = item.count,
                modifier = if (item.fixed) Modifier.onGloballyPositioned { c ->
                  head.bounds[head.boundsKey(group.key, item.key)] = c.boundsInWindow()
                } else Modifier.draggableFilter(head, group.key, item.key, item, null, density) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
              )
            }
          }
          if (wide) {
            FlowRow(
              Modifier.weight(1f).padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { items.forEach { chip(it) } }
          } else {
            val scroll = rememberScrollState()
            // on opening, each line scrolls to its chosen chip
            LaunchedEffect(Unit) {
              val firstOn = items.indexOfFirst { it.on && !it.fixed }
              if (firstOn > 0) {
                head.bounds[head.boundsKey(group.key, items[firstOn].key)]?.let { b ->
                  head.bounds[head.boundsKey(group.key, items.first().key)]?.let { f -> scroll.scrollTo((b.left - f.left).roundToInt()) }
                }
              }
            }
            Row(
              Modifier.weight(1f).horizontalScroll(scroll).padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { items.forEach { chip(it) } }
          }
        }
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      SkFilterChip(
        stringResource(if (wide) MR.strings.sk_fl_less else MR.strings.sk_fl_all), accent, on = false, onClick = { head.setWideTo(!wide) },
        icon = MR.images.ic_keyboard_arrow_down, iconRotation = if (wide) 180f else 0f,
      )
      Text(
        stringResource(MR.strings.sk_fl_help),
        color = skRole(SkRole.FILTER_HELP),
        fontSize = 12.sp,
        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        maxLines = 2,
      )
      SkFilterChip(stringResource(MR.strings.sk_fl_clear), accent, on = false, onClick = onClear, icon = MR.images.ic_close)
    }
  }
}

/**
 * What floats under the finger while a chip or heading is carried. Placed last in the screen's
 * outermost [Box], so it is drawn above everything.
 */
@Composable
fun BoxScope.SkFilterDragLayer(head: SkFilterHeadState) {
  var origin by remember { mutableStateOf(Offset.Zero) }
  Box(Modifier.matchParentSize().onGloballyPositioned { origin = it.boundsInWindow().topLeft })
  val item = head.ghost
  val heading = head.ghostHeading
  if (head.dragKey != null && (item != null || heading != null)) {
    val at = head.pointer - origin
    Box(Modifier.offset { IntOffset((at.x - 40.dp.toPx()).roundToInt(), (at.y - 24.dp.toPx()).roundToInt()) }) {
      if (item != null) {
        SkFilterChip(item.label, item.color, on = true, onClick = {}, icon = item.icon, count = item.count)
      } else if (heading != null) {
        SkFilterChip(heading.name, heading.color, on = true, onClick = {}, icon = heading.icon)
      }
    }
  }
}
