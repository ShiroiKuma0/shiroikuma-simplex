package chat.simplex.common.views.usersettings

import chat.simplex.common.ui.sk.Icon
import SectionBottomSpacer
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import chat.simplex.common.model.AppPreferences
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.model.ChatModel
import chat.simplex.common.model.SharedPreference
import chat.simplex.common.platform.*
import chat.simplex.common.ui.sk.*
import chat.simplex.common.ui.theme.*
import chat.simplex.common.ui.theme.ThemeManager.colorFromReadableHex
import chat.simplex.common.ui.theme.ThemeManager.toReadableHex
import chat.simplex.common.views.chat.item.BASE_TICK_HEIGHT_DP
import chat.simplex.common.views.chat.item.TickGlyph
import chat.simplex.common.views.chat.item.TickIcon
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

// downstream (shiroikuma): the 白い熊 Simplex UI page — every fork customization settable in one
// place, built to the family's black-yellow rules (global skill “black-yellow-theme”):
//
//  - a thick pill to the app's own settings right under the title;
//  - a wrapping index of small chips, one per section, each with its section's icon in the
//    section's colour: a tap unfolds the section and scrolls to it, a long-press drags the chip,
//    the chips reorder live under the finger and the sections follow on the drop;
//  - every section folds (› folded, ⌄ open) and starts folded; order and fold state are two
//    preferences, so they travel in the export;
//  - rows only as tall as their content, an icon on every row sized by its label, explanations
//    in dim gold behind a thin left rule, action rows as pills that hug their label;
//  - every colour a settable role, shown as a swatch row in the section of the item it colours.

private val INDENT_STEP = 28.dp
private val BASE_PADDING = 16.dp
private val LABEL_SIZE = 15.sp
private val NOTE_SIZE = 13.sp
private val CHIP_LABEL_SIZE = 13.sp
private const val MAX_RECENT_COLORS = 8
private val FONT_EXTENSIONS = setOf("ttf", "otf")
private const val FONT_SAMPLE = "白い熊相撲道 AaIiMmQq 012 áčž"
private val CHIP_SHAPE = RoundedCornerShape(50)

/** Set by the chat list, which holds what the app's Settings screen needs to open. */
var shiroikumaSetPerformLA: ((Boolean) -> Unit)? = null

fun showShiroikumaUIModal() {
  ModalManager.start.showModal(settings = true) { ShiroikumaUIView() }
}

@Composable
private fun tr(r: StringResource): String = stringResource(r)

// ───────────────────────── sections ─────────────────────────

/**
 * One folding section. [icon] and [color] are kept here, beside the title, so that the heading and
 * the chip of the index cannot drift apart. [color] is one of the seven section-icon roles, chosen
 * by what kind of thing the section is.
 */
private class PageSection(
  val id: String,
  val title: StringResource,
  val icon: ImageResource,
  val color: SkRole,
  val content: @Composable () -> Unit,
)

// The default order keeps two neighbours apart in colour; an order 白い熊 dragged is never touched.
private val PAGE_SECTIONS: List<PageSection> by lazy {
  listOf(
    // “App language” is the first section of the default order, so its chip is the first chip
    PageSection("language", MR.strings.sk_ui_sec_language, MR.images.ic_language, SkRole.SECTION_WORDS) { LanguageSection() },
    PageSection("export", MR.strings.sk_ui_sec_export, MR.images.ic_ios_share, SkRole.SECTION_REACH) { ExportSection() },
    PageSection("foundation", MR.strings.sk_ui_sec_foundation, MR.images.ic_palette, SkRole.SECTION_BASE) { FoundationSection() },
    PageSection("font", MR.strings.sk_ui_sec_font, MR.images.ic_edit_note, SkRole.SECTION_WORDS) { FontSection() },
    PageSection("chat_list", MR.strings.sk_ui_sec_chat_list, MR.images.ic_forum, SkRole.SECTION_FRAME) { ChatListSection() },
    PageSection("buttons", MR.strings.sk_ui_sec_buttons, MR.images.ic_check_circle, SkRole.SECTION_CONTROLS) { ButtonsSection() },
    PageSection("bubbles", MR.strings.sk_ui_sec_bubbles, MR.images.ic_chat_bubble, SkRole.SECTION_BASE) { BubblesSection() },
    PageSection("dialogs", MR.strings.sk_ui_sec_dialogs, MR.images.ic_help, SkRole.SECTION_REACH) { RoleRows(SkRoleSection.DIALOGS) },
    PageSection("chat_view", MR.strings.sk_ui_sec_chat_view, MR.images.ic_schedule, SkRole.SECTION_FRAME) { ChatViewSection() },
    PageSection("switches", MR.strings.sk_ui_sec_switches, MR.images.ic_toggle_on, SkRole.SECTION_CONTROLS) { SwitchesSection() },
    PageSection("text", MR.strings.sk_ui_sec_text, MR.images.ic_draft, SkRole.SECTION_WORDS) { RoleRows(SkRoleSection.TEXT) },
    PageSection("menus", MR.strings.sk_ui_sec_menus, MR.images.ic_menu, SkRole.SECTION_REACH) { MenusSection() },
    PageSection("ticks", MR.strings.sk_ui_sec_ticks, MR.images.ic_double_check, SkRole.SECTION_BASE) { TicksSection() },
    PageSection("marks", MR.strings.sk_ui_sec_marks, MR.images.ic_check, SkRole.SECTION_CONTROLS) { RoleRows(SkRoleSection.MARKS) },
    PageSection("lists", MR.strings.sk_ui_sec_lists, MR.images.ic_drag_handle, SkRole.SECTION_FRAME) { RoleRows(SkRoleSection.LISTS) },
    PageSection("filters", MR.strings.sk_ui_sec_filters, MR.images.ic_filter_list, SkRole.SECTION_CONTROLS) { FiltersSection() },
    PageSection("calls", MR.strings.sk_ui_sec_calls, MR.images.ic_call, SkRole.SECTION_REACH) { CallsSection() },
    PageSection("files", MR.strings.sk_ui_sec_files, MR.images.ic_folder_open, SkRole.SECTION_CONTROLS) { FilesSection() },
    PageSection("share", MR.strings.sk_ui_sec_share, MR.images.ic_share, SkRole.SECTION_CONTROLS) { ShareSection() },
    PageSection("page", MR.strings.sk_ui_sec_page, MR.images.ic_settings, SkRole.SECTION_BASE) { PageSectionRows() },
    PageSection("diagnostics", MR.strings.sk_ui_sec_diagnostics, MR.images.ic_avg_pace, SkRole.SECTION_WARNING) { DiagnosticsSection() },
    PageSection("screens", MR.strings.sk_ui_sec_screens, MR.images.ic_light_mode, SkRole.SECTION_FRAME) { ScreensSection() },
    PageSection("maintenance", MR.strings.sk_ui_sec_maintenance, MR.images.ic_settings_backup_restore, SkRole.SECTION_WARNING) { MaintenanceSection() },
  )
}

private fun idList(stored: String?): List<String> = stored?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

/** The stored order, with sections it does not know yet put where the default order has them. */
private fun orderedSections(stored: String?): List<PageSection> {
  val ids = idList(stored)
  if (ids.isEmpty()) return PAGE_SECTIONS
  val known = ids.mapNotNull { id -> PAGE_SECTIONS.firstOrNull { it.id == id } }.distinct().toMutableList()
  PAGE_SECTIONS.forEachIndexed { i, s -> if (s !in known) known.add(min(i, known.size), s) }
  return known
}

@Composable
fun ShiroikumaUIView() {
  val orderPref = remember { appPrefs.uiSectionOrder.state }.value
  val openPref = remember { appPrefs.uiSectionsOpen.state }.value
  val order = remember(orderPref) { orderedSections(orderPref) }
  val open = remember(openPref) { idList(openPref).toSet() }
  fun setOpen(ids: Set<String>) = appPrefs.uiSectionsOpen.set(ids.joinToString(",").ifEmpty { null })

  val scroll = rememberScrollState()
  // where each heading stands inside the scrolling column; plain holder, only the jump reads it
  val tops = remember { HashMap<String, Float>() }
  var jump by remember { mutableStateOf<String?>(null) }
  val barHeight = with(LocalDensity.current) { 64.dp.toPx() }
  LaunchedEffect(jump) {
    val id = jump ?: return@LaunchedEffect
    // the section has only just been unfolded: let it be laid out before measuring where to go
    withFrameNanos { }
    withFrameNanos { }
    tops[id]?.let { scroll.animateScrollTo((it - barHeight).toInt().coerceAtLeast(0)) }
    jump = null
  }

  ColumnWithScrollBar(state = scroll) {
    AppBarTitle("白い熊 Simplex UI")
    AppSettingsPill()
    ChipIndex(
      order,
      onJump = { id -> setOpen(open + id); jump = id },
      onReorder = { ids -> appPrefs.uiSectionOrder.set(ids.joinToString(",")) }
    )
    order.forEach { section ->
      key(section.id) {
        val isOpen = section.id in open
        SectionHeader(section, isOpen, Modifier.onGloballyPositioned { tops[section.id] = it.positionInParent().y }) {
          setOpen(if (isOpen) open - section.id else open + section.id)
        }
        // a folded section's rows are not composed at all
        if (isOpen) section.content()
      }
    }
    SectionBottomSpacer()
  }
}

/** The page's link to the app's own settings: the first, thick pill, right under the title. */
@Composable
private fun AppSettingsPill() {
  PagePill(0, tr(MR.strings.sk_ui_app_settings), tr(MR.strings.sk_ui_app_settings_desc), MR.images.ic_settings, main = true, opens = true) {
    val setPerformLA = shiroikumaSetPerformLA ?: {}
    ModalManager.start.showModalCloseable(cardScreen = true) { close -> SettingsView(ChatModel, setPerformLA, close) }
  }
}

/**
 * The index: a wrapping grid of small outlined chips, one per section, each exactly as wide as its
 * icon, label and padding. A tap unfolds the section and scrolls to it; a long-press lifts the
 * chip, the chips reorder live under the finger, and the sections follow on the drop.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipIndex(order: List<PageSection>, onJump: (String) -> Unit, onReorder: (List<String>) -> Unit) {
  val latestOrder by rememberUpdatedState(order)
  val latestReorder by rememberUpdatedState(onReorder)
  // the order while a chip is in the air; kept after the drop until the stored order has caught
  // up, so that the chips do not flick back for a frame
  var live by remember { mutableStateOf<List<PageSection>?>(null) }
  var dragged by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(order) { if (dragged == null) live = null }
  val bounds = remember { HashMap<String, Rect>() }
  val origin = remember { arrayOf(Offset.Zero) }
  val shown = live ?: order
  val frame = skRole(SkRole.PAGE_CHIP_FRAME)
  val ink = skRole(SkRole.PAGE_CHIP_LABEL)
  val iconSize = with(LocalDensity.current) { (CHIP_LABEL_SIZE * 1.25f).toDp() }

  Box(Modifier.fillMaxWidth().padding(start = BASE_PADDING, end = BASE_PADDING, top = 6.dp, bottom = 4.dp)) {
    FlowRow(
      modifier = Modifier
        .fillMaxWidth()
        .onGloballyPositioned { origin[0] = it.positionInRoot() }
        .pointerInput(Unit) {
          // The chip the finger was over at the last move. A move is made once per chip entered,
          // not once per event: a wide chip dragged over a narrow one would otherwise land under
          // the finger again and swap back, to and fro.
          var lastOver: String? = null
          fun chipAt(position: Offset): String? {
            val inRoot = position + origin[0]
            return bounds.entries.firstOrNull { it.value.contains(inRoot) }?.key
          }
          detectDragGesturesAfterLongPress(
            onDragStart = { at ->
              val id = chipAt(at)
              lastOver = id
              live = if (id != null) latestOrder else null
              dragged = id
            },
            onDragEnd = {
              val dropped = live
              if (dragged != null && dropped != null) latestReorder(dropped.map { it.id })
              dragged = null
            },
            onDragCancel = {
              live = null
              dragged = null
            },
            onDrag = { change, _ ->
              change.consume()
              val id = dragged
              val now = live
              if (id != null && now != null) {
                val over = chipAt(change.position)
                if (over != lastOver) {
                  lastOver = over
                  val from = now.indexOfFirst { it.id == id }
                  val to = now.indexOfFirst { it.id == over }
                  if (over != id && from >= 0 && to >= 0) {
                    live = now.toMutableList().apply { add(to, removeAt(from)) }
                  }
                }
              }
            },
          )
        },
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      shown.forEach { section ->
        key(section.id) {
          val lifted = dragged == section.id
          Row(
            Modifier
              .onGloballyPositioned { bounds[section.id] = it.boundsInRoot() }
              .clip(CHIP_SHAPE)
              // never filled: the chip in the air is told apart by its frame alone
              .border(if (lifted) 3.dp else 1.dp, frame, CHIP_SHAPE)
              .clickable { if (dragged == null) onJump(section.id) }
              .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // the same drawable and the same colour as the heading, sized by the chip's label
            Icon(painterResource(section.icon), null, Modifier.padding(end = 4.dp).size(iconSize), tint = skRole(section.color))
            Text(tr(section.title), color = ink, fontSize = CHIP_LABEL_SIZE, fontWeight = if (lifted) FontWeight.Bold else null, maxLines = 1)
          }
        }
      }
    }
  }
}

/**
 * The heading of a folding section: the thin divider above it (which stays, folded or open), the
 * section's icon in the section's colour — the chip's twin — the bold title underlined only as
 * wide as its text, and › when folded or ⌄ when open at the row's right.
 */
@Composable
private fun SectionHeader(section: PageSection, open: Boolean, modifier: Modifier, onToggle: () -> Unit) {
  val ink = skRole(SkRole.HEADING)
  val hairline = with(LocalDensity.current) { 1f.toDp() }
  Column(modifier.fillMaxWidth()) {
    Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(hairline).background(skRole(SkRole.PAGE_DIVIDER)))
    Row(
      Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = BASE_PADDING, end = BASE_PADDING, top = 7.dp, bottom = 5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      val size = rowIconSize(20.sp)
      Icon(painterResource(section.icon), null, Modifier.size(size), tint = skRole(section.color))
      Spacer(Modifier.width(size / 2))
      Column(Modifier.width(IntrinsicSize.Max)) {
        Text(tr(section.title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(2.5.dp).background(ink))
      }
      Spacer(Modifier.weight(1f))
      Text(if (open) "⌄" else "›", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ink)
    }
  }
}

// ───────────────────────── building blocks ─────────────────────────

/** An icon is as tall as its label's line: 1.25 × the label's text size, never under 18 dp. */
@Composable
private fun rowIconSize(labelSize: TextUnit = LABEL_SIZE): Dp =
  with(LocalDensity.current) { (labelSize * 1.25f).toDp() }.coerceAtLeast(18.dp)

@Composable
private fun UISubheading(text: String, level: Int) {
  val ink = skRole(SkRole.HEADING)
  Column(
    Modifier
      .padding(start = BASE_PADDING + INDENT_STEP * level, end = BASE_PADDING, top = 10.dp, bottom = 2.dp)
      .width(IntrinsicSize.Max)
  ) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1)
    Spacer(Modifier.height(2.dp))
    Box(Modifier.fillMaxWidth().height(1.5.dp).background(ink))
  }
}

/** A loose note that belongs to no single row: dim gold, no rule. */
@Composable
private fun UINote(level: Int, text: String) {
  Text(text, Modifier.padding(start = BASE_PADDING + INDENT_STEP * level, end = BASE_PADDING, top = 2.dp, bottom = 4.dp), fontSize = NOTE_SIZE, color = skRole(SkRole.DIM_GOLD))
}

/**
 * One row of the page — only as tall as its content, 2 dp above and below. The icon stands at the
 * left, as tall as the label's line and centred on the label's first line, in [tint]. A row with a
 * [description] is an explained row: bold label, the description beneath in dim gold, and a thin
 * dim-gold rule down its left edge. [trailing] is the control — the swatch, the switch, the slider.
 */
@Composable
private fun UIRow(
  level: Int,
  icon: ImageResource?,
  label: String,
  tint: Color = skRole(SkRole.ICON_VIEW),
  description: String? = null,
  descriptionColor: Color = Color.Unspecified,
  tag: (@Composable () -> Unit)? = null,
  labelWeight: Float = 1f,
  click: (() -> Unit)? = null,
  trailing: @Composable RowScope.() -> Unit = {},
) {
  val explained = description != null || tag != null
  val base = Modifier.fillMaxWidth()
  Row(
    (if (click != null) base.clickable(onClick = click) else base)
      .padding(start = BASE_PADDING + INDENT_STEP * level, end = BASE_PADDING, top = 2.dp, bottom = 2.dp)
      .then(if (explained) Modifier.height(IntrinsicSize.Min) else Modifier),
    verticalAlignment = Alignment.CenterVertically
  ) {
    if (explained) {
      Box(Modifier.width(2.dp).fillMaxHeight().background(skRole(SkRole.PAGE_RULE)))
      Spacer(Modifier.width(10.dp))
    }
    if (icon != null) {
      val size = rowIconSize()
      // centred on the label's first line, not on a tall row
      val line = with(LocalDensity.current) { (LABEL_SIZE * 1.4f).toDp() }.coerceAtLeast(size)
      Box(Modifier.align(if (explained) Alignment.Top else Alignment.CenterVertically).height(line), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(size), tint = tint)
      }
      Spacer(Modifier.width(size / 2))
    }
    Column(Modifier.weight(labelWeight)) {
      Text(label, fontSize = LABEL_SIZE, fontWeight = if (explained) FontWeight.Bold else FontWeight.Normal, color = skRole(SkRole.PAGE_LABEL))
      if (tag != null) tag()
      if (description != null) {
        Text(description, fontSize = NOTE_SIZE, color = if (descriptionColor != Color.Unspecified) descriptionColor else skRole(SkRole.DIM_GOLD))
      }
    }
    trailing()
  }
}

/**
 * A row that does something when tapped: an outlined pill that hugs its label, with its icon
 * inside at the left and a › when it opens something — 3 dp and bold when it is the main action of
 * its section — and its explanation beneath in dim gold, lined up with the label. The left rule
 * spans pill and explanation.
 */
@Composable
private fun PagePill(
  level: Int,
  label: String,
  description: String? = null,
  icon: ImageResource? = null,
  main: Boolean = false,
  opens: Boolean = false,
  destructive: Boolean = false,
  enabled: Boolean = true,
  descriptionColor: Color = Color.Unspecified,
  onClick: () -> Unit
) {
  Row(
    Modifier
      .fillMaxWidth()
      .padding(start = BASE_PADDING + INDENT_STEP * level, end = BASE_PADDING, top = 3.dp, bottom = 3.dp)
      .height(IntrinsicSize.Min)
  ) {
    if (description != null) {
      Box(Modifier.width(2.dp).fillMaxHeight().background(skRole(SkRole.PAGE_RULE)))
      Spacer(Modifier.width(10.dp))
    }
    Column {
      val size = rowIconSize()
      val painter = icon?.let { painterResource(it) }
      SkPill(onClick, main = main, destructive = destructive, enabled = enabled, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        if (painter != null) {
          val tint = if (destructive) skRole(SkRole.DELETE) else skIconColor(painter)
          Icon(painter, null, Modifier.size(size), tint = if (enabled) tint else tint.copy(alpha = 0.38f))
          Spacer(Modifier.width(size / 2))
        }
        Text(label, fontSize = LABEL_SIZE, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (opens) {
          Spacer(Modifier.width(8.dp))
          Text("›", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
      }
      if (description != null) {
        // lined up with the label inside the pill, not with the pill's edge
        val inset = 16.dp + if (painter != null) size + size / 2 else 0.dp
        Text(description, Modifier.padding(start = inset, top = 2.dp), fontSize = NOTE_SIZE, color = if (descriptionColor != Color.Unspecified) descriptionColor else skRole(SkRole.DIM_GOLD))
      }
    }
  }
}

@Composable
private fun ColorSwatch(color: Color, size: Dp = 24.dp, onClick: (() -> Unit)? = null) {
  val m = Modifier
    .size(size)
    .clip(CircleShape)
    .background(color)
    .border(1.dp, skRole(SkRole.DIM_GOLD), CircleShape)
  Box(if (onClick != null) m.clickable(onClick = onClick) else m)
}

/** A colour that is a preference of its own (the foundation colours, the bubbles, the ticks). */
@Composable
private fun UIColorRow(level: Int, label: String, pref: SharedPreference<String?>, defaultColor: String, icon: ImageResource = MR.images.ic_palette, tint: Color = skRole(SkRole.ICON_VIEW), affectsTheme: Boolean = false) {
  val color = remember { pref.state }.value?.colorFromReadableHex() ?: defaultColor.colorFromReadableHex()
  UIRow(level, icon, label, tint = tint, click = { showRgbaEditor(label, pref, defaultColor, affectsTheme) }) {
    ColorSwatch(color)
  }
}

/** What upstream's theme says for a screen role that follows it. */
@Composable
private fun themeColor(role: SkRole): Color = when (role) {
  SkRole.SCHEME_PRIMARY_VARIANT -> MaterialTheme.colors.primaryVariant
  SkRole.SCHEME_SECONDARY_VARIANT -> MaterialTheme.colors.secondaryVariant
  SkRole.SCHEME_ERROR -> MaterialTheme.colors.error
  SkRole.SCHEME_PRIMARY_VARIANT2 -> MaterialTheme.appColors.primaryVariant2
  SkRole.SCHEME_SENT_QUOTE -> MaterialTheme.appColors.sentQuote
  SkRole.SCHEME_RECEIVED_QUOTE -> MaterialTheme.appColors.receivedQuote
  else -> MaterialTheme.colors.onBackground
}

// The icon of a role's row says what the role colours: a label, a frame or ground, a control —
// and a role that IS an icon colour shows that colour itself.
@Composable
private fun roleRowIcon(role: SkRole, shown: Color): Pair<ImageResource, Color> = when {
  role.key.startsWith("icon_") || role.key.startsWith("section_") || role.key.startsWith("up_") || role == SkRole.DELETE || role == SkRole.WARNING ->
    MR.images.ic_circle_filled to shown
  role.key.startsWith("switch_") || role.key.startsWith("check_") -> MR.images.ic_toggle_on to skRole(SkRole.ICON_CONNECT)
  role.key.endsWith("_label") || role.key.endsWith("_title") || role.key.endsWith("_text") || role == SkRole.DIM_GOLD || role == SkRole.HEADING ->
    MR.images.ic_edit to skRole(SkRole.ICON_MESSAGE)
  role.key.startsWith("fab_") || role.key.startsWith("button_") -> MR.images.ic_check_circle to skRole(SkRole.ICON_CONNECT)
  else -> MR.images.ic_palette to skRole(SkRole.ICON_VIEW)
}

/** One role of the table: its swatch, and a ↺ that puts it back while it is set apart. */
@Composable
private fun RoleRow(level: Int, role: SkRole) {
  val stored = skRole(role)
  val shown = if (stored != Color.Unspecified) stored else themeColor(role)
  val label = tr(role.label)
  val screen = role.section == SkRoleSection.SCREENS
  val (icon, tint) = roleRowIcon(role, shown)
  UIRow(level, icon, label, tint = tint, click = {
    ModalManager.start.showModal {
      RgbaColorEditor(
        title = label,
        initialColor = shown,
        defaultColor = shown,
        onColorChange = { SkRoles.set(role, it); if (screen) refreshShiroikumaTheme() },
        onReset = { SkRoles.reset(role); if (screen) refreshShiroikumaTheme() },
        resetToDefault = false,
      )
    }
  }) {
    if (SkRoles.isSet(role)) {
      Text("↺", Modifier.clip(CircleShape).clickable { SkRoles.reset(role); if (screen) refreshShiroikumaTheme() }.padding(horizontal = 10.dp), fontSize = 20.sp, color = skRole(SkRole.PAGE_LABEL))
    }
    ColorSwatch(shown)
  }
}

@Composable
private fun RoleRows(section: SkRoleSection, level: Int = 1, only: (SkRole) -> Boolean = { true }) {
  SkRole.inSection(section).filter(only).forEach { RoleRow(level, it) }
}

@Composable
private fun UIFloatSliderRow(level: Int, label: String, pref: SharedPreference<Float>, range: ClosedFloatingPointRange<Float>, steps: Int = 0, format: (Float) -> String) {
  val value = remember { pref.state }.value
  UIRow(level, MR.images.ic_arrows_left_right, label, tint = skRole(SkRole.ICON_CONNECT), labelWeight = 0.5f) {
    Slider(
      value.coerceIn(range),
      onValueChange = { pref.set(it) },
      Modifier.weight(0.5f).padding(horizontal = 6.dp),
      valueRange = range,
      steps = steps,
      colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
    )
    Text(format(value), Modifier.widthIn(min = 48.dp), fontSize = NOTE_SIZE, textAlign = TextAlign.End, color = skRole(SkRole.PAGE_LABEL))
  }
}

@Composable
private fun UISwitchRow(level: Int, label: String, pref: SharedPreference<Boolean>, description: String? = null) {
  val value = remember { pref.state }.value
  UIRow(level, MR.images.ic_toggle_on, label, tint = skRole(SkRole.ICON_CONNECT), description = description, click = { pref.set(!value) }) {
    DefaultSwitch(checked = value, onCheckedChange = { pref.set(it) })
  }
}

// ───────────────────────── sections: app language ─────────────────────────

@Composable
private fun LanguageSection() {
  PagePill(
    1, tr(MR.strings.sk_ui_lang_row).format(skCurrentLanguageName()), tr(MR.strings.sk_ui_lang_row_desc), MR.images.ic_language,
    main = true, opens = true
  ) { showSkLanguagePicker() }
}

// ───────────────────────── sections: export / import ─────────────────────────

@Composable
private fun ExportSection() {
  // queries the export directory when the section opens and shows the latest export beneath
  val dirUri = remember { appPrefs.uiExportDirectory.state }.value
  val status = remember(dirUri) { uiLastExportStatus(dirUri) }
  PagePill(
    1, tr(MR.strings.sk_ui_export_import), "${tr(MR.strings.sk_ui_export_import_desc)}\n${status.first}", MR.images.ic_ios_share,
    main = true, opens = true, descriptionColor = if (status.second) skRole(SkRole.WARNING) else Color.Unspecified
  ) { showUiExportImportPanel() }
  AutomationSwitchRow(1)
  AutomationRequireTokenRow(1)
  AutomationTokenRow(1)
}

// The 保存復元 automation rows — deliberately part of the Export/Import section rather than a
// section of their own, so every sister app puts backup automation in the same place.
//
// Contract v2: the switch ships ON and the token is opt-in. The point is a phone that has just
// been wiped, where nothing has been configured and nobody has pasted anything — a gate that only
// opens once the phone is already set up is no gate for setting the phone up. The switch stays a
// switch rather than being removed because it is the only way to close this app off, and a
// feature that can be turned on but never off is one 白い熊 cannot retreat from.
@Composable
private fun AutomationSwitchRow(level: Int) {
  val enabled = remember { appPrefs.automationEnabled.state }.value
  UISwitchRow(level, tr(MR.strings.sk_ui_automation), appPrefs.automationEnabled, tr(MR.strings.sk_ui_automation_desc))
  // writing into the shared backup directory an automation task names needs All-Files-Access
  val allFiles = if (enabled) hasAllFilesAccess() else null
  if (allFiles == false) {
    PagePill(level, tr(MR.strings.sk_ui_all_files), tr(MR.strings.sk_ui_all_files_desc), MR.images.ic_folder_open, opens = true, descriptionColor = skRole(SkRole.WARNING)) {
      openAllFilesAccessSettings()
    }
  }
}

/**
 * Row 2 — 「Use authorization token?」, default OFF.
 *
 * Off means any sister app may drive the automation; on means a caller must also present the
 * token below. The data door checks the caller's package, uid and signing certificate either way,
 * which is a stronger question than a shared secret and is not affected by this switch.
 */
@Composable
private fun AutomationRequireTokenRow(level: Int) {
  val enabled = remember { appPrefs.automationEnabled.state }.value
  if (!enabled) return
  UISwitchRow(level, tr(MR.strings.sk_ui_require_token), appPrefs.automationRequireToken, tr(MR.strings.sk_ui_require_token_desc))
}

/**
 * Row 3 — the token itself, shown ONLY while row 2 is on. A 48-character secret sitting under an
 * off switch invites 白い熊 to paste it somewhere it will do nothing.
 */
@Composable
private fun AutomationTokenRow(level: Int) {
  val enabled = remember { appPrefs.automationEnabled.state }.value
  val require = remember { appPrefs.automationRequireToken.state }.value
  if (!enabled || !require) return
  val clipboard = LocalClipboardManager.current
  // read (and thus lazily generate) the token so the row always shows a value
  val token = remember { mutableStateOf(AutomationAuth.token()) }
  val copied = tr(MR.strings.sk_ui_token_copied)
  UIRow(
    level, MR.images.ic_vpn_key_filled, tr(MR.strings.sk_ui_token), tint = skRole(SkRole.ICON_BLOCK),
    description = "${AutomationAuth.abbreviated(token.value)}\n${tr(MR.strings.sk_ui_token_desc)}",
    click = {
      clipboard.setText(AnnotatedString(token.value))
      showToast(copied)
    }
  )
  PagePill(level, tr(MR.strings.sk_ui_token_regenerate), tr(MR.strings.sk_ui_token_regenerate_desc), MR.images.ic_refresh) {
    AlertManager.shared.showAlertDialog(
      title = generalGetString(MR.strings.sk_ui_token_regenerate_q),
      text = generalGetString(MR.strings.sk_ui_token_regenerate_text),
      confirmText = generalGetString(MR.strings.sk_ui_token_regenerate),
      onConfirm = {
        token.value = AutomationAuth.regenerate()
        showToast(generalGetString(MR.strings.sk_ui_token_regenerated))
      },
      destructive = true,
    )
  }
}

// ───────────────────────── sections: the app's own items ─────────────────────────

@Composable
private fun FoundationSection() {
  UINote(1, tr(MR.strings.sk_ui_foundation_note))
  UIColorRow(1, tr(MR.strings.sk_ui_background), appPrefs.uiBackgroundColor, AppPreferences.DEFAULT_SHIROIKUMA_BLACK, affectsTheme = true)
  UIColorRow(1, tr(MR.strings.sk_ui_text), appPrefs.uiTextColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW, MR.images.ic_edit, skRole(SkRole.ICON_MESSAGE), affectsTheme = true)
  UIColorRow(1, tr(MR.strings.sk_ui_accent), appPrefs.uiAccentColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW, affectsTheme = true)
  UIColorRow(1, tr(MR.strings.sk_ui_muted), appPrefs.uiSecondaryColor, AppPreferences.DEFAULT_UI_SECONDARY_COLOR, MR.images.ic_edit, skRole(SkRole.ICON_MESSAGE), affectsTheme = true)
}

@Composable
private fun FontSection() {
  UIFontRow(1)
  UIFontWeightRow(1)
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_font_size), appPrefs.fontScale, 0.75f..1.25f) { "${(it * 100).roundToInt()}%" }
  FontPreviewRow(1)
}

@Composable
private fun ChatListSection() {
  UIColorRow(1, tr(MR.strings.sk_ui_contact_name), appPrefs.chatListNameColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW, MR.images.ic_person, skRole(SkRole.ICON_CONTACT))
  UISwitchRow(1, tr(MR.strings.sk_ui_show_private_notes), appPrefs.showPrivateNotes)
  ChatListPreviewRow(1)
}

@Composable
private fun BubblesSection() {
  val textIcon = MR.images.ic_edit
  val textTint = skRole(SkRole.ICON_MESSAGE)
  UISubheading(tr(MR.strings.sk_ui_received), 1)
  UIColorRow(2, tr(MR.strings.sk_ui_background), appPrefs.bubbleReceivedBackgroundColor, AppPreferences.DEFAULT_BUBBLE_BACKGROUND_COLOR)
  UIColorRow(2, tr(MR.strings.sk_ui_text), appPrefs.bubbleReceivedTextColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW, textIcon, textTint)
  UIColorRow(2, tr(MR.strings.sk_ui_border), appPrefs.bubbleReceivedBorderColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  UISubheading(tr(MR.strings.sk_ui_sent), 1)
  UIColorRow(2, tr(MR.strings.sk_ui_background), appPrefs.bubbleSentBackgroundColor, AppPreferences.DEFAULT_BUBBLE_BACKGROUND_COLOR)
  UIColorRow(2, tr(MR.strings.sk_ui_text), appPrefs.bubbleSentTextColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW, textIcon, textTint)
  UIColorRow(2, tr(MR.strings.sk_ui_border), appPrefs.bubbleSentBorderColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  UISubheading(tr(MR.strings.sk_ui_shape), 1)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_border_width), appPrefs.bubbleBorderWidth, 0f..6f) { "%.1f dp".format(it) }
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_roundness), appPrefs.chatItemRoundness, 0f..1f) { "${(it * 100).roundToInt()}%" }
  UISwitchRow(2, tr(MR.strings.sk_ui_tail), appPrefs.chatItemTail)
  UISubheading(tr(MR.strings.sk_ui_sender), 1)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_sender_icon_size), appPrefs.bubbleSenderIconSize, 12f..48f) { "${it.roundToInt()} dp" }
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_sender_name_size), appPrefs.bubbleSenderNameSize, 10f..24f) { "${it.roundToInt()} sp" }
  UISubheading(tr(MR.strings.sk_ui_own_avatar), 1)
  PagePill(2, tr(MR.strings.sk_ui_own_avatar_open), tr(MR.strings.sk_ui_own_avatar_desc), MR.images.ic_photo_camera, opens = true) {
    ModalManager.start.showModal { SkOwnAvatarView() }
  }
  BubblePreview(1)
}

@Composable
private fun ChatViewSection() {
  UISubheading(tr(MR.strings.sk_ui_cp_heading), 1)
  UISwitchRow(1, tr(MR.strings.sk_ui_cp_two_pane), appPrefs.skTwoPane, tr(MR.strings.sk_ui_cp_two_pane_desc))
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_cp_two_pane_list), appPrefs.skTwoPaneList, 25f..60f) { "%.0f %%".format(it) }
  UISwitchRow(1, tr(MR.strings.sk_ui_cp_header_top), appPrefs.skChatHeaderTop, tr(MR.strings.sk_ui_cp_header_top_desc))
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_cp_header_avatar), appPrefs.skChatHeaderAvatar, 36f..96f) { "%.0f dp".format(it) }
  UISwitchRow(1, tr(MR.strings.sk_ui_cp_composer_pill), appPrefs.skComposerPill)
  UISwitchRow(1, tr(MR.strings.sk_ui_cp_e2ee_line), appPrefs.skE2eeLine, tr(MR.strings.sk_ui_cp_e2ee_line_desc))
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_cp_time_size), appPrefs.skMsgTimeSize, 10f..26f) { "%.0f sp".format(it) }
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_cp_line_height), appPrefs.skMsgLineHeight, 1f..1.6f) { "%.2f".format(it) }
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_cp_list_name_size), appPrefs.skListNameSize, 14f..34f) { "%.0f sp".format(it) }
  UISwitchRow(1, tr(MR.strings.sk_ui_date_bold), appPrefs.chatDateBold)
  UISwitchRow(1, tr(MR.strings.sk_ui_date_underline), appPrefs.chatDateUnderline)
  DateHeaderPreviewRow(1)
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_call_icon_size), appPrefs.callIconScale, 1f..4f) { "×${"%.1f".format(it)}" }
  CallIconPreviewRow(1)
}

@Composable
private fun TicksSection() {
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_tick_size), appPrefs.messageTickScale, 1f..15f) { "×${"%.1f".format(it)}" }
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_tick_thickness), appPrefs.messageTickThickness, 0f..4f) { "%.1f".format(it) }
  UIFloatSliderRow(1, tr(MR.strings.sk_ui_tick_dot), appPrefs.messageTickDotScale, 1f..5f, steps = 39) { "×${"%.1f".format(it)}" }
  UIColorRow(1, tr(MR.strings.sk_ui_tick_sent_color), appPrefs.messageTickSentColor, AppPreferences.DEFAULT_MESSAGE_TICK_SENT_COLOR)
  TickGlyphRow(1, tr(MR.strings.sk_ui_tick_sent_glyph), appPrefs.messageTickSentGlyph, TickGlyph.TICK1, appPrefs.messageTickSentColor, AppPreferences.DEFAULT_MESSAGE_TICK_SENT_COLOR)
  UIColorRow(1, tr(MR.strings.sk_ui_tick_delivered_color), appPrefs.messageTickReceivedColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  TickGlyphRow(1, tr(MR.strings.sk_ui_tick_delivered_glyph), appPrefs.messageTickDeliveredGlyph, TickGlyph.DOT, appPrefs.messageTickReceivedColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
}

// ───────────────────────── sections: the roles ─────────────────────────

@Composable
private fun ButtonsSection() {
  RoleRows(SkRoleSection.BUTTONS)
  // the three pills as they stand now
  Row(
    Modifier.padding(start = BASE_PADDING + INDENT_STEP, end = BASE_PADDING, top = 6.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    SkPill(tr(MR.strings.sk_ui_sample_main), onClick = {}, main = true)
    SkPill(tr(MR.strings.sk_ui_sample_other), onClick = {})
    SkPill(tr(MR.strings.sk_ui_sample_delete), onClick = {}, destructive = true)
  }
}

@Composable
private fun SwitchesSection() {
  RoleRows(SkRoleSection.SWITCHES)
  Row(
    Modifier.padding(start = BASE_PADDING + INDENT_STEP, end = BASE_PADDING, top = 6.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    SkSwitch(true, null)
    SkSwitch(false, null)
  }
}

@Composable
private fun MenusSection() {
  RoleRows(SkRoleSection.MENUS) { !it.key.startsWith("icon_") }
  UISubheading(tr(MR.strings.sk_ui_menu_icons), 1)
  UINote(2, tr(MR.strings.sk_ui_menu_icons_note))
  RoleRows(SkRoleSection.MENUS, level = 2) { it.key.startsWith("icon_") }
}

@Composable
private fun PageSectionRows() {
  RoleRows(SkRoleSection.PAGE) { !it.key.startsWith("section_") }
  UISubheading(tr(MR.strings.sk_ui_section_icons), 1)
  UINote(2, tr(MR.strings.sk_ui_section_icons_note))
  RoleRows(SkRoleSection.PAGE, level = 2) { it.key.startsWith("section_") }
}

@Composable
private fun ScreensSection() {
  UINote(1, tr(MR.strings.sk_ui_screens_note))
  RoleRows(SkRoleSection.SCREENS)
}

// downstream (shiroikuma): the call screens (views/call/SkCallScreen.kt) — colours, text and button sizes
@Composable
private fun CallsSection() {
  UINote(1, tr(MR.strings.sk_ui_calls_note))
  RoleRows(SkRoleSection.CALLS)
  UISubheading(tr(MR.strings.sk_ui_calls_sizes), 1)
  val sp0: (Float) -> String = { "%.0f sp".format(it) }
  val dp0: (Float) -> String = { "%.0f dp".format(it) }
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_name_size), appPrefs.skCallNameSize, 20f..56f, format = sp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_origin_size), appPrefs.skCallOriginSize, 12f..30f, format = sp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_status_size), appPrefs.skCallStatusSize, 14f..36f, format = sp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_decision_size), appPrefs.skCallDecisionSize, 48f..100f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_control_size), appPrefs.skCallControlSize, 48f..84f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_call_small_size), appPrefs.skCallSmallSize, 40f..76f, format = dp0)
}

// downstream (shiroikuma): the house file dialog (views/helpers/skfiles) — the tag list of its search and its colours
@Composable
private fun FilesSection() {
  UINote(1, tr(MR.strings.sk_ui_files_note))
  // the access as it stands; a tap opens Android's page for it
  skFilesAccess()?.let { granted ->
    PagePill(1, tr(MR.strings.sk_files_access), tr(if (granted) MR.strings.sk_ui_files_access_on else MR.strings.sk_ui_files_access_off), MR.images.ic_folder_open, opens = !granted) {
      if (!granted) skFilesAccessGrant()
    }
  }
  val path = skTagListPath()
  val choose = rememberSkTagListChooser()
  PagePill(1, tr(MR.strings.sk_ui_tag_list), path.ifEmpty { tr(MR.strings.sk_ui_tag_list_none) } + "\n" + tr(MR.strings.sk_ui_tag_list_desc), MR.images.ic_label, opens = true) {
    withLongRunningApi { choose() }
  }
  if (path.isNotEmpty()) PagePill(1, tr(MR.strings.sk_ui_tag_list_clear), null, MR.images.ic_close) { skTagListClear() }
  RoleRows(SkRoleSection.FILES)
}

// downstream (shiroikuma): the share dialog (views/helpers/skshare) — what it is and its colours
@Composable
private fun ShareSection() {
  UINote(1, tr(MR.strings.sk_ui_share_note))
  RoleRows(SkRoleSection.SHARE)
}

// downstream (shiroikuma): the filter look (ui/sk/SkFilterHead.kt) — its colours and its measures
@Composable
private fun FiltersSection() {
  UINote(1, tr(MR.strings.sk_ui_filters_note))
  RoleRows(SkRoleSection.FILTERS)
  UISubheading(tr(MR.strings.sk_ui_fl_measures), 2)
  val dp1: (Float) -> String = { "%.2f dp".format(it) }
  val dp0: (Float) -> String = { "%.0f dp".format(it) }
  val pct: (Float) -> String = { "%.0f %%".format(it) }
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_on_frame), appPrefs.skFilterOnFrame, 1f..6f, format = dp1)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_off_frame), appPrefs.skFilterOffFrame, 0.5f..4f, format = dp1)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_glow), appPrefs.skFilterGlow, 0f..200f, format = pct)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_bar), appPrefs.skFilterBar, 2f..16f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_bar_chosen), appPrefs.skFilterBarChosen, 4f..24f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_dim), appPrefs.skFilterDim, 10f..100f, format = pct)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_badge), appPrefs.skFilterBadge, 10f..28f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_chip), appPrefs.skFilterChip, 22f..48f, format = dp0)
  UIFloatSliderRow(2, tr(MR.strings.sk_ui_fl_panel), appPrefs.skFilterPanelFrame, 0.5f..4f, format = dp1)
  PagePill(2, tr(MR.strings.sk_ui_fl_reset_measures), tr(MR.strings.sk_ui_fl_reset_measures_desc), MR.images.ic_settings_backup_restore) {
    resetFilterMeasures()
  }
}

private fun resetFilterMeasures() {
  appPrefs.skFilterOnFrame.set(3f)
  appPrefs.skFilterOffFrame.set(1.25f)
  appPrefs.skFilterGlow.set(100f)
  appPrefs.skFilterBar.set(6f)
  appPrefs.skFilterBarChosen.set(10f)
  appPrefs.skFilterDim.set(38f)
  appPrefs.skFilterBadge.set(16f)
  appPrefs.skFilterChip.set(30f)
  appPrefs.skFilterPanelFrame.set(1.25f)
}

@Composable
private fun MaintenanceSection() {
  PagePill(1, tr(MR.strings.sk_ui_reset_order), tr(MR.strings.sk_ui_reset_order_desc), MR.images.ic_settings_backup_restore) {
    appPrefs.uiSectionOrder.set(null)
  }
  PagePill(1, tr(MR.strings.sk_ui_reset_filter_order), tr(MR.strings.sk_ui_reset_filter_order_desc), MR.images.ic_filter_list) {
    appPrefs.skFilterLayout.set(null)
  }
  PagePill(1, tr(MR.strings.sk_ui_reset_colors), tr(MR.strings.sk_ui_reset_colors_desc), MR.images.ic_delete_forever, destructive = true) {
    AlertManager.shared.showAlertDialog(
      title = generalGetString(MR.strings.sk_ui_reset_colors_q),
      text = generalGetString(MR.strings.sk_ui_reset_colors_text),
      confirmText = generalGetString(MR.strings.sk_ui_reset_colors),
      onConfirm = { resetAllShiroikumaColors() },
      destructive = true,
    )
  }
}

/** Every colour back to its default: the roles, and the colours that are preferences of their own. */
private fun resetAllShiroikumaColors() {
  SkRoles.resetAll()
  appPrefs.uiBackgroundColor.set(AppPreferences.DEFAULT_SHIROIKUMA_BLACK)
  appPrefs.uiTextColor.set(AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  appPrefs.uiAccentColor.set(AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  appPrefs.uiSecondaryColor.set(AppPreferences.DEFAULT_UI_SECONDARY_COLOR)
  appPrefs.chatListNameColor.set(AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  listOf(appPrefs.bubbleReceivedBackgroundColor, appPrefs.bubbleSentBackgroundColor).forEach { it.set(AppPreferences.DEFAULT_BUBBLE_BACKGROUND_COLOR) }
  listOf(appPrefs.bubbleReceivedTextColor, appPrefs.bubbleReceivedBorderColor, appPrefs.bubbleSentTextColor, appPrefs.bubbleSentBorderColor)
    .forEach { it.set(AppPreferences.DEFAULT_SHIROIKUMA_YELLOW) }
  appPrefs.messageTickSentColor.set(AppPreferences.DEFAULT_MESSAGE_TICK_SENT_COLOR)
  appPrefs.messageTickReceivedColor.set(AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  refreshShiroikumaTheme()
}

// ───────────────────────── RGBA color editor ─────────────────────────

private fun refreshShiroikumaTheme() {
  ThemeManager.applyTheme(appPrefs.currentTheme.get()!!)
}

private fun showRgbaEditor(title: String, pref: SharedPreference<String?>, defaultColor: String, affectsTheme: Boolean) {
  ModalManager.start.showModal {
    RgbaColorEditor(
      title = title,
      initialColor = pref.get()?.colorFromReadableHex() ?: defaultColor.colorFromReadableHex(),
      defaultColor = defaultColor.colorFromReadableHex(),
      onColorChange = {
        pref.set(it.toReadableHex())
        if (affectsTheme) refreshShiroikumaTheme()
      },
      onReset = {
        pref.set(defaultColor)
        if (affectsTheme) refreshShiroikumaTheme()
      }
    )
  }
}

fun recentPickedColors(): List<Color> =
  appPrefs.recentPickedColors.get()
    ?.split(",")
    ?.mapNotNull { s -> try { s.trim().colorFromReadableHex() } catch (e: Exception) { null } }
    ?: emptyList()

fun addRecentPickedColor(color: Color) {
  val hex = color.toReadableHex()
  val existing = appPrefs.recentPickedColors.get()?.split(",")?.map { it.trim() } ?: emptyList()
  val list = listOf(hex) + existing.filter { it != hex }
  appPrefs.recentPickedColors.set(list.take(MAX_RECENT_COLORS).joinToString(","))
}

/**
 * [resetToDefault] false is for a role: Reset then takes the override away ([onReset]) and closes,
 * since what the role falls back to is computed and may change.
 */
@Composable
fun RgbaColorEditor(
  title: String,
  initialColor: Color,
  defaultColor: Color,
  onColorChange: (Color) -> Unit,
  onReset: () -> Unit,
  resetToDefault: Boolean = true,
) {
  ColumnWithScrollBar(Modifier.imePadding()) {
    AppBarTitle(title)
    var red by remember { mutableStateOf(initialColor.red) }
    var green by remember { mutableStateOf(initialColor.green) }
    var blue by remember { mutableStateOf(initialColor.blue) }
    var alpha by remember { mutableStateOf(initialColor.alpha) }
    var touched by remember { mutableStateOf(false) }
    val current = Color(red, green, blue, alpha)
    val apply = { c: Color ->
      red = c.red; green = c.green; blue = c.blue; alpha = c.alpha
      touched = true
      onColorChange(c)
    }

    // one-click boxes with the previously selected colors
    val recent = remember { recentPickedColors() }
    if (recent.isNotEmpty()) {
      Row(
        Modifier.padding(horizontal = BASE_PADDING).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        recent.forEach { c -> ColorSwatch(c, size = 34.dp, onClick = { apply(c) }) }
      }
      Spacer(Modifier.height(12.dp))
    }

    // live preview
    Box(
      Modifier
        .padding(horizontal = BASE_PADDING)
        .fillMaxWidth()
        .height(56.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(current)
        .border(1.dp, skRole(SkRole.DIM_GOLD), RoundedCornerShape(8.dp))
    )
    Spacer(Modifier.height(4.dp))
    Text(
      current.toReadableHex().uppercase(),
      Modifier.padding(horizontal = BASE_PADDING),
      fontSize = NOTE_SIZE,
      color = skRole(SkRole.DIM_GOLD)
    )
    Spacer(Modifier.height(6.dp))

    // the 4 RGBA sliders
    ChannelSlider("R", red) { red = it; touched = true; onColorChange(Color(red, green, blue, alpha)) }
    ChannelSlider("G", green) { green = it; touched = true; onColorChange(Color(red, green, blue, alpha)) }
    ChannelSlider("B", blue) { blue = it; touched = true; onColorChange(Color(red, green, blue, alpha)) }
    ChannelSlider("A", alpha) { alpha = it; touched = true; onColorChange(Color(red, green, blue, alpha)) }

    PagePill(0, tr(MR.strings.sk_ui_reset_default), tr(MR.strings.sk_ui_reset_default_desc), MR.images.ic_settings_backup_restore) {
      if (resetToDefault) {
        apply(defaultColor)
        onReset()
      } else {
        touched = false
        onReset()
        ModalManager.start.closeModal()
      }
    }

    // record the final color as a one-click preset when the editor closes
    val latest = rememberUpdatedState(current)
    val wasTouched = rememberUpdatedState(touched)
    DisposableEffect(Unit) {
      onDispose { if (wasTouched.value) addRecentPickedColor(latest.value) }
    }
    SectionBottomSpacer()
  }
}

@Composable
private fun ChannelSlider(label: String, value: Float, onChange: (Float) -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(horizontal = BASE_PADDING),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, Modifier.width(20.dp), fontWeight = FontWeight.Bold, fontSize = LABEL_SIZE)
    Slider(value, onValueChange = onChange, Modifier.weight(1f).padding(horizontal = 8.dp), valueRange = 0f..1f)
    Text((value * 255).roundToInt().toString(), Modifier.width(36.dp), fontSize = NOTE_SIZE, textAlign = TextAlign.End)
  }
}

// ───────────────────────── fonts ─────────────────────────

private fun installedFonts(): List<File> =
  fontsDir.listFiles()
    ?.filter { it.isFile && it.extension.lowercase() in FONT_EXTENSIONS }
    ?.sortedBy { it.name.lowercase() }
    ?: emptyList()

@Composable
private fun rememberSelectedFontFamily(): FontFamily? {
  val fontName = remember { appPrefs.appFontFamily.state }.value
  return remember(fontName) { skFontFamily(fontName) ?: Inter }
}

@Composable
private fun UIFontRow(level: Int) {
  val fontName = remember { appPrefs.appFontFamily.state }.value
  val family = rememberSelectedFontFamily()
  UIRow(level, MR.images.ic_edit_note, tr(MR.strings.sk_ui_font), tint = skRole(SkRole.ICON_MESSAGE), click = { ModalManager.start.showModal { FontPickerView() } }) {
    Text(
      when {
        fontName.isNullOrEmpty() -> tr(MR.strings.sk_ui_font_default)
        fontName == SK_FONT_SYSTEM -> tr(MR.strings.sk_ui_font_system)
        fontName == SK_FONT_INTER -> tr(MR.strings.sk_ui_font_inter)
        else -> fontName.substringBeforeLast('.')
      },
      fontSize = LABEL_SIZE,
      fontFamily = family,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      color = skRole(SkRole.HEADING)
    )
  }
}

// downstream (shiroikuma): the weight of ordinary text — four outlined pills, the chosen one
// with the thick frame (black-yellow theme), 2026-12-16
@Composable
private fun UIFontWeightRow(level: Int) {
  val weight = remember { appPrefs.skFontWeight.state }.value
  val family = rememberSelectedFontFamily()
  UIRow(level, MR.images.ic_edit_note, tr(MR.strings.sk_ui_font_weight), tint = skRole(SkRole.ICON_MESSAGE), labelWeight = 0.35f) {
    Row(Modifier.weight(0.65f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
      SK_FONT_WEIGHTS.forEach { w ->
        val on = w == weight
        Box(
          Modifier
            .clip(RoundedCornerShape(50))
            .border(if (on) 3.dp else 1.25.dp, skRole(SkRole.PAGE_CHIP_FRAME), RoundedCornerShape(50))
            .clickable { appPrefs.skFontWeight.set(w) }
            .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
          Text("Aa", fontFamily = family, fontWeight = FontWeight(w), fontSize = LABEL_SIZE, color = skRole(SkRole.PAGE_CHIP_LABEL))
        }
      }
    }
  }
}

@Composable
private fun FontPreviewRow(level: Int) {
  val family = rememberSelectedFontFamily()
  UIRow(level, MR.images.ic_visibility, tr(MR.strings.sk_ui_preview)) {
    Text(FONT_SAMPLE, Modifier.weight(2f), fontSize = 16.sp, fontFamily = family, maxLines = 2, color = skRole(SkRole.PAGE_LABEL))
  }
}

@Composable
fun FontPickerView() {
  ColumnWithScrollBar {
    AppBarTitle(tr(MR.strings.sk_ui_font))
    val current = remember { appPrefs.appFontFamily.state }.value
    var fonts by remember { mutableStateOf(installedFonts()) }

    FontOptionRow(tr(MR.strings.sk_ui_font_default), null, selected = current.isNullOrEmpty(), builtIn = Ubuntu) {
      appPrefs.appFontFamily.set(null)
    }
    FontOptionRow(tr(MR.strings.sk_ui_font_system), null, selected = current == SK_FONT_SYSTEM, builtIn = FontFamily.Default) {
      appPrefs.appFontFamily.set(SK_FONT_SYSTEM)
    }
    FontOptionRow(tr(MR.strings.sk_ui_font_inter), null, selected = current == SK_FONT_INTER, builtIn = Inter) {
      appPrefs.appFontFamily.set(SK_FONT_INTER)
    }
    fonts.forEach { f ->
      FontOptionRow(f.nameWithoutExtension, f, selected = current == f.name) {
        appPrefs.appFontFamily.set(f.name)
      }
    }

    val importFontLauncher = rememberFileChooserLauncher(true) { to: URI? ->
      if (to != null && saveFontFile(to) != null) {
        fonts = installedFonts()
      }
    }
    PagePill(0, tr(MR.strings.sk_ui_font_add), tr(MR.strings.sk_ui_font_add_desc), MR.images.ic_add, main = true, opens = true) {
      withLongRunningApi { importFontLauncher.launch("*/*") }
    }
    SectionBottomSpacer()
  }
}

// A pure choice list: no icon column, the chosen font marked at the right.
@Composable
private fun FontOptionRow(name: String, file: File?, selected: Boolean, builtIn: FontFamily? = null, onClick: () -> Unit) {
  val family = remember(file?.name) { file?.let { fontFamilyFromFile(it) } } ?: builtIn
  Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = BASE_PADDING, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        name,
        fontSize = 16.sp,
        fontFamily = family,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) skRole(SkRole.HEADING) else skRole(SkRole.PAGE_LABEL)
      )
      Text(FONT_SAMPLE, fontSize = 14.sp, fontFamily = family, color = skRole(SkRole.DIM_GOLD), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (selected) {
      Icon(painterResource(MR.images.ic_check), null, tint = skRole(SkRole.CHECK_ON))
    }
  }
}

private fun saveFontFile(uri: URI): String? {
  val name = getFileName(uri)
  if (name == null || name.substringAfterLast('.', "").lowercase() !in FONT_EXTENSIONS) {
    AlertManager.shared.showAlertMsg(generalGetString(MR.strings.sk_ui_font_not_font), generalGetString(MR.strings.sk_ui_font_not_font_text))
    return null
  }
  return try {
    val inputStream = uri.inputStream()!!
    val dest = File(fontsDir, name)
    Files.copy(inputStream, dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
    dest.name
  } catch (e: Exception) {
    AlertManager.shared.showAlertMsg(generalGetString(MR.strings.error), e.stackTraceToString())
    null
  }
}

// ───────────────────────── previews ─────────────────────────

@Composable
private fun prefColor(pref: SharedPreference<String?>, default: String): Color =
  remember { pref.state }.value?.colorFromReadableHex() ?: default.colorFromReadableHex()

@Composable
private fun ChatListPreviewRow(level: Int) {
  val nameColor = prefColor(appPrefs.chatListNameColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  UIRow(level, MR.images.ic_visibility, tr(MR.strings.sk_ui_preview)) {
    ProfileImage(size = 46.dp, image = null)
    Spacer(Modifier.width(8.dp))
    Text("白い熊", color = nameColor, style = MaterialTheme.typography.h3, fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun BubblePreview(level: Int) {
  val rcvBg = prefColor(appPrefs.bubbleReceivedBackgroundColor, AppPreferences.DEFAULT_BUBBLE_BACKGROUND_COLOR)
  val rcvText = prefColor(appPrefs.bubbleReceivedTextColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  val rcvBorder = prefColor(appPrefs.bubbleReceivedBorderColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  val sentBg = prefColor(appPrefs.bubbleSentBackgroundColor, AppPreferences.DEFAULT_BUBBLE_BACKGROUND_COLOR)
  val sentText = prefColor(appPrefs.bubbleSentTextColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  val sentBorder = prefColor(appPrefs.bubbleSentBorderColor, AppPreferences.DEFAULT_SHIROIKUMA_YELLOW)
  val roundness = remember { appPrefs.chatItemRoundness.state }.value.coerceIn(0f, 1f)
  val borderWidth = remember { appPrefs.bubbleBorderWidth.state }.value
  val senderIconSize = remember { appPrefs.bubbleSenderIconSize.state }.value
  val senderNameSize = remember { appPrefs.bubbleSenderNameSize.state }.value
  val shape = RoundedCornerShape(18.dp * roundness)

  @Composable
  fun bubble(bg: Color, border: Color, text: String, textColor: Color, senderRow: Boolean = false) {
    Box(
      Modifier
        .clip(shape)
        .background(bg)
        .let { if (borderWidth > 0f) it.border(borderWidth.dp, border, shape) else it }
        .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
      Column {
        Text(text, color = textColor, fontSize = LABEL_SIZE)
        if (senderRow) {
          Spacer(Modifier.height(3.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileImage(size = senderIconSize.dp, image = null, color = textColor)
            Spacer(Modifier.width(4.dp))
            Text("白い熊", color = textColor, fontSize = senderNameSize.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }

  Column(
    Modifier
      .fillMaxWidth()
      .padding(start = BASE_PADDING + INDENT_STEP * level, end = BASE_PADDING, top = 6.dp, bottom = 6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    bubble(rcvBg, rcvBorder, tr(MR.strings.sk_ui_sample_received), rcvText, senderRow = true)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
      bubble(sentBg, sentBorder, tr(MR.strings.sk_ui_sample_sent), sentText)
    }
  }
}

@Composable
private fun DateHeaderPreviewRow(level: Int) {
  val bold = remember { appPrefs.chatDateBold.state }.value
  val underline = remember { appPrefs.chatDateUnderline.state }.value
  UIRow(level, MR.images.ic_visibility, tr(MR.strings.sk_ui_preview)) {
    Text(
      tr(MR.strings.sk_ui_sample_date),
      fontSize = 14.sp,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
      textDecoration = if (underline) TextDecoration.Underline else null,
      color = MaterialTheme.colors.secondary
    )
  }
}

@Composable
private fun CallIconPreviewRow(level: Int) {
  val scale = remember { appPrefs.callIconScale.state }.value
  UIRow(level, MR.images.ic_visibility, tr(MR.strings.sk_ui_preview)) {
    Icon(painterResource(MR.images.ic_call), null, Modifier.size(24.dp * scale), tint = MaterialTheme.colors.primary)
    Spacer(Modifier.width(8.dp))
    Icon(painterResource(MR.images.ic_call_end), null, Modifier.size(24.dp * scale), tint = MaterialTheme.colors.secondary)
  }
}

// the configured tick size, capped so a ×15 tick doesn't blow the settings rows apart
@Composable
private fun tickPreviewSizeDp(): Float =
  BASE_TICK_HEIGHT_DP * min(remember { appPrefs.messageTickScale.state }.value, 3f)

private fun tickGlyphTitle(g: TickGlyph): StringResource = when (g) {
  TickGlyph.TICK1 -> MR.strings.sk_ui_glyph_tick1
  TickGlyph.TICK2 -> MR.strings.sk_ui_glyph_tick2
  TickGlyph.TICK3 -> MR.strings.sk_ui_glyph_tick3
  TickGlyph.DOT -> MR.strings.sk_ui_glyph_dot
  TickGlyph.CIRCLE_TICK -> MR.strings.sk_ui_glyph_circle_tick
  TickGlyph.ARROW_UP -> MR.strings.sk_ui_glyph_arrow_up
  TickGlyph.CLOCK -> MR.strings.sk_ui_glyph_clock
  TickGlyph.BANG -> MR.strings.sk_ui_glyph_bang
  TickGlyph.NONE -> MR.strings.sk_ui_glyph_none
}

// Glyph row + picker, ported from the ArcaneChat fork. The row shows the state's current glyph,
// and the picker previews every option at the configured size, colour and thickness — rendered by
// the same TickIcon the chat footer uses, so the choice is made on the picture and a preview can
// never drift from the real thing.
@Composable
private fun TickGlyphRow(
  level: Int,
  label: String,
  pref: SharedPreference<String?>,
  default: TickGlyph,
  colorPref: SharedPreference<String?>,
  defaultColor: String,
) {
  val glyph = TickGlyph.from(remember { pref.state }.value, default)
  val color = prefColor(colorPref, defaultColor)
  val thickness = remember { appPrefs.messageTickThickness.state }.value
  val sizeDp = tickPreviewSizeDp()
  UIRow(level, MR.images.ic_more_horiz, label, click = { showTickGlyphPicker(label, pref, default, color, sizeDp, thickness) }) {
    Text(tr(tickGlyphTitle(glyph)), fontSize = NOTE_SIZE, color = skRole(SkRole.DIM_GOLD))
    Spacer(Modifier.width(12.dp))
    Box(Modifier.widthIn(min = 24.dp), contentAlignment = Alignment.CenterEnd) {
      TickIcon(glyph = glyph, color = color, sizeDp = sizeDp, thickness = thickness)
    }
  }
}

private fun showTickGlyphPicker(
  title: String,
  pref: SharedPreference<String?>,
  default: TickGlyph,
  color: Color,
  sizeDp: Float,
  thickness: Float,
) {
  ModalManager.start.showModal {
    ColumnWithScrollBar {
      AppBarTitle(title)
      val current = TickGlyph.from(remember { pref.state }.value, default)
      // a pure choice list: one mark column, no icons
      TickGlyph.values().forEach { g ->
        Row(
          Modifier.fillMaxWidth().clickable { pref.set(g.key); ModalManager.start.closeModal() }.padding(horizontal = BASE_PADDING, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (g == current) {
            Icon(painterResource(MR.images.ic_done_filled), null, Modifier.size(18.dp), tint = skRole(SkRole.CHECK_ON))
            Spacer(Modifier.width(6.dp))
          } else {
            Spacer(Modifier.width(24.dp))
          }
          Text(tr(tickGlyphTitle(g)), Modifier.weight(1f), fontSize = LABEL_SIZE, color = skRole(SkRole.PAGE_LABEL))
          TickIcon(glyph = g, color = color, sizeDp = sizeDp, thickness = thickness)
        }
      }
      SectionBottomSpacer()
    }
  }
}

// ───────────────────────── Diagnostics ─────────────────────────
// The Diagnostics section every 白い熊 app carries (global skill “diagnostics-ui-settings”) — every
// log behind its own switch, all off by default; files in
// “Android/data/shiroikuma.simplex/files/diag/”, export, share, purge, keep-N-days.

@Composable
private fun DiagnosticsSection() {
  UINote(1, tr(MR.strings.sk_diag_note))
  val refresh = remember { mutableStateOf(0) }
  UISubheading(tr(MR.strings.sk_diag_sub_service), 1)
  DiagSwitchRow(2, ShiroikumaDiag.Kind.SERVICE, refresh)
  DiagSwitchRow(2, ShiroikumaDiag.Kind.DEVICE, refresh)
  UISubheading(tr(MR.strings.sk_diag_sub_network), 1)
  DiagSwitchRow(2, ShiroikumaDiag.Kind.NETWORK, refresh)
  UISubheading(tr(MR.strings.sk_diag_sub_messages), 1)
  DiagSwitchRow(2, ShiroikumaDiag.Kind.MESSAGES, refresh)
  UISubheading(tr(MR.strings.sk_diag_sub_recorded), 1)
  DiagRecordedData(2, refresh)
}

/** Bold label, bold-monospace tag line, dim-gold description, a thin dim-gold rule on the left. */
@Composable
private fun DiagSwitchRow(level: Int, kind: ShiroikumaDiag.Kind, refresh: MutableState<Int>) {
  val on = remember { kind.pref.state }.value
  val toggle = { v: Boolean -> ShiroikumaDiag.set(kind, v); refresh.value++ }
  UIRow(
    level, MR.images.ic_toggle_on, tr(kind.title), tint = skRole(SkRole.ICON_CONNECT),
    description = tr(kind.description),
    tag = {
      Row {
        Text(kind.tag, fontSize = NOTE_SIZE, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = skRole(SkRole.HEADING))
        Text("  ·  _<day>.txt", fontSize = NOTE_SIZE, color = skRole(SkRole.DIM_GOLD))
      }
    },
    click = { toggle(!on) }
  ) {
    DefaultSwitch(checked = on, onCheckedChange = { toggle(it) })
  }
}

private fun diagSize(bytes: Long): String = when {
  bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1048576.0)
  bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
  else -> "$bytes B"
}

private fun diagWhen(t: Long, pattern: String) = java.text.SimpleDateFormat(pattern, java.util.Locale.US).format(java.util.Date(t))

@Composable
private fun DiagRecordedData(level: Int, refresh: MutableState<Int>) {
  val summary = remember { mutableStateOf<ShiroikumaDiag.Summary?>(null) }
  val busy = remember { mutableStateOf(false) }
  LaunchedEffect(refresh.value) {
    summary.value = withContext(Dispatchers.IO) { ShiroikumaDiag.summarize() }
  }
  // retention is applied on leaving the page (and at every start)
  DisposableEffect(Unit) { onDispose { Thread { ShiroikumaDiag.cleanup() }.start() } }

  val s = summary.value
  UIRow(
    level, MR.images.ic_inventory_2, tr(MR.strings.sk_diag_stored), tint = skRole(SkRole.ICON_SHARE),
    description = when {
      s == null -> tr(MR.strings.sk_diag_counting)
      s.files == 0 -> tr(MR.strings.sk_diag_nothing)
      else -> tr(MR.strings.sk_diag_stored_summary).format(s.files, diagSize(s.bytes), diagWhen(s.first, "yyyy-MM-dd HH:mm"), diagWhen(s.last, "yyyy-MM-dd HH:mm"))
    }
  )

  val keep = remember { appPrefs.diagKeepDays.state }.value
  UIRow(level, MR.images.ic_timer, tr(MR.strings.sk_diag_keep), labelWeight = 0.4f) {
    Slider(
      keep.toFloat(),
      onValueChange = { appPrefs.diagKeepDays.set(it.roundToInt()) },
      Modifier.weight(0.6f).padding(horizontal = 6.dp),
      valueRange = 0f..30f,
      steps = 29,
      colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
    )
    Text(if (keep == 0) tr(MR.strings.sk_diag_keep_all) else tr(MR.strings.sk_diag_keep_days).format(keep), Modifier.widthIn(min = 48.dp), fontSize = NOTE_SIZE, textAlign = TextAlign.End, color = skRole(SkRole.PAGE_LABEL))
  }

  val exportLauncher = rememberDirectoryChooserLauncher { picked ->
    if (picked == null) return@rememberDirectoryChooserLauncher
    busy.value = true
    withBGApi {
      val msg = try {
        generalGetString(MR.strings.sk_diag_exported).format(ShiroikumaDiag.export(picked))
      } catch (e: Throwable) {
        generalGetString(MR.strings.sk_diag_export_failed).format(e.message ?: e.toString())
      }
      withContext(Dispatchers.Main) {
        busy.value = false
        showToast(msg)
      }
    }
  }
  val empty = s == null || s.files == 0
  val enabled = !empty && !busy.value
  PagePill(level, tr(MR.strings.sk_diag_export), tr(MR.strings.sk_diag_export_desc), MR.images.ic_ios_share, main = true, opens = true, enabled = enabled) {
    withLongRunningApi { exportLauncher.launch(diagExportInitialDir()) }
  }
  PagePill(level, tr(MR.strings.sk_diag_share), tr(MR.strings.sk_diag_share_desc), MR.images.ic_share, opens = true, enabled = enabled) { diagShare(ShiroikumaDiag.files()) }
  PagePill(level, tr(MR.strings.sk_diag_purge), tr(MR.strings.sk_diag_purge_desc), MR.images.ic_delete_forever, destructive = true, enabled = enabled) {
    val sum = s ?: return@PagePill
    AlertManager.shared.showAlertDialog(
      title = generalGetString(MR.strings.sk_diag_purge_q),
      text = diagPurgeText(sum),
      confirmText = generalGetString(MR.strings.sk_diag_purge_confirm),
      onConfirm = {
        val n = ShiroikumaDiag.purge()
        refresh.value++
        showToast(generalGetString(MR.strings.sk_diag_purged).format(n))
      },
      destructive = true,
      parseHtml = false,
    )
  }
}

private fun diagPurgeText(s: ShiroikumaDiag.Summary): String = buildString {
  append(generalGetString(MR.strings.sk_diag_purge_text).format(s.files, diagSize(s.bytes)))
  append("\n")
  val line = generalGetString(MR.strings.sk_diag_purge_line)
  s.kinds.forEach { (kind, k) -> append("\n• ").append(line.format(kind, k[0], diagSize(k[1]))) }
  append("\n")
  s.days.forEach { (day, span) -> append("\n• $day  ${diagWhen(span[0], "HH:mm")} – ${diagWhen(span[1], "HH:mm")}") }
}

// ───────────────────────── an avatar of one's own making ─────────────────────────

/** The row on a contact's or a member's page that opens [SkLocalAvatarView]. */
@Composable
fun SkLocalAvatarButton(key: String, name: String) {
  SettingsActionItem(
    painterResource(MR.images.ic_edit),
    stringResource(MR.strings.sk_avatar_local),
    click = { ModalManager.end.showModal { SkLocalAvatarView(key, name) } }
  )
}

/**
 * One character and a font: the avatar this contact or member has on this device (SkLocalAvatar.kt).
 * Every change is kept at once; an empty field removes the avatar.
 */
@Composable
fun SkLocalAvatarView(key: String, name: String) {
  ColumnWithScrollBar {
    AppBarTitle(tr(MR.strings.sk_avatar_local))
    val saved = SkLocalAvatars.get(key)
    // The field keeps what is typed, so an input method can compose; the avatar takes its first character.
    var text by rememberSaveable { mutableStateOf(saved?.glyph ?: "") }
    var font by rememberSaveable { mutableStateOf(saved?.font) }
    var fonts by remember { mutableStateOf(installedFonts()) }
    var zoom by rememberSaveable { mutableStateOf(saved?.zoom ?: 1f) }
    var border by rememberSaveable { mutableStateOf(saved?.border ?: true) }
    fun store() = SkLocalAvatars.set(key, SkLocalAvatars.firstGlyph(text).let { if (it.isEmpty()) null else SkLocalAvatar(it, font, zoom, border) })

    Row(Modifier.fillMaxWidth().padding(horizontal = BASE_PADDING, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      val glyph = SkLocalAvatars.firstGlyph(text)
      if (glyph.isNotEmpty()) SkGlyphAvatar(96.dp, SkLocalAvatar(glyph, font, zoom, border))
      else Box(Modifier.size(96.dp).border(1.dp, skRole(SkRole.DIM_GOLD), CircleShape))
      Spacer(Modifier.width(16.dp))
      Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = skRole(SkRole.HEADING), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    UINote(0, tr(MR.strings.sk_avatar_local_desc))

    UISubheading(tr(MR.strings.sk_avatar_local_char), 0)
    OutlinedTextField(
      value = text,
      onValueChange = { text = it; store() },
      modifier = Modifier.padding(horizontal = BASE_PADDING, vertical = 6.dp).width(160.dp),
      singleLine = true,
      textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, color = skRole(SkRole.PAGE_LABEL)),
      colors = TextFieldDefaults.outlinedTextFieldColors(
        focusedBorderColor = MaterialTheme.colors.primary,
        unfocusedBorderColor = skRole(SkRole.DIM_GOLD),
        cursorColor = MaterialTheme.colors.primary
      )
    )
    UINote(0, tr(MR.strings.sk_avatar_local_char_desc))

    UIRow(0, MR.images.ic_arrows_left_right, tr(MR.strings.sk_avatar_local_zoom), tint = skRole(SkRole.ICON_CONNECT), labelWeight = 0.5f) {
      Slider(
        zoom.coerceIn(SK_GLYPH_ZOOM_MIN, SK_GLYPH_ZOOM_MAX),
        onValueChange = { zoom = it; store() },
        Modifier.weight(0.5f).padding(horizontal = 6.dp),
        valueRange = SK_GLYPH_ZOOM_MIN..SK_GLYPH_ZOOM_MAX
      )
      Text("${(zoom * 100).roundToInt()}%", Modifier.widthIn(min = 48.dp), fontSize = NOTE_SIZE, textAlign = TextAlign.End, color = skRole(SkRole.PAGE_LABEL))
    }
    UIRow(0, MR.images.ic_toggle_on, tr(MR.strings.sk_avatar_local_border), tint = skRole(SkRole.ICON_CONNECT), click = { border = !border; store() }) {
      DefaultSwitch(checked = border, onCheckedChange = { border = it; store() })
    }

    UISubheading(tr(MR.strings.sk_ui_font), 0)
    FontOptionRow(tr(MR.strings.sk_ui_font_default), null, selected = font.isNullOrEmpty()) { font = null; store() }
    fonts.forEach { f ->
      FontOptionRow(f.nameWithoutExtension, f, selected = font == f.name) { font = f.name; store() }
    }
    val importFontLauncher = rememberFileChooserLauncher(true) { to: URI? ->
      val added = if (to != null) saveFontFile(to) else null
      if (added != null) {
        fonts = installedFonts()
        font = added
        store()
      }
    }
    PagePill(0, tr(MR.strings.sk_ui_font_add), tr(MR.strings.sk_ui_font_add_desc), MR.images.ic_add, main = true, opens = true) {
      withLongRunningApi { importFontLauncher.launch("*/*") }
    }
    if (saved != null) {
      PagePill(0, tr(MR.strings.sk_avatar_local_remove), icon = MR.images.ic_delete, destructive = true) {
        text = ""
        zoom = 1f
        border = true
        SkLocalAvatars.set(key, null)
      }
    }
    SectionBottomSpacer()
  }
}
