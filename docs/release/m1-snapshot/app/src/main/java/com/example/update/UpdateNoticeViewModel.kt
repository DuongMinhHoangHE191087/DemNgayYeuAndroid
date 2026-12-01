package com.example.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.shared.update.isDue
import com.example.shared.update.shouldShowNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

const val NOTICE_MIN = 3

class UpdateNoticeViewModel(
    private val store: UpdateNoticeStore,
    private val installed: Int,
    private val fetchStoreVersion: suspend () -> Int?,
    private val now: () -> Long,
) : ViewModel() {

    private val _visible = MutableStateFlow(computeVisible())
    val visible: StateFlow<Boolean> = _visible

    // Main thread only: no lock needed.
    private var running = false
    private var generation = 0

    private fun computeVisible() =
        shouldShowNotice(installed, store.storeVersion(), NOTICE_MIN, store.dismissedFor())

    private fun refresh() {
        _visible.value = computeVisible()
    }

    fun onResume() {
        refresh()
        if (running || !isDue(store.lastCheckMs(), now())) return
        running = true
        val gen = ++generation
        viewModelScope.launch {
            try {
                val version = fetchStoreVersion()
                if (gen == generation) {
                    if (version != null) store.setStoreVersion(version) else store.clearStoreVersion()
                    store.setLastCheckMs(now())
                    refresh()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen == generation) {
                    store.setLastCheckMs(now())
                    refresh()
                }
            } finally {
                running = false
            }
        }
    }

    fun close() {
        store.setDismissedFor(NOTICE_MIN)
        refresh()
    }
}
