package com.example.data.board

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps push tokens and the widget cache in step with the signed-in account and the active relationship.
 * The Firebase calls are injected so this runs in plain unit tests.
 */
internal class BoardAuthSync(
    private val scope: CoroutineScope,
    private val register: suspend (uid: String) -> Unit,
    private val deleteToken: suspend () -> Unit,
    private val clearCache: (onlyRelId: String?) -> Unit,
    private val refreshWidget: () -> Unit,
    private val cachedRelId: () -> String?,
) {
    private val mutex = Mutex()

    // Token work awaits Firestore (unbounded offline), so it never shares the lock of the local clearing above.
    private val tokenMutex = Mutex()
    private var seen = false

    @Volatile
    private var lastUid: String? = null
    private var lastRelId: String? = null

    /** Cache + widget are cleared first, under [mutex]; the token work follows under [tokenMutex]. */
    fun onAuth(uid: String?) {
        scope.launch {
            val first: Boolean
            val old: String?
            mutex.withLock {
                first = !seen
                old = lastUid
                seen = true
                lastUid = uid
                if (!first && uid == old) return@launch
                if (!first && old != null) {
                    step { clearCache(null) }
                    step { refreshWidget() }
                }
            }
            tokenMutex.withLock {
                if (!first && old != null) step { deleteToken() }
                // Only while this is still the signed-in account when the lock is reached.
                if (uid != null && lastUid == uid) step { register(uid) }
            }
        }
    }

    /**
     * A non-null relId is remembered. A null after a remembered one is a finished unpair: with the board closed no
     * listener sees a permission denial, so clear that relationship's cached board and repaint the widget here.
     * A null with nothing remembered is just the loading state and does nothing.
     * ponytail: the remembered id lives in memory only; an unpair finished while the process is dead is not
     * repaired here. Persist it if that matters.
     */
    fun onRelationship(relId: String?) {
        scope.launch {
            mutex.withLock {
                val previous = lastRelId
                lastRelId = relId
                if (relId == null) {
                    if (previous == null) return@withLock
                    step { clearCache(previous) }
                    step { refreshWidget() }
                    return@withLock
                }
                // A direct switch: an in-flight fetch for the previous relationship must not fill the cache.
                if (previous != null && previous != relId) {
                    step { clearCache(previous) }
                    step { refreshWidget() }
                }
                val cached = cachedRelId()
                if (cached != null && cached != relId) {
                    step { clearCache(null) }
                    step { refreshWidget() }
                }
            }
        }
    }

    private suspend fun step(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best effort: a failed step must not stop the later ones.
        }
    }
}
