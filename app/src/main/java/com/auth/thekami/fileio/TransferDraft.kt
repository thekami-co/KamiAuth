package com.auth.thekami.fileio

import androidx.lifecycle.SavedStateHandle

/** Only bounded local IDs and the destination survive Android task recreation. */
internal class TransferDraft(private val state: SavedStateHandle) {
    val target: TransferTarget?
        get() = state.get<String>("transferTarget")?.let { name -> TransferTarget.entries.find { it.name == name } }

    fun choose(target: TransferTarget?) {
        clear()
        if (target != null) state["transferTarget"] = target.name
    }

    fun selected(compatible: Set<String>): Set<String> {
        val ids = state.get<ArrayList<String>>("transferIds")
        return ids?.intersect(compatible) ?: compatible.takeIf { it.size <= MaxImportEntries }.orEmpty()
    }

    fun save(ids: Set<String>) {
        require(ids.size <= MaxImportEntries)
        state["transferIds"] = ArrayList(ids)
    }

    fun clear() {
        state.remove<String>("transferTarget")
        state.remove<ArrayList<String>>("transferIds")
    }
}
