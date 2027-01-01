package com.example.data.auth

import com.example.data.auth.fakes.FakeAuthGateway
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Firestore chỉ nhận uid của Firebase: sau khi SSO thành công phải có phiên Firebase cho đúng người đó. */
class FirebaseSessionLinkTest {
  private val auth = FakeAuthGateway()
  private val user = AuthUser("fb-1", "a@b.com", null, false, listOf("password"))
  private fun fail(code: AuthErrorCode) = Result.failure<Any?>(AuthException(code))
  private fun link() = runBlocking { auth.linkAfterSso("a@b.com", "secret123") }

  @Test
  fun existingFirebaseUser_isSignedIn() {
    auth.queued += Result.success(user)
    assertEquals(FirebaseLink("fb-1", false), link())
    assertEquals(listOf("signInWithEmail"), auth.calls)
  }

  @Test
  fun firstSsoLogin_createsTheFirebaseUser() {
    auth.queued += fail(AuthErrorCode.INVALID_CREDENTIALS)
    auth.queued += Result.success(user)
    assertEquals("fb-1", link().uid)
    assertEquals(listOf("signInWithEmail", "createUserWithEmail"), auth.calls)
  }

  @Test
  fun passwordsDrifted_asksForAReset_andKeepsNoStaleSession() {
    auth.currentUser = AuthUser("someone-else", "x@y.com", null, false, emptyList())
    auth.queued += fail(AuthErrorCode.INVALID_CREDENTIALS)
    auth.queued += fail(AuthErrorCode.EMAIL_IN_USE)
    val r = link()
    assertNull(r.uid)
    assertTrue(r.passwordDrifted)
    assertEquals(listOf("signInWithEmail", "createUserWithEmail", "signOut", "sendPasswordResetEmail"), auth.calls)
  }

  @Test
  fun offline_doesNotCreateOrReset() {
    auth.queued += fail(AuthErrorCode.NETWORK)
    val r = link()
    assertNull(r.uid)
    assertFalse(r.passwordDrifted)
    assertEquals(listOf("signInWithEmail", "signOut"), auth.calls)
  }
}
