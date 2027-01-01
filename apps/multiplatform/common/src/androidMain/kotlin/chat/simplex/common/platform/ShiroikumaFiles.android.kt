package chat.simplex.common.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import chat.simplex.common.views.helpers.generalGetString
import chat.simplex.common.views.helpers.skfiles.SkTagStore
import chat.simplex.common.views.helpers.skfiles.rememberSkOpen
import chat.simplex.res.*
import java.io.File

@Composable
actual fun skTagListPath(): String = SkTagStore.path

@Composable
actual fun rememberSkTagListChooser(): suspend () -> Unit {
  // only a real path will do: every app reads the same file. Without the access there is nothing to choose with.
  val open = rememberSkOpen(listOf("*/*"), what = generalGetString(MR.strings.sk_files_tag_list_what), system = { showToast(generalGetString(MR.strings.sk_files_tag_list_needs_access)) }) { picked ->
    picked.firstOrNull()?.let { SkTagStore.store(File(it).path) }
  }
  return remember(open) { open }
}

actual fun skTagListClear() = SkTagStore.store("")

@Composable
actual fun skFilesAccess(): Boolean? {
  if (!chat.simplex.common.views.helpers.skfiles.SkFiles.askable) return null
  var now by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(chat.simplex.common.views.helpers.skfiles.SkFiles.allowed) }
  val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
  androidx.compose.runtime.DisposableEffect(lifecycle) {
    val watch = androidx.lifecycle.LifecycleEventObserver { _, event -> if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) now = chat.simplex.common.views.helpers.skfiles.SkFiles.allowed }
    lifecycle.addObserver(watch)
    onDispose { lifecycle.removeObserver(watch) }
  }
  return now
}

actual fun skFilesAccessGrant() { chat.simplex.common.views.helpers.skfiles.SkFiles.openSettings(androidAppContext) }
