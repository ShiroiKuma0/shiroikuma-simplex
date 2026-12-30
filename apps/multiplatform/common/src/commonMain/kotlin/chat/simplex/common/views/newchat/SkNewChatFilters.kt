package chat.simplex.common.views.newchat

import androidx.compose.runtime.*
import chat.simplex.common.model.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.ui.sk.*
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.res.*
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.compose.stringResource

/*
 * downstream (shiroikuma): the new chat sheet's contact list in the filter look (ui/sk/SkFilterHead.kt),
 * in place of upstream's round favourites button (白い熊, 2026-12-16: “Go.”).
 *
 *  - the KIND of contact (upstream's ContactType: contacts, requests, to accept, cards, and the
 *    archived ones while a search is typed): exclusive, the share bar;
 *  - SHOW ONLY: favourites (upstream's `showUnreadAndFavorites`, which shows favourites only and
 *    is remembered as before) and unread (the fork's, in memory).
 */
object SkNewChatFilter {
  val kind = mutableStateOf<ContactType?>(null)
  val unread = mutableStateOf(false)

  fun anythingOn(): Boolean = kind.value != null || unread.value || appPrefs.showUnreadAndFavorites.get()

  fun clear() {
    kind.value = null
    unread.value = false
    appPrefs.showUnreadAndFavorites.set(false)
  }

  /** The fork's part of the match; favourites and the search stay upstream's (filterChat). */
  fun matches(chat: Chat): Boolean {
    val k = kind.value
    if (k != null && chatContactType(chat) != k) return false
    if (unread.value && chat.unreadTag == UnreadTag.Read) return false
    return true
  }
}

/** The kinds of the share bar, in their order. */
val SK_CONTACT_KINDS = listOf(ContactType.RECENT, ContactType.REQUEST, ContactType.CONTACT_WITH_REQUEST, ContactType.CARD, ContactType.CHAT_DELETED)

private fun kindIcon(k: ContactType): ImageResource = when (k) {
  ContactType.RECENT -> MR.images.ic_person
  ContactType.REQUEST -> MR.images.ic_person_add
  ContactType.CONTACT_WITH_REQUEST -> MR.images.ic_check_circle
  ContactType.CARD -> MR.images.ic_mail
  ContactType.CHAT_DELETED, ContactType.UNLISTED -> MR.images.ic_inventory_2
}

@Composable
private fun kindColor(k: ContactType) = skRole(
  when (k) {
    ContactType.RECENT -> SkRole.FILTER_CONTACTS
    ContactType.REQUEST -> SkRole.FILTER_REQUESTS
    ContactType.CONTACT_WITH_REQUEST -> SkRole.FILTER_TO_ACCEPT
    ContactType.CARD -> SkRole.FILTER_CARDS
    ContactType.CHAT_DELETED, ContactType.UNLISTED -> SkRole.FILTER_ARCHIVED
  }
)

@Composable
private fun kindLabel(k: ContactType) = stringResource(
  when (k) {
    ContactType.RECENT -> MR.strings.chat_list_contacts
    ContactType.REQUEST -> MR.strings.sk_fl_nc_requests
    ContactType.CONTACT_WITH_REQUEST -> MR.strings.sk_fl_nc_to_accept
    ContactType.CARD -> MR.strings.sk_fl_nc_cards
    ContactType.CHAT_DELETED, ContactType.UNLISTED -> MR.strings.sk_fl_nc_archived
  }
)

class SkNewChatHeadModel(
  val states: List<SkFilterState>,
  val groups: List<SkFilterGroup>,
  val tokens: List<SkFilterItem>,
  val total: Int,
)

/** [allChats]: the contacts the sheet can show now (upstream's contactTypes already applied). */
@Composable
fun rememberSkNewChatHeadModel(allChats: List<Chat>): SkNewChatHeadModel {
  val f = SkNewChatFilter
  val chosen = f.kind.value
  val unread = f.unread.value
  val favorites = remember { appPrefs.showUnreadAndFavorites.state }.value
  val byKind = SK_CONTACT_KINDS.associateWith { k -> allChats.count { chatContactType(it) == k } }
  val total = allChats.size

  val states = SK_CONTACT_KINDS.map { k -> SkFilterState(k.name, kindLabel(k), kindColor(k), kindIcon(k), byKind[k] ?: 0) }
  val noteKind = stringResource(MR.strings.sk_fl_note_nc_kind)
  val kindItems = listOf(
    SkFilterItem("all", stringResource(MR.strings.chat_list_all), skRole(SkRole.FILTER_ON), MR.images.ic_person, total, on = chosen == null, fixed = true,
      note = stringResource(MR.strings.sk_fl_note_nc_all)) { f.kind.value = null }
  ) + SK_CONTACT_KINDS.filter { (byKind[it] ?: 0) > 0 || it == chosen }.map { k ->
    SkFilterItem(k.name, kindLabel(k), kindColor(k), kindIcon(k), byKind[k] ?: 0, on = k == chosen, note = noteKind) {
      f.kind.value = if (f.kind.value == k) null else k
    }
  }
  val showItems = listOf(
    SkFilterItem("unread", stringResource(MR.strings.sk_fl_unread), skRole(SkRole.FILTER_UNREAD), MR.images.ic_mark_chat_unread, allChats.count { it.unreadTag != UnreadTag.Read }, on = unread,
      note = stringResource(MR.strings.sk_fl_note_unread)) { f.unread.value = !f.unread.value },
    SkFilterItem("favorites", stringResource(MR.strings.chat_list_favorites), skRole(SkRole.FILTER_FAVORITES), MR.images.ic_star,
      allChats.count { it.chatInfo.chatSettings?.favorite == true }, on = favorites,
      note = stringResource(MR.strings.sk_fl_note_favorites)) { appPrefs.showUnreadAndFavorites.set(!appPrefs.showUnreadAndFavorites.get()) },
  )
  val groups = listOf(
    SkFilterGroup("kind", stringResource(MR.strings.sk_fl_g_kind), skRole(SkRole.FILTER_GROUP_TYPE), MR.images.ic_person, kindItems),
    SkFilterGroup("show", stringResource(MR.strings.sk_fl_g_show), skRole(SkRole.FILTER_GROUP_SHOW), MR.images.ic_filter_list, showItems),
  )
  val tokens = kindItems.filter { it.on && !it.fixed } + showItems.filter { it.on }
  return SkNewChatHeadModel(states, groups, tokens, total)
}
