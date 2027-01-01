package chat.simplex.common.views.helpers.skshare

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.showToast
import chat.simplex.common.ui.sk.SkMenuRow
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.skfiles.SkPill
import chat.simplex.common.views.helpers.skfiles.skPillFrame
import chat.simplex.common.views.helpers.skfiles.skPillShape
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun activityOf(context: Context): Activity? = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()

/** Draws the share dialog that [SkShare] asks for. Placed once at the root of the app's window. */
@Composable
fun SkShareHost() {
  val activity = activityOf(LocalContext.current) ?: return
  DisposableEffect(activity) {
    SkShare.hosted = activity
    onDispose { if (SkShare.hosted === activity) SkShare.hosted = null }
  }
  val request = SkShare.request ?: return
  SkShareDialog(activity, request.send) { SkShare.request = null }
}

/** What stands over the dialog. */
private sealed interface Over {
  class Of(val target: SkShareTarget) : Over
  /** The editor; [isNew]: of a protected destination that is not kept yet. */
  class Edit(val target: SkShareTarget, val isNew: Boolean = false) : Over
  data object Add : Over
  data object Hidden : Over
}

private val EDGE = 13.dp
/** Around a pill. */
private val GAP = 3.dp
private val FRAME = 3.dp

/**
 * The share dialog: every app that takes what is shared as an outlined pill with its own icon, two beside each other from
 * 600 dp on. Held and moved, a pill finds its place, which is kept; held and let go, it shows its menu. "Add…" is always the
 * last. The list runs to the frame and fades where more follows; Cancel and the count float over it.
 */
@Composable
private fun SkShareDialog(activity: Activity, send: Intent, onDismiss: () -> Unit) {
  val density = LocalDensity.current
  val iconPx = with(density) { 28.dp.roundToPx() }
  val columns = if (LocalConfiguration.current.screenWidthDp >= 600) 2 else 1
  var again by remember { mutableIntStateOf(0) }
  var over by remember { mutableStateOf<Over?>(null) }
  val targets = remember { mutableStateListOf<SkShareTarget>() }
  // names and icons of some thirty apps are read from their packages: not on the drawing thread
  val ready by produceState(false, again) {
    val found = withContext(Dispatchers.IO) { SkShareTargets.of(activity, send, iconPx) }
    targets.clear(); targets.addAll(found); value = true
  }
  var picking by remember { mutableStateOf("") }
  val unnamed = stringResource(MR.strings.sk_share_unnamed); val gone = stringResource(MR.strings.sk_share_app_gone); val exists = stringResource(MR.strings.sk_share_exists)
  val pick = rememberLauncherForActivityResult(SkPickDestination()) { picked ->
    if (picked != null) {
      val link = SkShareLink(picking, picked.destination, picked.label ?: unnamed, picked.picture)
      when {
        SkShareTargets.links.any { it.key == link.key } -> showToast(exists)
        // nothing of a protected contact is kept before it was looked at
        picked.isProtected -> over = Over.Edit(SkShareTargets.target(activity, link, iconPx), isNew = true)
        else -> { SkShareTargets.save(null, link, null); again++ }
      }
    }
  }
  val editsRaw = appPrefs.skShareEdits.state.value
  val edits = remember(editsRaw) { SkShareTargets.edits }
  if (!ready) return

  val keep = { SkShareTargets.keepOrder(targets.map { it.key }) }
  fun move(from: Int, to: Int) { targets.add(to, targets.removeAt(from)); keep() }

  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT) }
    // clear of the bars at both ends; a tap beside the panel closes it
    Box(
      Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)).padding(horizontal = 16.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      val shape = RoundedCornerShape(24.dp)
      Column(
        Modifier.widthIn(max = if (columns == 2) 620.dp else 420.dp).fillMaxWidth().clip(shape).background(skRole(SkRole.DIALOG_GROUND))
          .border(FRAME, skRole(SkRole.DIALOG_FRAME), shape)
          .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(FRAME),
      ) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          val ink = skRole(SkRole.DIALOG_TITLE)
          Icon(Icons.Rounded.Share, null, tint = ink, modifier = Modifier.size(24.dp))
          Spacer(Modifier.width(10.dp))
          Text(stringResource(MR.strings.sk_share_title), color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        Targets(targets, edits, columns, Modifier.weight(1f, fill = false), onKeep = keep, onMenu = { over = Over.Of(it) }, onAdd = { over = Over.Add }, onCancel = onDismiss) {
          onDismiss(); SkShareTargets.send(activity, send, it)
        }
      }
    }
    when (val o = over) {
      null -> {}
      is Over.Of -> Menu(o.target.shownName(edits[o.target.key]), { over = null }, o.target, edits[o.target.key]) {
        val at = targets.indexOfFirst { it.key == o.target.key }
        MenuItem(stringResource(MR.strings.sk_share_edit), Icons.Rounded.Edit, skRole(SkRole.ICON_CONTACT), opens = true) { over = Over.Edit(o.target) }
        if (at > 0) MenuItem(stringResource(MR.strings.sk_share_to_top), Icons.Rounded.VerticalAlignTop) { over = null; move(at, 0) }
        if (at in 0 until targets.lastIndex) MenuItem(stringResource(MR.strings.sk_share_to_bottom), Icons.Rounded.VerticalAlignBottom) { over = null; move(at, targets.lastIndex) }
        if (SkShareTargets.order.isNotEmpty()) MenuItem(stringResource(MR.strings.sk_share_reset_order), Icons.Rounded.RestartAlt, skRole(SkRole.ICON_MESSAGE)) { over = null; SkShareTargets.resetOrder(); again++ }
        val link = o.target.link
        if (link != null) MenuItem(stringResource(MR.strings.sk_share_remove), Icons.Rounded.Delete, destructive = true) { over = null; SkShareTargets.remove(link); again++ }
        else MenuItem(stringResource(MR.strings.sk_share_hide), Icons.Rounded.VisibilityOff, skRole(SkRole.ICON_BLOCK)) { over = null; SkShareTargets.hide(o.target.key, true); again++ }
      }
      is Over.Edit -> SkShareEditor(o.target, o.isNew, isProtected = o.isNew, onDismiss = { over = null }) { over = null; again++ }
      Over.Add -> {
        val offering = remember { SkShareTargets.offering(activity) }; val hidden = SkShareTargets.hidden.size
        Menu(stringResource(MR.strings.sk_share_add_title), { over = null }) {
          offering.forEach { (app, label) ->
            MenuItem(stringResource(MR.strings.sk_share_target_in, label), Icons.Rounded.AddCircleOutline, skRole(SkRole.ICON_SHARE), opens = true) {
              over = null; picking = app
              runCatching { pick.launch(app to null) }.onFailure { showToast(gone) }
            }
          }
          if (hidden > 0) MenuItem(stringResource(MR.strings.sk_share_hidden, hidden), Icons.Rounded.Visibility, opens = true) { over = Over.Hidden }
          if (offering.isEmpty() && hidden == 0) Text(stringResource(MR.strings.sk_share_nothing_to_add), color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp, modifier = Modifier.padding(horizontal = 8.dp))
        }
      }
      Over.Hidden -> Menu(stringResource(MR.strings.sk_share_hidden_title), { over = null }) {
        SkShareTargets.hidden.forEach { key ->
          MenuItem(remember(key) { SkShareTargets.label(activity, key) }, Icons.Rounded.Visibility) { over = null; SkShareTargets.hide(key, false); again++ }
        }
      }
    }
  }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, tint: Color = Color.Unspecified, destructive: Boolean = false, opens: Boolean = false, onClick: () -> Unit) =
  SkMenuRow(onClick, destructive = destructive, opens = opens, leading = { ink -> Icon(icon, null, Modifier.size(22.dp), tint = if (tint == Color.Unspecified || destructive) ink else tint) }) { ink ->
    Text(label, color = ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
  }

/** The menu of a pill, headed by the pill's own icon and name, or of "Add…", over the dialog. */
@Composable
private fun Menu(title: String, onDismiss: () -> Unit, target: SkShareTarget? = null, edit: SkShareEdit? = null, rows: @Composable ColumnScope.() -> Unit) {
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    val shape = RoundedCornerShape(24.dp)
    Column(
      Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth().clip(shape).background(skRole(SkRole.MENU_GROUND))
        .border(FRAME, skRole(SkRole.MENU_FRAME), shape).padding(vertical = 16.dp, horizontal = 12.dp),
    ) {
      Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (target != null) { SkShareIcon(target, edit, 28.dp); Spacer(Modifier.width(10.dp)) }
        Text(title, color = skRole(SkRole.DIALOG_TITLE), fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
      }
      Spacer(Modifier.height(12.dp))
      Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { rows() }
      Row(Modifier.fillMaxWidth().padding(top = 12.dp, end = 8.dp), horizontalArrangement = Arrangement.End) {
        SkPill(stringResource(MR.strings.cancel_verb), icon = Icons.Rounded.Close, onClick = onDismiss)
      }
    }
  }
}

/** The pill that is held: which one, where the finger is, and where in the pill it took hold. */
private class Held(val key: String, finger: Offset, val grab: Offset) {
  var finger by mutableStateOf(finger)
  var moved = false
}

@Composable
private fun Targets(
  targets: MutableList<SkShareTarget>, edits: Map<String, SkShareEdit>, columns: Int, modifier: Modifier,
  onKeep: () -> Unit, onMenu: (SkShareTarget) -> Unit, onAdd: () -> Unit, onCancel: () -> Unit, onSend: (SkShareTarget) -> Unit,
) {
  val density = LocalDensity.current; val haptic = LocalHapticFeedback.current
  val state = rememberLazyGridState()
  var held by remember { mutableStateOf<Held?>(null) }
  var cancelTall by remember { mutableStateOf(36.dp) }
  val ground = skRole(SkRole.DIALOG_GROUND)
  val side = EDGE - FRAME; val top = 4.dp; val bottom = cancelTall + 10.dp
  val pads = with(density) { Offset(side.toPx(), top.toPx()) }
  // the pixels of the list above what is shown of it, and below: every line is equally high
  val beyond by remember(columns, bottom) {
    derivedStateOf {
      val line = state.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
      val above = state.firstVisibleItemIndex / columns * line + state.firstVisibleItemScrollOffset
      val all = (targets.size + columns) / columns * line + with(density) { (top + bottom).roundToPx() }
      (if (state.canScrollBackward) above.toFloat() else 0f) to (if (state.canScrollForward) (all - state.layoutInfo.viewportSize.height - above).coerceAtLeast(1).toFloat() else 0f)
    }
  }
  /** Puts the held pill in the place of the one it lies over. */
  fun swap() {
    val h = held ?: return
    val from = targets.indexOfFirst { it.key == h.key }
    val under = state.layoutInfo.visibleItemsInfo.firstOrNull { i -> (h.finger - Offset(i.offset.x.toFloat(), i.offset.y.toFloat())).let { it.x >= 0 && it.y >= 0 && it.x < i.size.width && it.y < i.size.height } } ?: return
    if (from < 0 || under.index == from || under.index >= targets.size) return
    // the list would follow a first pill that moves away
    if (from == state.firstVisibleItemIndex || under.index == state.firstVisibleItemIndex) state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
    targets.add(under.index, targets.removeAt(from))
  }
  BoxWithConstraints(modifier.fillMaxWidth()) {
    LaunchedEffect(held) {
      // near an end the list moves on under the held pill
      val h = held ?: return@LaunchedEffect
      val zone = with(density) { 48.dp.toPx() }; val step = with(density) { 8.dp.toPx() }
      while (true) {
        withFrameNanos { }
        val y = h.finger.y + pads.y; val tall = state.layoutInfo.viewportSize.height
        val by = when { !h.moved -> 0f; y < zone -> -step; y > tall - zone -> step; else -> 0f }
        if (by != 0f && state.scrollBy(by) != 0f) swap()
      }
    }
    LazyVerticalGrid(
      GridCells.Fixed(columns),
      Modifier.fillMaxWidth().drawWithContent {
        // the list comes out of the ground and goes back into it, wherever more of it follows
        drawContent()
        val (above, below) = beyond; val high = 48.dp.toPx(); val low = 80.dp.toPx()
        if (above > 0) drawRect(Brush.verticalGradient(listOf(ground.copy(alpha = minOf(1f, above / high)), ground.copy(alpha = 0f)), 0f, high), size = Size(size.width, high))
        if (below > 0) drawRect(Brush.verticalGradient(listOf(ground.copy(alpha = 0f), ground.copy(alpha = minOf(1f, below / low))), size.height - low, size.height), Offset(0f, size.height - low), Size(size.width, low))
      }.pointerInput(columns, pads) {
        detectDragGesturesAfterLongPress(
          onDragStart = { at ->
            val finger = at - pads
            val item = state.layoutInfo.visibleItemsInfo.firstOrNull { i -> finger.x >= i.offset.x && finger.y >= i.offset.y && finger.x < i.offset.x + i.size.width && finger.y < i.offset.y + i.size.height }
            targets.getOrNull(item?.index ?: -1)?.let {
              held = Held(it.key, finger, finger - Offset(item!!.offset.x.toFloat(), item.offset.y.toFloat()))
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
          },
          onDragEnd = {
            val h = held; held = null
            if (h != null) { if (h.moved) onKeep() else targets.firstOrNull { it.key == h.key }?.let(onMenu) }
          },
          onDragCancel = { if (held?.moved == true) onKeep(); held = null },
        ) { change, by ->
          held?.let { h ->
            change.consume()
            h.finger += by
            val start = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == h.key }?.offset
            if (!h.moved && start != null) h.moved = (h.finger - h.grab - Offset(start.x.toFloat(), start.y.toFloat())).getDistance() > viewConfiguration.touchSlop
            if (h.moved) swap()
          }
        }
      },
      state, contentPadding = PaddingValues(start = side, end = side, top = top, bottom = bottom), userScrollEnabled = held == null,
    ) {
      itemsIndexed(targets, key = { _, t -> t.key }) { _, t ->
        val mine = held?.takeIf { it.key == t.key }; val edit = edits[t.key]
        Pill(
          t.shownName(edit), thick = mine != null,
          if (mine == null) Modifier.animateItem() else Modifier.zIndex(1f).graphicsLayer {
            val at = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == t.key }?.offset ?: return@graphicsLayer
            translationX = mine.finger.x - mine.grab.x - at.x; translationY = mine.finger.y - mine.grab.y - at.y
          },
          onMenu = { onMenu(t) },
          // the finger that let go of a held pill has not tapped it
          // a pill held with a still finger: its tap takes the lifting finger, and that opens the menu
          onClick = { val h = held; if (h == null) onSend(t) else if (!h.moved) onMenu(t) },
          frame = shareFrameColor(edit), ink = shareTextColor(edit),
          icon = { SkShareIcon(t, edit, 28.dp) },
        )
      }
      item(key = "\nadd") {
        Pill(stringResource(MR.strings.sk_share_add), thick = false, Modifier, opens = true, onClick = onAdd, icon = { Icon(Icons.Rounded.AddCircleOutline, null, tint = skRole(SkRole.ICON_SHARE), modifier = Modifier.size(28.dp)) })
      }
    }
    Bar(state, beyond, Modifier.align(Alignment.TopEnd))
    Row(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp - FRAME, bottom = 8.dp - FRAME), verticalAlignment = Alignment.Top) {
      val count by remember {
        derivedStateOf {
          val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
          if (last < 0 || beyond.first + beyond.second <= 0f) "" else "${minOf(last + 1, targets.size)}/${targets.size}"
        }
      }
      if (count.isNotEmpty()) {
        // its middle stands level with the top edge of Cancel
        SkFloatingCount(count, Modifier.layout { m, c -> val p = m.measure(c); layout(p.width, 0) { p.place(0, -p.height / 2) } })
        Spacer(Modifier.width(12.dp))
      }
      Box(Modifier.onSizeChanged { cancelTall = with(density) { it.height.toDp() } }.clip(skPillShape()).background(ground)) {
        SkPill(stringResource(MR.strings.cancel_verb), onClick = onCancel)
      }
    }
  }
}

@Composable
private fun Pill(label: String, thick: Boolean, modifier: Modifier, opens: Boolean = false, onMenu: (() -> Unit)? = null, onClick: () -> Unit,
  frame: Color = skRole(SkRole.MENU_ROW_FRAME), ink: Color = skRole(SkRole.MENU_LABEL), icon: @Composable () -> Unit) {
  val shape = skPillShape(); val menu = stringResource(MR.strings.sk_share_menu)
  Row(
    modifier.padding(GAP).fillMaxWidth().heightIn(min = 42.dp).clip(shape).background(skRole(SkRole.DIALOG_GROUND)).skPillFrame(thick, frame, shape)
      .clickable(role = Role.Button, onClick = onClick).then(if (onMenu == null) Modifier else Modifier.semantics { onLongClick(menu) { onMenu(); true } })
      .padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    icon()
    Spacer(Modifier.width(10.dp))
    Text(label, color = ink, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    if (opens) Text("›", color = ink, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
  }
}

/** The scroll bar in the gap between the pills and the frame: a grip on a thin line. Only the grip is dragged. */
@Composable
private fun BoxScope.Bar(state: LazyGridState, beyond: Pair<Float, Float>, modifier: Modifier) {
  val room = beyond.first + beyond.second
  if (room <= 0f) return
  val density = LocalDensity.current
  val tall = with(density) { state.layoutInfo.viewportSize.height.toDp() } - 4.dp
  val grip = minOf(72.dp, tall / 3); val way = tall - grip
  var pulled by remember { mutableFloatStateOf(-1f) }
  val at = way * (if (pulled >= 0f) pulled else beyond.first / room)
  val now by rememberUpdatedState(beyond)
  Box(modifier.padding(end = 3.dp).width(20.dp).height(tall)) {
    Box(Modifier.align(Alignment.TopEnd).padding(end = 2.4.dp).width(1.25.dp).height(tall).background(skRole(SkRole.SHARE_LINE)))
    Box(Modifier.align(Alignment.TopEnd).offset(y = at).size(if (pulled >= 0f) 8.dp else 6.dp, grip).background(skRole(SkRole.SHARE_GRIP), CircleShape))
    Box(Modifier.align(Alignment.TopEnd).offset(y = at - 10.dp).size(20.dp, grip + 20.dp).pointerInput(state, tall) {
      val reach = way.toPx().coerceAtLeast(1f)
      detectVerticalDragGestures(onDragStart = { pulled = now.first / (now.first + now.second).coerceAtLeast(1f) }, onDragEnd = { pulled = -1f }, onDragCancel = { pulled = -1f }) { change, moved ->
        change.consume()
        pulled = (pulled + moved / reach).coerceIn(0f, 1f)
        state.dispatchRawDelta(pulled * (now.first + now.second) - now.first)
      }
    })
  }
}

/**
 * A figure that floats over a list, how far one is in it: bare bold digits, the ground coming up softly around them and gone
 * 14 dp further out. Never a frame: a framed one looks like a pill to be tapped.
 */
@Composable
fun SkFloatingCount(text: String, modifier: Modifier = Modifier) {
  val ground = skRole(SkRole.COUNT_GROUND)
  Text(text, color = skRole(SkRole.COUNT_TEXT), fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, modifier = modifier.drawBehind {
    // laid down in layers from the outside in: a blur is not drawn by every version of the system
    val core = 3.dp.toPx(); val spread = 11.dp.toPx(); val half = 10.dp.toPx(); val steps = 12
    var covered = 0f
    for (i in 1..steps) {
      val t = i / steps.toFloat(); val cover = t * t * (3 - 2 * t) * 0.97f; val out = core + spread * (1 - t)
      drawRoundRect(ground.copy(alpha = ((cover - covered) / (1 - covered)).coerceIn(0f, 1f)), Offset(-out, size.height / 2 - half - out), Size(size.width + 2 * out, 2 * (half + out)), CornerRadius(half + out))
      covered = cover
    }
  })
}
