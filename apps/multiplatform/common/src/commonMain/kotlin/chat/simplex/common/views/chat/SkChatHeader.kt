package chat.simplex.common.views.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.simplex.common.model.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.chatModel
import chat.simplex.common.ui.sk.Icon
import chat.simplex.common.ui.sk.painterResource
import chat.simplex.common.ui.sk.skFilterFieldFrame
import chat.simplex.common.ui.theme.*
import chat.simplex.common.views.helpers.*
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.stringResource

// downstream (shiroikuma): the conversation's big header, towards the Jami standard (2026-12-16):
// a large picture, the name in large type, a status line, call and ⋮, and under it a framed search
// field that is always shown. It sits at the top of the main conversation whenever
// appPrefs.skChatHeaderTop is on, whatever upstream's “reachable chat toolbar” says.

private val SK_SEARCH_ROW = 52.dp

/** Upstream's “chat toolbar at the bottom”, off for the main conversation while the big header is on. */
@Composable
fun skChatBottomBarState(mainChat: Boolean): State<Boolean> {
  val bottom = remember { appPrefs.chatBottomBar.state }
  val top = remember { appPrefs.skChatHeaderTop.state }
  return remember(mainChat) { derivedStateOf { bottom.value && !(mainChat && top.value) } }
}

@Composable
fun skChatHeaderRowHeight(): Dp {
  val avatar = remember { appPrefs.skChatHeaderAvatar.state }.value
  return maxOf(avatar + 16f, 64f).dp * fontSizeSqrtMultiplier
}

/** The whole header below the status bar: the name row and the search row. */
@Composable
fun skChatHeaderHeight(): Dp = skChatHeaderRowHeight() + SK_SEARCH_ROW * fontSizeSqrtMultiplier

@Composable
fun SkChatHeader(
  chatInfo: ChatInfo,
  onBack: (() -> Unit)?,
  onTitleClick: (() -> Unit)?,
  showSearch: MutableState<Boolean>,
  searchPlaceholder: String?,
  onSearchValueChanged: (String) -> Unit,
  searchTrailingContent: @Composable (() -> Unit)?,
  buttons: @Composable RowScope.() -> Unit,
) {
  val avatar = remember { appPrefs.skChatHeaderAvatar.state }.value.dp * fontSizeSqrtMultiplier
  Column(Modifier.fillMaxWidth().background(MaterialTheme.colors.background).statusBarsPadding()) {
    Row(
      Modifier.fillMaxWidth().height(skChatHeaderRowHeight()).padding(horizontal = 2.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (onBack != null) NavigationButtonBack(onBack)
      Row(
        Modifier
          .weight(1f)
          .fillMaxHeight()
          .clip(RoundedCornerShape(14.dp))
          .clickable(enabled = onTitleClick != null) { onTitleClick?.invoke() }
          .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        ChatInfoImage(chatInfo, size = avatar, iconColor = MaterialTheme.colors.secondaryVariant.mixWith(MaterialTheme.colors.onBackground, 0.97f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            if ((chatInfo as? ChatInfo.Direct)?.contact?.verified == true) {
              Icon(painterResource(MR.images.ic_verified_user), null, Modifier.size(20.dp * fontSizeSqrtMultiplier).padding(end = 3.dp), tint = MaterialTheme.colors.secondary)
            }
            NameWithBadge(
              chatInfo.displayName, chatInfo.nameBadge, Modifier.weight(1f, fill = false),
              fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (chatInfo.incognito) {
              IncognitoImage(size = 22.dp * fontSizeSqrtMultiplier, Indigo, Modifier.padding(start = 6.dp))
            }
          }
          SkChatStatusLine(chatInfo)
        }
      }
      buttons()
    }
    SkChatSearchField(showSearch, searchPlaceholder ?: stringResource(MR.strings.sk_ch_search), onSearchValueChanged, searchTrailingContent)
  }
}

@Composable
private fun SkChatStatusLine(cInfo: ChatInfo) {
  val dim = MaterialTheme.colors.secondary
  val parts = mutableListOf<Pair<String, Color>>()
  if (cInfo.fullName.isNotEmpty() && cInfo.fullName != cInfo.displayName && cInfo.localAlias.isEmpty()) {
    parts += cInfo.fullName to MaterialTheme.colors.onBackground
  }
  when (cInfo) {
    is ChatInfo.Direct -> {
      val c = cInfo.contact
      val sub = chatModel.chatSubStatus.value
      parts += when {
        !c.ready || !c.active -> stringResource(MR.strings.sk_ch_waiting) to dim
        sub == null || sub == SubscriptionStatus.Active -> stringResource(MR.strings.sk_ch_connected) to SimplexGreen
        sub == SubscriptionStatus.Pending -> stringResource(MR.strings.sk_ch_connecting) to dim
        else -> stringResource(MR.strings.sk_ch_not_connected) to MaterialTheme.colors.error
      }
      if (c.ready) {
        parts += stringResource(if (c.activeConn?.connPQEnabled == true) MR.strings.sk_ch_pq else MR.strings.sk_ch_e2e) to dim
      }
    }
    is ChatInfo.Group -> {
      val g = cInfo.groupInfo
      val n = if (g.useRelays) g.groupSummary.publicMemberCount?.takeIf { it > 0 }?.let { subscriberCountStr(it) }
        else g.groupSummary.currentMembers.takeIf { it > 0 }?.let { String.format(stringResource(MR.strings.sk_ch_members), it) }
      if (n != null) parts += n to dim
    }
    else -> {}
  }
  if (parts.isEmpty()) return
  Text(
    buildAnnotatedString {
      parts.forEachIndexed { i, (t, c) ->
        if (i > 0) withStyle(SpanStyle(color = dim)) { append(" · ") }
        withStyle(SpanStyle(color = c)) { append(t) }
      }
    },
    fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
  )
}

@Composable
private fun SkChatSearchField(
  showSearch: MutableState<Boolean>,
  placeholder: String,
  onSearchValueChanged: (String) -> Unit,
  trailingContent: @Composable (() -> Unit)?,
) {
  val text = rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
  // the conversation clears its search by itself (back, a tapped result, another chat): follow it
  LaunchedEffect(showSearch.value) {
    if (!showSearch.value && text.value.text.isNotEmpty()) text.value = TextFieldValue("")
  }
  Row(
    Modifier.fillMaxWidth().height(SK_SEARCH_ROW * fontSizeSqrtMultiplier).skFilterFieldFrame(),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      painterResource(MR.images.ic_search), null,
      Modifier.padding(start = DEFAULT_PADDING, end = DEFAULT_PADDING_HALF).size(20.dp * fontSizeSqrtMultiplier),
      tint = MaterialTheme.colors.secondary
    )
    SearchTextField(
      Modifier.weight(1f).onFocusChanged {
        if (it.hasFocus && !showSearch.value) showSearch.value = true
        else if (!it.hasFocus && showSearch.value && text.value.text.isEmpty()) showSearch.value = false
      },
      alwaysVisible = true,
      searchText = text,
      placeholder = placeholder,
      trailingContent = trailingContent,
      reducedCloseButtonPadding = 0.dp,
    ) { v ->
      if (!showSearch.value) showSearch.value = true
      onSearchValueChanged(v)
    }
  }
}
