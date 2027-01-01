// downstream (shiroikuma): the pieces of 白い熊 走査's own kit that its file dialog uses, made of this app's pills and roles.
package chat.simplex.common.views.helpers.skfiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.ProvideTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole

internal fun skPillShape(): Shape = RoundedCornerShape(50)

/** The frame of a pill: thick for the one in use, thin for the others. */
internal fun Modifier.skPillFrame(chosen: Boolean, color: Color, shape: Shape): Modifier = border(if (chosen) 3.dp else 1.25.dp, color, shape)

/** A pill of the dialog with its icon: the main one thick and bold, never filled. */
@Composable
internal fun SkPill(
  label: String, icon: ImageVector? = null, iconTint: Color = Color.Unspecified, textSize: TextUnit = 16.sp,
  main: Boolean = false, destructive: Boolean = false, enabled: Boolean = true, opens: Boolean = false,
  modifier: Modifier = Modifier, picture: androidx.compose.ui.graphics.ImageBitmap? = null, onClick: () -> Unit,
) {
  chat.simplex.common.ui.sk.SkPill(onClick, modifier, main = main, destructive = destructive, enabled = enabled, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
    // a picture of its own stands in the place of the icon
    if (picture != null) {
      androidx.compose.foundation.Image(picture, null, Modifier.size(20.dp))
      Spacer(Modifier.width(8.dp))
    } else if (icon != null) {
      val tint = if (iconTint == Color.Unspecified) LocalTextStyle.current.color else iconTint
      Icon(icon, null, Modifier.size(20.dp), tint = if (enabled) tint else tint.copy(alpha = 0.38f))
      Spacer(Modifier.width(8.dp))
    }
    Text(label, fontSize = textSize, maxLines = 1)
    if (opens) { Spacer(Modifier.width(8.dp)); Text("›", fontSize = textSize, fontWeight = FontWeight.Bold) }
  }
}

/** A small dialog over the file dialog, in the house look: its icon in a ring, the title, what it says, the pills at the right. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkDialog(
  onDismiss: () -> Unit, title: String, icon: ImageVector, iconTint: Color, warns: Boolean = false, wide: Boolean = false,
  pinned: (@Composable ColumnScope.() -> Unit)? = null, scrolls: Boolean = true,
  buttons: @Composable RowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    val shape = RoundedCornerShape(24.dp)
    Column(
      Modifier.padding(16.dp).widthIn(max = if (wide) 640.dp else 480.dp).fillMaxWidth().clip(shape).background(skRole(SkRole.DIALOG_GROUND))
        .border(3.dp, skRole(if (warns) SkRole.DELETE else SkRole.DIALOG_FRAME), shape).padding(20.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).border(2.5.dp, iconTint, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(24.dp), tint = iconTint) }
        Spacer(Modifier.width(14.dp))
        Text(title, color = skRole(SkRole.DIALOG_TITLE), fontSize = 20.sp, fontWeight = FontWeight.Bold)
      }
      // what is pinned stays under the title; what does not fit below it scrolls, or scrolls by itself
      if (pinned != null) Column(Modifier.padding(top = 14.dp)) { pinned() }
      Column(Modifier.padding(top = if (pinned != null) 0.dp else 14.dp).weight(1f, fill = false).then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
        ProvideTextStyle(TextStyle(color = skRole(SkRole.DIALOG_TEXT), fontSize = 16.sp)) { content() }
      }
      FlowRow(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        buttons()
      }
    }
  }
}

/** A field of a small dialog: a box with 14 dp corners, its frame heavier while it is written in. */
@Composable
internal fun SkTextField(value: String, onChange: (String) -> Unit, singleLine: Boolean = true, hint: String = "") {
  var focused by remember { mutableStateOf(false) }
  val shape = RoundedCornerShape(14.dp)
  BasicTextField(
    value, onChange, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }, singleLine = singleLine,
    textStyle = TextStyle(color = skRole(SkRole.DIALOG_TEXT), fontSize = 17.sp), cursorBrush = SolidColor(skRole(SkRole.HEADING)),
    decorationBox = { field ->
      Box(Modifier.border(if (focused) 2.dp else 1.25.dp, skRole(SkRole.BUTTON_FRAME), shape).padding(horizontal = 12.dp, vertical = 11.dp)) {
        if (value.isEmpty() && hint.isNotEmpty()) Text(hint, color = skRole(SkRole.DIM_GOLD), fontSize = 17.sp, maxLines = 1)
        field()
      }
    },
  )
}
