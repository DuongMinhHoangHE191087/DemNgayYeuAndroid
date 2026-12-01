package com.example.shared.sync.fakes

import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.RemoteSyncStore

class FakeRemoteSyncStore(
    initial: LocalRemoteSyncCache = LocalRemoteSyncCache(),
) : RemoteSyncStore {
    var current: LocalRemoteSyncCache = initial
        private set

    override suspend fun load(): LocalRemoteSyncCache = current

    override suspend fun save(cache: LocalRemoteSyncCache) {
        current = cache
    }
}
