package chat.simplex.common.platform

import androidx.compose.runtime.Composable

// downstream (shiroikuma): the house file dialog's setting on the UI page — the path of the tag list, an Org file that all
// of 白い熊's apps share (the theme's “File dialog”, “The search”).

/** The path of the tag list as it stands; empty without one. */
@Composable
expect fun skTagListPath(): String

/** Asks for the tag list with the file dialog and keeps its path. */
@Composable
expect fun rememberSkTagListChooser(): suspend () -> Unit

expect fun skTagListClear()

/** Whether the app may see all files, followed when the app comes back to the front; null where there is no such access. */
@Composable
expect fun skFilesAccess(): Boolean?

/** Opens Android's page of the access to all files for this app. */
expect fun skFilesAccessGrant()
