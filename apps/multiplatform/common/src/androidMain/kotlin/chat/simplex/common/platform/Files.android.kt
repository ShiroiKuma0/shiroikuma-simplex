package chat.simplex.common.platform

import android.app.Application
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import chat.simplex.common.views.helpers.skfiles.SkAsk
import chat.simplex.common.views.helpers.skfiles.SkFileMode
import chat.simplex.common.views.helpers.skfiles.SkFileRequests
import chat.simplex.common.views.helpers.skfiles.SkOpenKind
import chat.simplex.common.helpers.toURI
import chat.simplex.common.helpers.toUri
import java.io.*
import java.net.URI

actual val dataDir: File = androidAppContext.dataDir
actual val tmpDir: File = androidAppContext.getDir("temp", Application.MODE_PRIVATE)
actual val filesDir: File = File(dataDir.absolutePath + File.separator + "files")
actual val appFilesDir: File = File(filesDir.absolutePath + File.separator + "app_files")
actual val wallpapersDir: File = File(filesDir.absolutePath + File.separator + "assets" + File.separator + "wallpapers").also { it.mkdirs() }
actual val coreTmpDir: File = File(filesDir.absolutePath + File.separator + "temp_files")
actual val dbAbsolutePrefixPath: String = dataDir.absolutePath + File.separator + "files"
actual val preferencesDir = File(dataDir.absolutePath + File.separator + "shared_prefs")
actual val preferencesTmpDir = File(tmpDir, "prefs_tmp")
  .also { it.deleteRecursively() }

actual val chatDatabaseFileName: String = "files_chat.db"
actual val agentDatabaseFileName: String = "files_agent.db"

actual val databaseExportDir: File = androidAppContext.cacheDir

actual val remoteHostsDir: File = File(tmpDir.absolutePath + File.separator + "remote_hosts")

actual fun desktopOpenDatabaseDir() {}

actual fun desktopOpenDir(dir: File) {}

// downstream (shiroikuma): every open and save goes through the house file dialog where the app may see all files
// (views/helpers/skfiles), Android's picker otherwise; the dialog hands over file:// addresses.
@Composable
actual fun rememberFileChooserLauncher(getContent: Boolean, rememberedValue: Any?, onResult: (URI?) -> Unit): FileChooserLauncher {
  val result = rememberUpdatedState(onResult)
  val launcher = rememberLauncherForActivityResult(
    contract = if (getContent) ActivityResultContracts.GetContent() else ActivityResultContracts.CreateDocument(),
    onResult = { result.value(it?.toURI()) }
  )
  return FileChooserLauncher(launcher, getContent, result)
}

@Composable
actual fun rememberFileChooserMultipleLauncher(onResult: (List<URI>) -> Unit): FileChooserMultipleLauncher {
  val result = rememberUpdatedState(onResult)
  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetMultipleContents(),
    onResult = { result.value(it.map { it.toURI() }) }
  )
  return FileChooserMultipleLauncher(launcher, result)
}

actual class FileChooserLauncher actual constructor() {
  private lateinit var launcher: ManagedActivityResultLauncher<String, Uri?>
  private var getContent = true
  private var result: State<(URI?) -> Unit>? = null

  constructor(launcher: ManagedActivityResultLauncher<String, Uri?>, getContent: Boolean, result: State<(URI?) -> Unit>): this() {
    this.launcher = launcher
    this.getContent = getContent
    this.result = result
  }

  actual suspend fun launch(input: String) {
    val done = result ?: return launcher.launch(input)
    SkFileRequests.ask(
      if (getContent) SkAsk(SkFileMode.OPEN, null, kind = SkOpenKind.of(input.split(";")), system = { launcher.launch(input) }, cancelled = { done.value(null) }) { dir, names ->
        done.value(File(dir, names.first()).toURI())
      } else SkAsk(SkFileMode.SAVE, null, name = input, system = { launcher.launch(input) }, cancelled = { done.value(null) }) { dir, names ->
        done.value(File(dir, names.first()).toURI())
      }
    )
  }
}

actual class FileChooserMultipleLauncher actual constructor() {
  private lateinit var launcher: ManagedActivityResultLauncher<String, List<Uri>>
  private var result: State<(List<URI>) -> Unit>? = null

  constructor(launcher: ManagedActivityResultLauncher<String, List<Uri>>, result: State<(List<URI>) -> Unit>): this() {
    this.launcher = launcher
    this.result = result
  }

  actual suspend fun launch(input: String) {
    val done = result ?: return launcher.launch(input)
    SkFileRequests.ask(SkAsk(SkFileMode.OPEN, null, kind = SkOpenKind.of(input.split(";")), several = true, system = { launcher.launch(input) }) { dir, names ->
      done.value(names.map { File(dir, it).toURI() })
    })
  }
}

actual fun URI.inputStream(): InputStream? = androidAppContext.contentResolver.openInputStream(toUri())
actual fun URI.outputStream(): OutputStream = androidAppContext.contentResolver.openOutputStream(toUri())!!
