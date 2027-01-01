package chat.simplex.common.views.helpers.skshare

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import chat.simplex.common.views.helpers.withLongRunningApi
import chat.simplex.common.views.helpers.skfiles.rememberSkOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.simplex.common.platform.showToast
import chat.simplex.common.ui.sk.SkSwitch
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.skfiles.SkDialog
import chat.simplex.common.views.helpers.skfiles.SkPill
import chat.simplex.common.views.helpers.skfiles.SkTextField
import chat.simplex.common.views.helpers.skfiles.skPillFrame
import chat.simplex.common.views.helpers.skfiles.skPillShape
import chat.simplex.res.*
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource

/**
 * The editor of a pill of the share dialog, an app or a direct target: "Edit…" in the menu of a long press. The form was
 * chosen by 白い熊 on 2026-12-31 and is the same in every sister app (the theme's "The editor of a share pill"): everything
 * open, nothing behind a further tap. Ported from 白い熊 空中線 (ui/sk/SkShareEditor.kt).
 *
 * It opens by itself, on a target that [isNew], when the app that was asked for a destination says that it is a protected
 * one. Nothing is written before Save; Cancel keeps nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkShareEditor(of: SkShareTarget, isNew: Boolean, isProtected: Boolean, onDismiss: () -> Unit, onSaved: () -> Unit) {
  val before = remember { if (isNew) null else SkShareTargets.edits[of.key] }
  var target by remember { mutableStateOf(of) }
  var warned by remember { mutableStateOf(isProtected) }
  var name by remember { mutableStateOf(of.shownName(before)) }
  var icon by remember { mutableStateOf(before?.icon) }
  var picture by remember { mutableStateOf(before?.picture) }
  var color by remember { mutableStateOf(before?.color) }
  var frame by remember { mutableStateOf(before?.frame == true) }
  var text by remember { mutableStateOf(before?.text == true) }
  var picking by remember { mutableStateOf(false) }
  var listing by remember { mutableStateOf(false) }
  val context = LocalContext.current; val scope = rememberCoroutineScope()
  val unnamed = stringResource(MR.strings.sk_share_unnamed); val exists = stringResource(MR.strings.sk_share_exists); val gone = stringResource(MR.strings.sk_share_app_gone)

  // only what differs from the pill as it is by itself
  val edit = SkShareEdit(name.trim().takeIf { it.isNotEmpty() && it != target.label }, icon, picture, color, color != null && frame, color != null && text).takeIf { it.changed }

  val choose = rememberLauncherForActivityResult(SkPickDestination()) { picked ->
    val old = target.link
    if (picked != null && old != null) {
      val link = SkShareLink(old.app, picked.destination, picked.label ?: unnamed, picked.picture)
      if (link.key != of.key && SkShareTargets.links.any { it.key == link.key }) showToast(exists)
      else {
        // a name of one's own stays, the name of the old destination does not
        if (edit?.name == null) name = link.name
        target = SkShareTarget(link.key, link.name, target.icon, null, link)
        warned = picked.isProtected
      }
    }
  }
  val unread = stringResource(MR.strings.sk_share_picture_unread)
  fun take(make: () -> SkSharePicture?) { scope.launch { val made = withContext(Dispatchers.IO) { make() }; if (made != null) { picture = made; icon = null } else showToast(unread) } }
  // one picture, by our file dialog, or by Android's picker where the app may not see all files
  val systemPicture = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) take { SkShareIcons.ofFile(context, uri) } }
  val choosePicture = rememberSkOpen(listOf("image/*"), what = stringResource(MR.strings.sk_share_picture_what), system = { systemPicture.launch("image/*") }) { picked ->
    picked.firstOrNull()?.let { u -> take { SkShareIcons.ofFile(context, Uri.parse(u.toString())) } }
  }
  fun save() {
    val link = target.link
    if (link == null) SkShareTargets.storeEdit(target.key, edit)
    else if (!SkShareTargets.save(if (isNew) null else of.key, link, edit)) { showToast(exists); return }
    onSaved()
  }

  val label = skRole(SkRole.MENU_LABEL)
  // the pill itself is the preview, as it will look with the two switches
  if (picking) SkColorPicker(
    stringResource(MR.strings.sk_share_color), color ?: label.toArgb(),
    preview = { SkSharePreview(target, SkShareEdit(edit?.name, icon, picture, it, frame, text)) }, onCancel = { picking = false },
  ) { color = it; picking = false }
  if (listing) SkAppIconDialog(onDismiss = { listing = false }) { id -> listing = false; take { SkShareIcons.ofApp(context, id) } }

  SkDialog(onDismiss = onDismiss, title = stringResource(MR.strings.sk_share_editor), icon = Icons.Rounded.Edit, iconTint = skRole(SkRole.ICON_CONTACT), wide = true, buttons = {
    Foot(
      reset = if (edit == null) null else ({ name = target.label; icon = null; picture = null; color = null; frame = false; text = false }),
      save = stringResource(if (isNew) MR.strings.sk_share_editor_add else MR.strings.save_verb), onCancel = onDismiss, onSave = ::save,
    )
  }) {
    if (warned) {
      val ink = skRole(SkRole.SHARE_CAUTION)
      Row(Modifier.fillMaxWidth().border(1.25.dp, ink, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Lock, null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(MR.strings.sk_share_protected), color = ink, fontSize = 14.sp)
      }
      Spacer(Modifier.height(8.dp))
    }
    // the pill as it will be
    SkSharePreview(target, edit)

    target.link?.let { link ->
      Caption(MR.strings.sk_share_send_to)
      val ink = skRole(SkRole.BUTTON_LABEL)
      Row(
        Modifier.fillMaxWidth().clip(skPillShape()).background(skRole(SkRole.BUTTON_GROUND)).skPillFrame(false, skRole(SkRole.BUTTON_FRAME), skPillShape())
          .clickable(role = Role.Button) { runCatching { choose.launch(link.app to link.destination) }.onFailure { showToast(gone) } }
          .padding(start = 12.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val app = target.icon
        if (app != null) Image(app, null, Modifier.size(22.dp)) else Icon(Icons.Rounded.Share, null, tint = ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(link.name, color = ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("›", color = ink, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
      }
    }

    Caption(MR.strings.sk_share_name)
    SkTextField(name, { name = it }, singleLine = true, hint = target.label)

    Caption(MR.strings.sk_share_icon)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Tile(icon == null && picture == null, target.label, { icon = null; picture = null }) { SkShareOwnIcon(target, Modifier.fillMaxSize()) }
      SK_SHARE_GLYPHS.entries.forEachIndexed { i, (key, glyph) ->
        // read aloud in the app's language, not by its key
        Tile(icon == key && picture == null, stringResource(MR.strings.sk_share_icon_n, i + 1), { icon = key; picture = null }) { Icon(glyph, null, tint = color?.let { Color(it) } ?: label, modifier = Modifier.fillMaxSize()) }
      }
    }

    // any app's icon, any picture: the one in use shows it, and then no tile above is marked
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      val ofApp = picture?.takeIf { it.ofApp }; val ofFile = picture?.takeIf { !it.ofApp }
      SkPill(stringResource(MR.strings.sk_share_app_icon), main = ofApp != null, opens = true, icon = Icons.Rounded.Apps, iconTint = skRole(SkRole.FOUND_APPS), textSize = 15.sp,
        modifier = Modifier.semantics { selected = ofApp != null }, picture = ofApp?.image) { listing = true }
      SkPill(stringResource(MR.strings.sk_share_picture), main = ofFile != null, opens = true, icon = Icons.Rounded.Image, iconTint = skRole(SkRole.FOUND_PICTURES), textSize = 15.sp,
        modifier = Modifier.semantics { selected = ofFile != null }, picture = ofFile?.image) { withLongRunningApi { choosePicture() } }
    }

    Caption(MR.strings.sk_share_color)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      // first the colours the icon has by itself
      Row(
        Modifier.clip(skPillShape()).skPillFrame(color == null, skRole(if (color == null) SkRole.BUTTON_MAIN_FRAME else SkRole.BUTTON_FRAME), skPillShape())
          .selectable(color == null, role = Role.RadioButton) { color = null }.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val own = if (icon == null) Brush.linearGradient(listOf(0xFFFF3D7F, 0xFFFF8000, 0xFF00B0FF, 0xFF0066FF).map { Color(it) }) else SolidColor(label)
        Box(Modifier.size(34.dp).background(own, CircleShape).border(1.dp, skRole(SkRole.SHARE_TILE), CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(MR.strings.sk_share_own_colors), color = skRole(SkRole.DIALOG_TEXT), fontSize = 14.sp, fontWeight = if (color == null) FontWeight.Bold else FontWeight.Normal)
      }
      SK_SHARE_COLORS.forEach { each -> Swatch(each, color == each) { color = each } }
      // last any other colour; it shows the one in use when that is none of the swatches
      Swatch(color?.takeIf { it !in SK_SHARE_COLORS }, color != null && color !in SK_SHARE_COLORS, "…") { picking = true }
    }

    Spacer(Modifier.height(8.dp))
    Toggle(MR.strings.sk_share_color_frame, frame, color != null) { frame = it }
    Toggle(MR.strings.sk_share_color_text, text, color != null) { text = it }
  }
}

@Composable
private fun Caption(label: StringResource) = Text(stringResource(label), color = skRole(SkRole.DIM_GOLD), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

/** One icon to choose; the chosen one has the thick frame. */
@Composable
private fun Tile(chosen: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
  val shape = RoundedCornerShape(10.dp)
  Box(
    Modifier.size(44.dp).clip(shape).border(if (chosen) 3.dp else 1.dp, skRole(if (chosen) SkRole.BUTTON_MAIN_FRAME else SkRole.SHARE_TILE), shape)
      .selectable(chosen, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label }.padding(9.dp),
    contentAlignment = Alignment.Center,
  ) { content() }
}

/** One colour to choose; the chosen one has a ring around it with the ground between, so that yellow shows it too. */
@Composable
private fun Swatch(argb: Int?, chosen: Boolean, sign: String? = null, onClick: () -> Unit) {
  val label = if (sign != null || argb == null) stringResource(MR.strings.sk_share_color_other) else "#%08X".format(argb)
  Box(
    Modifier.size(34.dp).clip(CircleShape).then(if (chosen) Modifier.border(3.dp, skRole(SkRole.BUTTON_MAIN_FRAME), CircleShape) else Modifier)
      .selectable(chosen, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
  ) {
    Box(Modifier.fillMaxSize().padding(if (chosen) 5.dp else 0.dp).background(argb?.let { Color(it) } ?: Color.Transparent, CircleShape).border(1.dp, skRole(SkRole.SHARE_TILE), CircleShape))
    // over a colour of one's own the ring alone says it
    if (sign != null && argb == null) Text(sign, color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp)
  }
}

/** What else the colour goes to; without one it has nothing to do and stands back. */
@Composable
private fun Toggle(label: StringResource, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    SkSwitch(on, null)
    Spacer(Modifier.width(12.dp))
    Text(stringResource(label), color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp, modifier = Modifier.weight(1f))
  }
}

/** Reset at the left where something was changed, the others at the right; Reset on a line of its own when it is too narrow. */
@Composable
private fun Foot(reset: (() -> Unit)?, save: String, onCancel: () -> Unit, onSave: () -> Unit) {
  Layout(content = {
    SkPill(stringResource(MR.strings.cancel_verb), icon = Icons.Rounded.Close, onClick = onCancel)
    SkPill(save, icon = Icons.Rounded.Check, main = true, onClick = onSave)
    if (reset != null) SkPill(stringResource(MR.strings.sk_share_reset), icon = Icons.Rounded.RestartAlt, onClick = reset)
  }, modifier = Modifier.fillMaxWidth()) { parts, room ->
    val gap = 8.dp.roundToPx(); val wide = room.maxWidth
    val put = parts.map { it.measure(Constraints(maxWidth = wide)) }
    val cancel = put[0]; val main = put[1]; val back = put.getOrNull(2)
    val stacked = back != null && back.width + gap + cancel.width + gap + main.width > wide
    val y = if (stacked) back!!.height + gap else 0
    layout(wide, y + maxOf(cancel.height, main.height, if (stacked) 0 else back?.height ?: 0)) {
      back?.placeRelative(0, 0)
      main.placeRelative(wide - main.width, y)
      cancel.placeRelative(wide - main.width - gap - cancel.width, y)
    }
  }
}

/**
 * Asks for any colour, beginning with [start]: at the top the [preview] of the colour in use, following every movement; the
 * swatches; red, green and blue from 0 to 255, each with its value; the hex field. All follow each other; Cancel changes nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkColorPicker(title: String, start: Int, preview: @Composable (Int) -> Unit, onCancel: () -> Unit, onPicked: (Int) -> Unit) {
  var argb by remember { mutableIntStateOf(start or 0xFF000000.toInt()) }
  SkDialog(onDismiss = onCancel, title = title, icon = Icons.Rounded.Palette, iconTint = skRole(SkRole.ICON_SHARE), wide = true,
    pinned = { preview(argb); Spacer(Modifier.height(12.dp)) },
    buttons = {
      SkPill(stringResource(MR.strings.cancel_verb), icon = Icons.Rounded.Close, onClick = onCancel)
      SkPill(stringResource(MR.strings.sk_share_color_take), icon = Icons.Rounded.Check, main = true) { onPicked(argb) }
    },
  ) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      SK_SHARE_COLORS.forEach { c -> Swatch(c, c == argb) { argb = c } }
    }
    Spacer(Modifier.height(8.dp))
    Channel(stringResource(MR.strings.sk_color_red), (argb shr 16) and 0xFF, Color(0xFFFF2222)) { argb = (argb and 0xFF00FFFF.toInt()) or (it shl 16) }
    Channel(stringResource(MR.strings.sk_color_green), (argb shr 8) and 0xFF, Color(0xFF33DD33)) { argb = (argb and 0xFFFF00FF.toInt()) or (it shl 8) }
    Channel(stringResource(MR.strings.sk_color_blue), argb and 0xFF, Color(0xFF3399FF)) { argb = (argb and 0xFFFFFF00.toInt()) or it }
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(34.dp).background(Color(argb), CircleShape).border(1.dp, skRole(SkRole.SHARE_TILE), CircleShape))
      Spacer(Modifier.width(8.dp))
      Box(Modifier.weight(1f)) { HexField(argb) { argb = it } }
    }
  }
}

/** A colour written as #RRGGBB; null while it is not one. */
private fun readHex(text: String): Int? {
  val digits = text.trim().removePrefix("#")
  if (digits.length != 6 || digits.any { it !in '0'..'9' && it.lowercaseChar() !in 'a'..'f' }) return null
  return digits.toLong(16).toInt() or 0xFF000000.toInt()
}

/** The number of the colour. What is being typed stays as it is, and counts as soon as it is a colour; any other change is written into it. */
@Composable
private fun HexField(argb: Int, onChange: (Int) -> Unit) {
  fun written(v: Int) = "#%06X".format(v and 0xFFFFFF)
  var text by remember { mutableStateOf(written(argb)) }
  LaunchedEffect(argb) { if (readHex(text) != argb) text = written(argb) }
  SkTextField(text, { typed -> text = typed.trim().take(7); readHex(text)?.takeIf { it != argb }?.let(onChange) }, singleLine = true, hint = "#RRGGBB")
}

@Composable
private fun Channel(name: String, value: Int, tint: Color, onChange: (Int) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(name, color = skRole(SkRole.DIALOG_TEXT), fontSize = 14.sp, modifier = Modifier.width(64.dp), maxLines = 1)
    Slider(value.toFloat(), { onChange(Math.round(it).coerceIn(0, 255)) }, Modifier.weight(1f).height(34.dp), valueRange = 0f..255f,
      colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint, inactiveTrackColor = skRole(SkRole.SHARE_LINE)))
    Text("$value", color = skRole(SkRole.DIALOG_TEXT), fontSize = 14.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(40.dp).padding(start = 6.dp))
  }
}
