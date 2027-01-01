// downstream (shiroikuma): the ways SimpleX asks for a place on the disk, after 白い熊 走査's sk/SkFileChoice.kt.
package chat.simplex.common.views.helpers.skfiles

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import chat.simplex.common.ui.theme.SkRole
import chat.simplex.common.ui.theme.skRole
import chat.simplex.common.views.helpers.generalGetString
import chat.simplex.res.*
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

// Every save, open and choice of a directory goes through here (白い熊, 2026-12-31; the theme's “File dialog”): the app's own
// dialog ([SkFileDialog]) where the app may see all files, Android's picker where that is refused. The dialog is drawn by one
// host at the root of the app ([SkFileHost]), so that a sheet that closes under it cannot take it away.

/** The kinds of file asked for, read from the MIME types upstream hands to Android's picker. */
class SkOpenKind(val label: String, val pictures: Boolean, private val mimes: List<String>) {
  fun accepts(name: String): Boolean {
    val mime = SkFiles.mime(name)
    return mimes.any { p -> if (p.endsWith("/*")) mime.startsWith(p.dropLast(1)) else mime == p }
  }

  companion object {
    /** Null where any file will do. */
    fun of(mimes: List<String>): SkOpenKind? {
      val m = mimes.map { it.trim() }.filter { it.isNotEmpty() }
      if (m.isEmpty() || "*/*" in m) return null
      val images = m.all { it.startsWith("image/") }; val videos = m.all { it.startsWith("video/") }
      val media = m.all { it.startsWith("image/") || it.startsWith("video/") }
      val label = when {
        images -> generalGetString(MR.strings.sk_files_kind_pictures)
        videos -> generalGetString(MR.strings.sk_files_kind_videos)
        media -> generalGetString(MR.strings.sk_files_kind_media)
        m == listOf("application/zip") -> generalGetString(MR.strings.sk_files_kind_zip)
        else -> m.joinToString(", ")
      }
      return SkOpenKind(label, media, m)
    }
  }
}

/** One question to the disk: what the dialog shows, what Android's picker does instead, and where the answer goes. */
internal class SkAsk(
  val mode: SkFileMode, val start: File?, val what: String = "", val kind: SkOpenKind? = null, val name: String = "", val several: Boolean = false,
  val system: () -> Unit, val cancelled: () -> Unit = {}, val picked: (File, List<String>) -> Unit,
)

/** What the host shows: the dialog, or first the question whether the app may see all files. */
object SkFileRequests {
  internal var open by mutableStateOf<SkAsk?>(null)
  internal var asking by mutableStateOf<SkAsk?>(null)

  /** The question asked by itself at a start by hand (the theme's "All files access is requested at the start"). */
  internal var atStart by mutableStateOf(false)

  /** Set by the activity when it was started by hand, from the launcher; the check runs once for that start. */
  var startedByHand = false

  /** "Not now" holds until the next start: there is no "do not ask again". */
  internal var refused = false

  /** Shows the dialog, asks for the access first, or hands the question to Android's picker. */
  internal suspend fun ask(a: SkAsk) = withContext(Dispatchers.Main) {
    when {
      SkFiles.allowed -> open = a
      !SkFiles.askable || refused -> a.system()
      else -> asking = a
    }
  }
}

/** The one place the file dialog is drawn: at the root of the app, over everything. */
@Composable
fun SkFileHost() {
  val context = LocalContext.current
  // once per start by hand: when the first screen is free of every other question, ask for the access if it is missing
  LaunchedEffect(Unit) {
    if (!SkFileRequests.startedByHand) return@LaunchedEffect
    SkFileRequests.startedByHand = false
    while (!freeToAsk(context)) delay(500)
    if (!SkFiles.allowed && SkFiles.askable && !SkFileRequests.refused && SkFileRequests.asking == null) SkFileRequests.atStart = true
  }
  val back = rememberAccessPage { given ->
    if (SkFileRequests.atStart) { SkFileRequests.atStart = false; if (!given) SkFileRequests.refused = true; return@rememberAccessPage }
    val a = SkFileRequests.asking ?: return@rememberAccessPage
    SkFileRequests.asking = null
    if (given) SkFileRequests.open = a else { SkFileRequests.refused = true; a.system() }
  }
  if (SkFileRequests.atStart) {
    fun later() { SkFileRequests.atStart = false; SkFileRequests.refused = true }
    SkDialog(
      onDismiss = { later() }, wide = true,
      title = stringResource(MR.strings.sk_files_access), icon = Icons.Rounded.Folder, iconTint = skRole(SkRole.FILE_DIRECTORY),
      buttons = {
        SkPill(stringResource(MR.strings.sk_files_access_no)) { later() }
        SkPill(stringResource(MR.strings.sk_files_access_yes), main = true, opens = true) { if (!back(context)) later() }
      },
    ) { Text(stringResource(MR.strings.sk_files_access_why)) }
  }
  SkFileRequests.asking?.let { a ->
    fun refuse() { SkFileRequests.asking = null; SkFileRequests.refused = true; a.system() }
    SkDialog(
      onDismiss = { SkFileRequests.asking = null; a.cancelled() }, wide = true,
      title = stringResource(MR.strings.sk_files_access), icon = Icons.Rounded.Folder, iconTint = skRole(SkRole.FILE_DIRECTORY),
      buttons = {
        SkPill(stringResource(MR.strings.sk_files_access_no)) { refuse() }
        SkPill(stringResource(MR.strings.sk_files_access_yes), main = true, opens = true) { if (!back(context)) refuse() }
      },
    ) { Text(stringResource(MR.strings.sk_files_access_why)) }
  }
  SkFileRequests.open?.let { a ->
    Box {
      SkFileDialog(a.mode, a.start, what = a.what, kind = a.kind, name = a.name, several = a.several, onDismiss = { SkFileRequests.open = null; a.cancelled() }) { dir, names, _ ->
        SkFileRequests.open = null
        a.picked(dir, names)
      }
    }
  }
}

/**
 * Whether the access may be asked for now: the app in front, past its first-run pages and its lock, with no alert, call or
 * share open, and not over the lock screen.
 */
private fun freeToAsk(context: Context): Boolean {
  val m = chat.simplex.common.platform.chatModel
  val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<androidx.activity.ComponentActivity>().firstOrNull() ?: return false
  val prefs = m.controller.appPrefs
  return activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
    prefs.onboardingStage.get() == chat.simplex.common.views.onboarding.OnboardingStage.OnboardingComplete &&
    (!prefs.performLA.get() || chat.simplex.common.AppLock.userAuthorized.value == true) &&
    !chat.simplex.common.views.helpers.AlertManager.shared.hasAlertsShown() &&
    m.activeCall.value == null && m.activeCallInvitation.value == null && m.sharedContent.value == null &&
    (context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager)?.isKeyguardLocked != true
}

/**
 * Opens the system's page of the access and tells, once the app is in front again, whether it was given. The page's own
 * answer is not waited for: it says nothing, and may come before the page is even seen.
 */
@Composable
internal fun rememberAccessPage(onBack: (Boolean) -> Unit): (Context) -> Boolean {
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  val tell by rememberUpdatedState(onBack)
  val away = remember { booleanArrayOf(false, false) } // the page was asked for; the app has left the front since
  DisposableEffect(lifecycle) {
    val watch = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE && away[0]) away[1] = true
      if (event == Lifecycle.Event.ON_RESUME && away[0] && away[1]) { away.fill(false); tell(SkFiles.allowed) }
    }
    lifecycle.addObserver(watch)
    onDispose { lifecycle.removeObserver(watch) }
  }
  return { context -> away[0] = true; away[1] = false; SkFiles.openSettings(context).also { if (!it) away.fill(false) } }
}

/** A file to open — one, or several — of the [mimes]; [system] is Android's picker for the same. Hands over file:// addresses. */
@Composable
fun rememberSkOpen(mimes: List<String>, several: Boolean = false, what: String = "", system: () -> Unit, onCancel: () -> Unit = {}, onPicked: (List<URI>) -> Unit): suspend () -> Unit {
  val sys by rememberUpdatedState(system); val done by rememberUpdatedState(onPicked); val cancel by rememberUpdatedState(onCancel)
  return remember(mimes, several, what) {
    suspend {
      SkFileRequests.ask(SkAsk(SkFileMode.OPEN, null, what = what, kind = SkOpenKind.of(mimes), several = several, system = { sys() }, cancelled = { cancel() }) { dir, names ->
        done(names.map { File(dir, it).toURI() })
      })
    }
  }
}

/** A file to save, under the name [name] suggested; hands over its file:// address. */
@Composable
fun rememberSkSave(what: String = "", system: (String) -> Unit, onCancel: () -> Unit = {}, onPicked: (URI) -> Unit): suspend (String) -> Unit {
  val sys by rememberUpdatedState(system); val done by rememberUpdatedState(onPicked); val cancel by rememberUpdatedState(onCancel)
  return remember(what) {
    val ask: suspend (String) -> Unit = { name: String ->
      SkFileRequests.ask(SkAsk(SkFileMode.SAVE, null, what = what, name = name, system = { sys(name) }, cancelled = { cancel() }) { dir, names ->
        done(File(dir, names.first()).toURI())
      })
    }
    ask
  }
}

/** A directory, from [start] on (an address in either form); hands over its file:// address. */
@Composable
fun rememberSkDirectory(what: String = "", system: (String?) -> Unit, onCancel: () -> Unit = {}, onPicked: (String) -> Unit): suspend (String?) -> Unit {
  val sys by rememberUpdatedState(system); val done by rememberUpdatedState(onPicked); val cancel by rememberUpdatedState(onCancel)
  return remember(what) {
    val ask: suspend (String?) -> Unit = { start: String? ->
      SkFileRequests.ask(SkAsk(SkFileMode.DIRECTORY, SkFiles.directory(start), what = what, system = { sys(start) }, cancelled = { cancel() }) { dir, _ ->
        done(dir.toURI().toString())
      })
    }
    ask
  }
}
