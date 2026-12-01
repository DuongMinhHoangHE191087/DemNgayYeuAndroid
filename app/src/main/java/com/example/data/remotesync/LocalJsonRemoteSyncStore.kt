package com.example.data.remotesync

import android.content.Context
import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.RemoteSyncJson
import com.example.shared.sync.RemoteSyncStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Atomic JSON file persistence for offline-first server sync state (zero Room DB schema changes).
 */
class LocalJsonRemoteSyncStore(
    private val baseDir: File,
) : RemoteSyncStore {

    constructor(context: Context) : this(File(context.filesDir, "remote_sync"))

    private val mutex = Mutex()
    private val cacheFile: File get() = File(baseDir, "sync_cache_v1.json")

    override suspend fun load(): LocalRemoteSyncCache = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!cacheFile.exists()) return@withContext LocalRemoteSyncCache()
            val raw = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull() ?: return@withContext LocalRemoteSyncCache()
            RemoteSyncJson.decodeCacheOrDefault(raw)
        }
    }

    override suspend fun save(cache: LocalRemoteSyncCache) {
        mutex.withLock {
            withContext(Dispatchers.IO) {
                if (!baseDir.exists()) baseDir.mkdirs()
                val tmp = File(baseDir, "sync_cache_v1.json.tmp")
                tmp.writeText(RemoteSyncJson.encodeCache(cache), Charsets.UTF_8)
                if (!tmp.renameTo(cacheFile)) {
                    cacheFile.writeText(RemoteSyncJson.encodeCache(cache), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }
}
