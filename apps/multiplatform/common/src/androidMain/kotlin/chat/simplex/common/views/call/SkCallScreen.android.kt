package chat.simplex.common.views.call

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import chat.simplex.common.platform.androidAppContext

// downstream (shiroikuma): the origin line of the call screens — this app's own launcher icon and name.

actual fun skAppIcon(): ImageBitmap? = runCatching {
  val pm = androidAppContext.packageManager
  pm.getApplicationIcon(androidAppContext.packageName).toBitmap(192, 192).asImageBitmap()
}.getOrNull()

actual fun skAppName(): String =
  androidAppContext.applicationInfo.loadLabel(androidAppContext.packageManager).toString()
