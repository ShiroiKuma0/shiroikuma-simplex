package chat.simplex.common.views.chatlist

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import chat.simplex.common.SkPanes
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.platform.onRightClick
import chat.simplex.common.views.helpers.*

@Composable
actual fun ChatListNavLinkLayout(
  chatLinkPreview: @Composable () -> Unit,
  click: () -> Unit,
  dropdownMenuItems: (@Composable () -> Unit)?,
  showMenu: MutableState<Boolean>,
  disabled: Boolean,
  selectedChat: State<Boolean>,
  nextChatSelected: State<Boolean>,
) {
  var modifier = Modifier.fillMaxWidth()
  // downstream (shiroikuma): with two panes, the open chat's row is filled grey, as in Jami
  if (SkPanes.twoPane.value && selectedChat.value) {
    modifier = modifier.background(skRole(SkRole.LIST_SELECTED))
  }

  if (!disabled) modifier = modifier
    .combinedClickable(onClick = click, onLongClick = { showMenu.value = true })
    .onRightClick { showMenu.value = true }
  Box(modifier) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
      verticalAlignment = Alignment.Top
    ) {
      chatLinkPreview()
    }
    if (dropdownMenuItems != null) {
      DefaultDropdownMenu(showMenu, dropdownMenuItems = dropdownMenuItems)
    }
  }
  // downstream (shiroikuma): thin yellow dividing lines from the text on, none against the open
  // chat's grey fill — as in Jami (measured 2026-12-16)
  val nextToSelected = SkPanes.twoPane.value && (selectedChat.value || nextChatSelected.value)
  if (!nextToSelected) {
    Divider(Modifier.padding(start = 16.dp + 72.dp * fontSizeSqrtMultiplier, end = 8.dp), color = skRole(SkRole.LIST_DIVIDER), thickness = 1.dp)
  } else {
    Spacer(Modifier.height(1.dp))
  }
}
