package chat.simplex.common.platform

import androidx.compose.runtime.Composable

@Composable
actual fun skTagListPath(): String = ""

@Composable
actual fun rememberSkTagListChooser(): suspend () -> Unit = {}

actual fun skTagListClear() {}

@Composable
actual fun skFilesAccess(): Boolean? = null

actual fun skFilesAccessGrant() {}
