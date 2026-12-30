package chat.simplex.common.views.chat.item

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import chat.simplex.common.model.*
import chat.simplex.common.views.chat.group.MemberProfileImage
import chat.simplex.common.views.helpers.ProfileImage
import chat.simplex.common.views.helpers.SkGlyphAvatar
import chat.simplex.common.views.helpers.SkRoundProfileImage
import chat.simplex.common.views.helpers.SkLocalAvatars
import chat.simplex.common.views.helpers.fontSizeSqrtMultiplier

// downstream (shiroikuma, 白い熊 2026-12-14): every message carries its sender's avatar on its outer
// side border — a contact's or a member's on the left border, one's own on the right — the same
// rule as in 白い熊 GNU Jami (conversation: "Whose message it is, at a glance"). Outlined bubbles on
// the left and on the right are otherwise hard to tell apart.

val SK_BORDER_AVATAR_SIZE: Dp = 32.dp
private val SK_BORDER_AVATAR_TOP_GAP: Dp = 4.dp
private val SK_BORDER_AVATAR_SIDE_GAP: Dp = 4.dp

/** What a framed bubble adds to its side insets to keep its text clear of the border avatar. */
data class SkAvatarInset(val start: Dp = 0.dp, val end: Dp = 0.dp)

val LocalSkAvatarInset = compositionLocalOf { SkAvatarInset() }

@Composable
fun skBorderAvatarSize(): Dp = SK_BORDER_AVATAR_SIZE * fontSizeSqrtMultiplier

/** The inset a framed bubble of this direction needs: the avatar's inner half plus 2 dp, less the bubble's own. */
@Composable
fun skAvatarInset(sent: Boolean): SkAvatarInset {
  val extra = (skBorderAvatarSize() / 2 + 2.dp - BUBBLE_SIDE_INSET).coerceAtLeast(0.dp)
  return if (sent) SkAvatarInset(end = extra) else SkAvatarInset(start = extra)
}

/** Messages that have a sender worth showing: not events, not notes to self, not channel posts. */
fun skBorderAvatarEligible(cInfo: ChatInfo, ci: ChatItem): Boolean {
  if (cInfo is ChatInfo.Local) return false
  val dirOk = when (ci.chatDir) {
    is CIDirection.DirectSnd, is CIDirection.DirectRcv, is CIDirection.GroupSnd, is CIDirection.GroupRcv -> true
    else -> false
  }
  if (!dirOk) return false
  return when (ci.content) {
    is CIContent.SndMsgContent, is CIContent.RcvMsgContent,
    is CIContent.SndCall, is CIContent.RcvCall,
    is CIContent.SndDeleted, is CIContent.RcvDeleted,
    is CIContent.SndModerated, is CIContent.RcvModerated, is CIContent.RcvBlocked,
    is CIContent.SndGroupInvitation, is CIContent.RcvGroupInvitation -> true
    else -> false
  }
}

/** True when the item is drawn by FramedItemView: the avatar then stands on the frame itself. */
fun skBorderAvatarFramed(ci: ChatItem, markedDeleted: Boolean): Boolean {
  if (markedDeleted) return false
  if (ci.content !is CIContent.SndMsgContent && ci.content !is CIContent.RcvMsgContent) return false
  if (ci.hasQuoteOrHeader(ChatLayoutMode.Classic)) return true  // the avatar is never drawn in the terminal layout
  val mc = ci.content.msgContent
  return !(mc is MsgContent.MCText && isShortEmoji(ci.content.text)) &&
      !(mc is MsgContent.MCVoice && ci.content.text.isEmpty())
}

/** The sender's picture: the member's in a group, the contact's in a direct chat, one's own when sent. */
@Composable
fun SkSenderAvatar(cInfo: ChatInfo, ci: ChatItem, size: Dp, showMemberInfo: (GroupInfo, GroupMember) -> Unit) {
  val back = MaterialTheme.colors.background
  // An opaque disc first, so that the frame does not show through a transparent picture.
  // Round whatever shape the app gives profile pictures: the avatar stands on a border line.
  Box(Modifier.size(size).clip(CircleShape).background(back, CircleShape)) {
    val dir = ci.chatDir
    // One's own picture from the UI page, kept on this device, wins over the profile's — also in incognito chats.
    val own = remember { ChatController.appPrefs.skOwnAvatar.state }.value
    when {
      dir is CIDirection.GroupRcv && cInfo is ChatInfo.Group -> {
        SkMemberRound(size, dir.groupMember, back)
        Box(Modifier.size(size).clip(CircleShape).clickable { showMemberInfo(cInfo.groupInfo, dir.groupMember) })
      }
      dir.sent && own != null -> SkRoundProfileImage(size, own)
      dir.sent && cInfo is ChatInfo.Group -> SkMemberRound(size, cInfo.groupInfo.membership, back)
      dir.sent -> SkRoundProfileImage(size, if (cInfo.incognito) null else ChatModel.currentUser.value?.image) { ProfileImage(size, null, backgroundColor = back) }
      cInfo is ChatInfo.Direct -> {
        val local = SkLocalAvatars.get(SkLocalAvatars.contactKey(cInfo.contact.contactId))
        if (local != null) SkGlyphAvatar(size, local)
        else SkRoundProfileImage(size, cInfo.contact.image) { ProfileImage(size, null, cInfo.contact.chatIconName, backgroundColor = back) }
      }
      else -> ProfileImage(size, null, backgroundColor = back)
    }
  }
}

/** A member's picture as a true circle; a blocked member, a character avatar and the placeholder keep the usual drawing. */
@Composable
private fun SkMemberRound(size: Dp, member: GroupMember, back: androidx.compose.ui.graphics.Color) {
  val plain = member.image != null && !member.blocked && SkLocalAvatars.get(SkLocalAvatars.memberKey(member.groupMemberId)) == null
  if (plain) SkRoundProfileImage(size, member.image)
  else MemberProfileImage(size, member, backgroundColor = back)
}

/**
 * Lays [content] (the bubble) out with [avatar] on its outer side.
 * [framed]: the avatar is centred on the bubble's side border ([tail] is the width of a rendered
 * tail, which moves that border inwards); otherwise it stands beside the message, clear of it.
 * It stands a quarter of the way from the top position to the middle of the message, and exactly
 * in the middle of a message lower than itself.
 */
@Composable
fun SkBorderAvatar(sent: Boolean, framed: Boolean, tail: Dp, avatar: @Composable () -> Unit, content: @Composable () -> Unit) {
  val size = skBorderAvatarSize()
  Layout(content = {
    Box { content() }
    Box(Modifier.size(size)) { avatar() }
  }) { measurables, constraints ->
    val s = size.roundToPx()
    val half = s / 2
    val tailPx = tail.roundToPx()
    val topGap = SK_BORDER_AVATAR_TOP_GAP.roundToPx()
    // How far the bubble is moved in from the outer edge of this layout.
    val out = if (framed) half else s + SK_BORDER_AVATAR_SIDE_GAP.roundToPx()
    val bubbleConstraints = if (constraints.hasBoundedWidth)
      constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - out).coerceAtLeast(0))
    else constraints.copy(minWidth = 0)
    val bubble = measurables[0].measure(bubbleConstraints)
    val pic = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = bubble.width + out
    val height = maxOf(bubble.height, s)
    val bubbleY = (height - bubble.height) / 2
    val toMiddle = bubble.height / 2f - topGap - half
    val picY = if (toMiddle <= 0f) (height - s) / 2 else bubbleY + topGap + (0.25f * toMiddle).toInt()
    val shift = if (framed) tailPx else 0
    layout(width, height) {
      if (sent) {
        bubble.place(0, bubbleY)
        pic.place(width - s - shift, picY)
      } else {
        bubble.place(out, bubbleY)
        pic.place(shift, picY)
      }
    }
  }
}

/** [SkBorderAvatar] where the item has a sender to show ([show]); the plain bubble otherwise. */
@Composable
fun SkBubbleWithAvatar(
  show: Boolean, cInfo: ChatInfo, ci: ChatItem, framed: Boolean, tail: Dp,
  showMemberInfo: (GroupInfo, GroupMember) -> Unit, content: @Composable () -> Unit
) {
  if (!show) {
    content()
    return
  }
  val sent = ci.chatDir.sent
  val size = skBorderAvatarSize()
  SkBorderAvatar(sent, framed, tail, avatar = { SkSenderAvatar(cInfo, ci, size, showMemberInfo) }) {
    CompositionLocalProvider(LocalSkAvatarInset provides (if (framed) skAvatarInset(sent) else SkAvatarInset())) {
      content()
    }
  }
}
