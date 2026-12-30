package chat.simplex.common.views.chatlist

import androidx.compose.runtime.*
import chat.simplex.common.model.*
import chat.simplex.common.model.ChatController.appPrefs
import chat.simplex.common.platform.chatModel
import chat.simplex.common.ui.sk.*
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.ModalManager
import chat.simplex.res.*
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.compose.stringResource

/*
 * downstream (shiroikuma): the chat list's filters in the filter look (ui/sk/SkFilterHead.kt),
 * in place of upstream's tag row and its round unread button (白い熊, 2026-12-16: “Go.”).
 *
 * Upstream lets one filter be on at a time (`chatModel.activeChatTagFilter`); the look combines
 * them, so the fork keeps its own set here and upstream's single filter stays unused:
 *  - the TYPE — contacts, groups, channels, businesses, notes: exclusive, the share bar;
 *  - SHOW ONLY — unread, favourites, groups with reports: each narrows further;
 *  - LISTS — 白い熊's own lists: a chat in any list that is on.
 * Different groups combine with AND. Held in memory like upstream's filter, cleared when the user
 * profile changes.
 */
object SkChatListFilter {
  val type = mutableStateOf<PresetTagKind?>(null)
  val unread = mutableStateOf(false)
  val favorites = mutableStateOf(false)
  val reports = mutableStateOf(false)
  val lists = mutableStateOf<Set<Long>>(emptySet())

  /** The lists that are on and still exist. */
  fun activeLists(): Set<Long> {
    val existing = chatModel.userTags.value.map { it.chatTagId }.toSet()
    return lists.value intersect existing
  }

  fun anythingOn(): Boolean = type.value != null || unread.value || favorites.value || reports.value || activeLists().isNotEmpty()

  fun clear() {
    type.value = null
    unread.value = false
    favorites.value = false
    reports.value = false
    lists.value = emptySet()
  }

  fun matches(chat: Chat): Boolean {
    val t = type.value
    if (t != null && !presetTagMatchesChat(t, chat.chatInfo, chat.chatStats)) return false
    if (unread.value && chat.unreadTag == UnreadTag.Read) return false
    if (favorites.value && chat.chatInfo.chatSettings?.favorite != true) return false
    if (reports.value && chat.chatStats.reportsCount <= 0) return false
    val l = activeLists()
    if (l.isNotEmpty() && (chat.chatInfo.chatTags ?: emptyList()).none { it in l }) return false
    return true
  }
}

/** The exclusive types of the share bar, in their order. */
val SK_CHAT_TYPES = listOf(PresetTagKind.CONTACTS, PresetTagKind.GROUPS, PresetTagKind.CHANNELS, PresetTagKind.BUSINESS, PresetTagKind.NOTES)

/** Chats the list can show at all: what the counts and the total are taken over. */
fun skCountableChats(chats: List<Chat>): List<Chat> =
  chats.filter { !it.chatInfo.chatDeleted && !it.chatInfo.contactCard && !(it.chatInfo is ChatInfo.Local && (it.chatInfo as ChatInfo.Local).noteFolder.chatDeleted) }

private fun typeIcon(t: PresetTagKind): ImageResource = when (t) {
  PresetTagKind.CONTACTS -> MR.images.ic_person
  PresetTagKind.GROUPS -> MR.images.ic_group
  PresetTagKind.CHANNELS -> MR.images.ic_bigtop_updates
  PresetTagKind.BUSINESS -> MR.images.ic_work
  PresetTagKind.NOTES -> MR.images.ic_folder_closed
  PresetTagKind.FAVORITES -> MR.images.ic_star
  PresetTagKind.GROUP_REPORTS -> MR.images.ic_flag
}

@Composable
private fun typeColor(t: PresetTagKind) = skRole(
  when (t) {
    PresetTagKind.CONTACTS -> SkRole.FILTER_CONTACTS
    PresetTagKind.GROUPS -> SkRole.FILTER_GROUPS
    PresetTagKind.CHANNELS -> SkRole.FILTER_CHANNELS
    PresetTagKind.BUSINESS -> SkRole.FILTER_BUSINESS
    PresetTagKind.NOTES -> SkRole.FILTER_NOTES
    PresetTagKind.FAVORITES -> SkRole.FILTER_FAVORITES
    PresetTagKind.GROUP_REPORTS -> SkRole.FILTER_REPORTS
  }
)

@Composable
private fun typeLabel(t: PresetTagKind) = stringResource(
  when (t) {
    PresetTagKind.CONTACTS -> MR.strings.chat_list_contacts
    PresetTagKind.GROUPS -> MR.strings.chat_list_groups
    PresetTagKind.CHANNELS -> MR.strings.chat_list_channels
    PresetTagKind.BUSINESS -> MR.strings.chat_list_businesses
    PresetTagKind.NOTES -> MR.strings.chat_list_notes
    PresetTagKind.FAVORITES -> MR.strings.chat_list_favorites
    PresetTagKind.GROUP_REPORTS -> MR.strings.chat_list_group_reports
  }
)

/** Everything the chat list's head shows, computed once per composition. */
class SkChatListHeadModel(
  val states: List<SkFilterState>,
  val groups: List<SkFilterGroup>,
  val tokens: List<SkFilterItem>,
  val total: Int,
)

@Composable
fun rememberSkChatListHeadModel(allChats: List<Chat>): SkChatListHeadModel {
  val f = SkChatListFilter
  val chosen = f.type.value
  val unread = f.unread.value
  val favorites = f.favorites.value
  val reports = f.reports.value
  val listsOn = f.lists.value
  val userTags = remember { chatModel.userTags }.value
  val base = skCountableChats(allChats)
  val byType = SK_CHAT_TYPES.associateWith { t -> base.count { presetTagMatchesChat(t, it.chatInfo, it.chatStats) } }
  val showNotes = remember { appPrefs.showPrivateNotes.state }.value
  // the total is what the list shows with nothing on; the notes count only while they are shown
  val total = base.count { showNotes || it.chatInfo !is ChatInfo.Local }
  val rhId = chatModel.remoteHostId()

  val states = SK_CHAT_TYPES.map { t -> SkFilterState(t.name, typeLabel(t), typeColor(t), typeIcon(t), byType[t] ?: 0) }

  val noteType = stringResource(MR.strings.sk_fl_note_type)
  val typeItems = listOf(
    SkFilterItem("all", stringResource(MR.strings.chat_list_all), skRole(SkRole.FILTER_ON), MR.images.ic_forum, total, on = chosen == null, fixed = true,
      note = stringResource(MR.strings.sk_fl_note_all)) { f.type.value = null }
  ) + SK_CHAT_TYPES.filter { (byType[it] ?: 0) > 0 || it == chosen }.map { t ->
    SkFilterItem(t.name, typeLabel(t), typeColor(t), typeIcon(t), byType[t] ?: 0, on = t == chosen, note = noteType) {
      f.type.value = if (f.type.value == t) null else t
    }
  }

  val reportsCount = base.count { it.chatStats.reportsCount > 0 }
  val showItems = listOfNotNull(
    SkFilterItem("unread", stringResource(MR.strings.sk_fl_unread), skRole(SkRole.FILTER_UNREAD), MR.images.ic_mark_chat_unread, base.count { it.unreadTag != UnreadTag.Read }, on = unread,
      note = stringResource(MR.strings.sk_fl_note_unread)) { f.unread.value = !f.unread.value },
    SkFilterItem("favorites", typeLabel(PresetTagKind.FAVORITES), typeColor(PresetTagKind.FAVORITES), MR.images.ic_star,
      base.count { it.chatInfo.chatSettings?.favorite == true }, on = favorites,
      note = stringResource(MR.strings.sk_fl_note_favorites)) { f.favorites.value = !f.favorites.value },
    if (reportsCount > 0 || reports) SkFilterItem("reports", typeLabel(PresetTagKind.GROUP_REPORTS), typeColor(PresetTagKind.GROUP_REPORTS), MR.images.ic_flag,
      reportsCount, on = reports, note = stringResource(MR.strings.sk_fl_note_reports)) { f.reports.value = !f.reports.value } else null,
  )

  val listColor = skRole(SkRole.FILTER_LIST)
  val noteList = stringResource(MR.strings.sk_fl_note_list)
  val listItems = userTags.map { tag ->
    val id = tag.chatTagId
    SkFilterItem(
      "list_$id", listOfNotNull(tag.chatTagEmoji, tag.chatTagText).joinToString(" "), listColor,
      if (tag.chatTagEmoji == null) MR.images.ic_label else null,
      base.count { (it.chatInfo.chatTags ?: emptyList()).contains(id) }, on = id in listsOn, note = noteList,
    ) { f.lists.value = if (id in f.lists.value) f.lists.value - id else f.lists.value + id }
  } + SkFilterItem(
    "edit_lists", stringResource(if (userTags.isEmpty()) MR.strings.chat_list_add_list else MR.strings.sk_fl_edit_lists), listColor,
    if (userTags.isEmpty()) MR.images.ic_add else MR.images.ic_edit, action = true, note = stringResource(MR.strings.sk_fl_note_edit_lists),
  ) {
    if (userTags.isEmpty()) {
      ModalManager.start.showModalCloseable { close -> TagListEditor(rhId = rhId, close = close) }
    } else {
      ModalManager.start.showModalCloseable { close -> TagListView(rhId = rhId, close = close, reorderMode = false) }
    }
  }

  val groups = listOf(
    SkFilterGroup("type", stringResource(MR.strings.sk_fl_g_type), skRole(SkRole.FILTER_GROUP_TYPE), MR.images.ic_forum, typeItems),
    SkFilterGroup("show", stringResource(MR.strings.sk_fl_g_show), skRole(SkRole.FILTER_GROUP_SHOW), MR.images.ic_filter_list, showItems),
    SkFilterGroup("lists", stringResource(MR.strings.sk_fl_g_lists), skRole(SkRole.FILTER_GROUP_LISTS), MR.images.ic_label, listItems),
  )
  // what is on, in the row: the chosen type first, then the switches, then the lists
  val tokens = typeItems.filter { it.on && !it.fixed } + showItems.filter { it.on } + listItems.filter { it.on && !it.action }
  return SkChatListHeadModel(states, groups, tokens, total)
}
