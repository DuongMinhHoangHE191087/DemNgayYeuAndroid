package com.example.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Xoá tài khoản phải tới cả Firebase lẫn app-backend, kể cả khi uid SSO khác uid Firebase. */
class FullRemoteAccountCleanupTest {
  private val calls = mutableListOf<String>()
  private val firebase = object : RemoteAccountCleanup {
    override suspend fun deleteCloudData(uid: String, coupleCode: String) { calls += "firebase:$uid" }
    override suspend fun deleteAuthIdentity() { calls += "signOut" }
  }

  private fun cleanup(sso: String?, fb: String?, backendOk: Boolean = true) = FullRemoteAccountCleanup(
    firebase, ssoUid = { sso }, firebaseUid = { fb }, deleteBackendAccount = { calls += "backend"; backendOk },
  )

  @Test
  fun emailSso_withoutFirebaseSession_deletesOnlyTheBackend() {
    runBlocking { cleanup(sso = "s1", fb = null).deleteCloudData("s1", "") }
    assertEquals(listOf("backend"), calls)
  }

  @Test
  fun googleSso_deletesTheLinkedFirebaseUserThenTheBackend() {
    runBlocking { cleanup(sso = "s1", fb = "f1").deleteCloudData("s1", "") }
    assertEquals(listOf("firebase:f1", "backend"), calls)
  }

  @Test
  fun firebaseUser_deletesBoth() {
    runBlocking { cleanup(sso = null, fb = "f1").deleteCloudData("f1", "") }
    assertEquals(listOf("firebase:f1", "backend"), calls)
  }

  @Test
  fun backendFailure_isReportedSoLocalDataStays() {
    val e = runCatching { runBlocking { cleanup(sso = "s1", fb = null, backendOk = false).deleteCloudData("s1", "") } }.exceptionOrNull()
    assertTrue(e is IllegalStateException && e.message.orEmpty().startsWith("Chưa gửi được yêu cầu xoá"))
  }
}
