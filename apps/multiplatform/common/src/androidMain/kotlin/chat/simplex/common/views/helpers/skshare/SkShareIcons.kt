package chat.simplex.common.views.helpers.skshare

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.skfiles.SkDialog
import chat.simplex.common.views.helpers.skfiles.SkPill
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.Collator
import kotlin.math.roundToInt

// The icon of any app and any picture as the icon of a pill of the share dialog (白い熊, 2026-12-31; the theme's "The editor
// of a share pill"). Either is kept with the pill as a small PNG, so that it stays when the app or the picture is gone.
// Ported from 白い熊 空中線 (ui/sk/SkShareIcons.kt).

/** A picture chosen for a pill: a PNG in Base64, and whether it is the icon of an app or came from a file. */
internal data class SkSharePicture(val png: String, val ofApp: Boolean) {
  val image: ImageBitmap? by lazy { SkShareIcons.unpacked(png) }
}

internal object SkShareIcons {
  /** Every kept picture is a square of this many pixels. */
  const val EDGE = 96

  fun packed(bitmap: Bitmap): String = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.let { Base64.encodeToString(it.toByteArray(), Base64.NO_WRAP) }

  fun unpacked(png: String): ImageBitmap? = runCatching { Base64.decode(png, Base64.DEFAULT).let { BitmapFactory.decodeByteArray(it, 0, it.size) }.asImageBitmap() }.getOrNull()

  /** The icon of the app [id]. Not for the main thread. */
  fun ofApp(context: Context, id: String): SkSharePicture? = runCatching { SkSharePicture(packed(context.packageManager.getApplicationIcon(id).toBitmap(EDGE, EDGE)), ofApp = true) }.getOrNull()

  /** The middle square of the picture at [uri]; null where it cannot be read. Not for the main thread. */
  fun ofFile(context: Context, uri: Uri): SkSharePicture? = runCatching { SkSharePicture(packed(square(context, uri)), ofApp = false) }.getOrNull()

  private fun square(context: Context, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
      val source = if (uri.scheme == "file") ImageDecoder.createSource(File(uri.path!!)) else ImageDecoder.createSource(context.contentResolver, uri)
      // read at the size it is kept in, and turned as the camera says: a large photo is never whole in memory
      return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val by = EDGE / minOf(info.size.width, info.size.height).toFloat()
        val wide = (info.size.width * by).roundToInt().coerceAtLeast(EDGE); val tall = (info.size.height * by).roundToInt().coerceAtLeast(EDGE)
        decoder.setTargetSize(wide, tall)
        val left = (wide - EDGE) / 2; val top = (tall - EDGE) / 2
        decoder.crop = Rect(left, top, left + EDGE, top + EDGE)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
      }
    }
    fun <T> read(options: BitmapFactory.Options, then: (Bitmap?) -> T): T = context.contentResolver.openInputStream(uri).use { then(BitmapFactory.decodeStream(it, null, options)) }
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    read(size) { }
    var by = 1
    while (minOf(size.outWidth, size.outHeight) / (by * 2) >= EDGE) by *= 2
    return read(BitmapFactory.Options().apply { inSampleSize = by }) { ThumbnailUtils.extractThumbnail(it!!, EDGE, EDGE) }
  }

  /** An installed app; its icon is read when its row comes into sight. */
  class App(val id: String, val name: String, val info: ApplicationInfo) { var icon by mutableStateOf<ImageBitmap?>(null) }

  /** Every installed app that has an icon, by name. Not for the main thread. */
  fun apps(context: Context): List<App> {
    val pm = context.packageManager; val names = Collator.getInstance()
    return pm.getInstalledApplications(0).filter { it.icon != 0 }.map { App(it.packageName, it.loadLabel(pm).toString(), it) }.sortedWith { a, b -> names.compare(a.name, b.name) }
  }

  fun isSister(id: String) = id.startsWith("shiroikuma.")
}

/** The list of the installed apps, searched by name or app ID; a tap hands over the ID of the app. */
@Composable
internal fun SkAppIconDialog(onDismiss: () -> Unit, onPicked: (String) -> Unit) {
  val context = LocalContext.current
  val iconPx = with(LocalDensity.current) { 32.dp.roundToPx() }
  var query by remember { mutableStateOf("") }
  var sisters by remember { mutableStateOf(false) }
  val apps by produceState<List<SkShareIcons.App>?>(null) { value = withContext(Dispatchers.IO) { runCatching { SkShareIcons.apps(context) }.getOrDefault(emptyList()) } }
  val all = apps
  val found = remember(all, query, sisters) {
    val word = query.trim()
    all.orEmpty().filter { (!sisters || SkShareIcons.isSister(it.id)) && (word.isEmpty() || it.name.contains(word, ignoreCase = true) || it.id.contains(word, ignoreCase = true)) }
  }
  SkDialog(onDismiss = onDismiss, title = stringResource(MR.strings.sk_share_app_icon_title), icon = Icons.Rounded.Apps, iconTint = skRole(SkRole.FOUND_APPS), wide = true, scrolls = false,
    pinned = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Family(sisters) { sisters = !sisters }
        Spacer(Modifier.width(8.dp))
        AppSearch(query, stringResource(MR.strings.sk_share_app_icon_hint), Modifier.weight(1f), found = found.size, total = all.orEmpty().size) { query = it }
      }
      Spacer(Modifier.height(8.dp))
    },
    buttons = { SkPill(stringResource(MR.strings.cancel_verb), icon = Icons.Rounded.Close, onClick = onDismiss) },
  ) {
    if (all == null || found.isEmpty()) Text(stringResource(if (all == null) MR.strings.sk_files_reading else MR.strings.sk_share_app_icon_none), color = skRole(SkRole.DIM_GOLD), fontSize = 15.sp, modifier = Modifier.padding(8.dp))
    else LazyVerticalGrid(GridCells.Adaptive(280.dp), Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(found, key = { it.id }) { app ->
        LaunchedEffect(app) { if (app.icon == null) app.icon = withContext(Dispatchers.IO) { runCatching { app.info.loadIcon(context.packageManager).toBitmap(iconPx, iconPx).asImageBitmap() }.getOrNull() } }
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onPicked(app.id) }.padding(horizontal = 6.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(32.dp)) { app.icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
          Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(app.name, color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(app.id, color = skRole(SkRole.DIM_GOLD), fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
          }
        }
      }
    }
  }
}

/** 族: the sister apps only. Off a thin frame, on a 3 dp frame with a glow, as on every screen that lists apps. */
@Composable
private fun Family(on: Boolean, onClick: () -> Unit) {
  val accent = skRole(SkRole.FILTER_ON); val glow = skRole(SkRole.FILTER_GLOW); val says = stringResource(MR.strings.sk_share_sisters)
  Box(
    Modifier.size(40.dp).drawBehind {
      // the glow: rings of the colour, fading outwards
      if (on) for (i in 1..6) drawCircle(glow.copy(alpha = 0.10f * (7 - i) / 6f), radius = size.minDimension / 2 + i * 1.5.dp.toPx())
    }.clip(CircleShape).border(if (on) 3.dp else 1.25.dp, if (on) accent else skRole(SkRole.FILTER_OFF), CircleShape)
      .toggleable(on, role = Role.Switch) { onClick() }.semantics { contentDescription = says },
    contentAlignment = Alignment.Center,
  ) { Text("族", color = accent, fontSize = 18.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
}

/** The house search field: a pill with the glass, the text, ✕ while there is some, and found / all. */
@Composable
private fun AppSearch(text: String, hint: String, modifier: Modifier, found: Int, total: Int, onText: (String) -> Unit) {
  Row(modifier.heightIn(min = 48.dp).border(1.25.dp, skRole(SkRole.BUTTON_FRAME), CircleShape).padding(start = 16.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Rounded.Search, null, tint = skRole(SkRole.ICON_VIEW), modifier = Modifier.size(24.dp))
    Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
      if (text.isEmpty()) Text(hint, color = skRole(SkRole.DIM_GOLD), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
      BasicTextField(text, onText, Modifier.fillMaxWidth(), singleLine = true, textStyle = TextStyle(color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp), cursorBrush = SolidColor(skRole(SkRole.HEADING)))
    }
    if (text.isNotEmpty()) Box(Modifier.size(38.dp).clip(CircleShape).clickable { onText("") }, contentAlignment = Alignment.Center) {
      Icon(Icons.Rounded.Close, stringResource(MR.strings.sk_search_empty), tint = skRole(SkRole.FILE_TOOL), modifier = Modifier.size(20.dp))
    }
    Text(found.toString(), color = skRole(SkRole.FILTER_COUNT), fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Text(" / $total", color = skRole(SkRole.DIM_GOLD), fontSize = 16.sp)
    Spacer(Modifier.width(6.dp))
  }
}
