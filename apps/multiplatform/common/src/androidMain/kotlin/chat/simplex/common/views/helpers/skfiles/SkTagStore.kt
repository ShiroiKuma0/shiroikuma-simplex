// downstream (shiroikuma): ported from 白い熊 走査 (sk/SkTagStore.kt).
package chat.simplex.common.views.helpers.skfiles

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import chat.simplex.common.platform.androidAppContext
import java.io.File

/** The file dialog's own settings: order, hidden files, looks, the directories used last, the tag list. */
internal fun skFilePrefs() = androidAppContext.getSharedPreferences("sk_file_dialog", Context.MODE_PRIVATE)

/**
 * The tag list: an Org file that all of 白い熊's apps share ([SkTagList] reads it); its path is a setting of the UI page. This
 * app only reads it. Without it the search works, but other words do not find a tag.
 */
object SkTagStore {
  private const val PATH = "tag_list_path"
  var path by mutableStateOf(skFilePrefs().getString(PATH, "").orEmpty())
    private set

  private var kept: List<SkTag> = emptyList()
  private var keptOf = ""

  fun store(to: String) { path = to; skFilePrefs().edit().putString(PATH, to).apply() }

  /** The tags of the list, read again when the file has changed; empty without one. Not for the main thread. */
  @Synchronized
  fun tags(): List<SkTag> {
    val file = File(path.ifEmpty { return emptyList() })
    val state = "$path|${file.length()}|${file.lastModified()}"
    if (state != keptOf) { kept = runCatching { SkTagList.parse(file.readText()) }.getOrDefault(emptyList()); keptOf = state }
    return kept
  }
}
