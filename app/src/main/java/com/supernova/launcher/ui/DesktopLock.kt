package com.supernova.launcher.ui

import android.content.Context
import android.widget.Toast
import com.supernova.launcher.R

// Lock layout: nothing on the home screen is added, moved, removed or
// re-paged, by drag or by tap. Every path that would change it asks here
// first, so a refusal always says why rather than doing nothing.
object DesktopLock {

    // Lock dock: an item in the dock, or anywhere inside a folder in it (a
    // folder inside that folder too), stays where it is.
    fun dockLocks(
        prefs: com.supernova.launcher.data.LauncherPrefs,
        model: com.supernova.launcher.data.LauncherModel,
        item: com.supernova.launcher.data.LauncherItem?
    ): Boolean {
        if (!prefs.dockLocked || item == null) return false
        // Seen ids end a chain of folders that loops back on itself.
        val seen = HashSet<String>()
        return generateSequence(item) { child ->
            child.folderId?.takeIf(seen::add)?.let { id -> model.items.firstOrNull { it.id == id } }
        }.any { it.container == com.supernova.launcher.data.ContainerType.DOCK }
    }

    // True, with the "locked" message, when the layout is locked.
    fun refused(context: Context, viewModel: LauncherViewModel): Boolean {
        if (!viewModel.state.value.prefs.desktopLocked) return false
        Toast.makeText(context, R.string.desktop_locked_toast, Toast.LENGTH_SHORT).show()
        return true
    }
}
