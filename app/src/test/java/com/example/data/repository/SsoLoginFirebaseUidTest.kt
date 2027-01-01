package com.example.data.repository

import android.app.Activity
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthErrorCode
import com.example.data.auth.AuthException
import com.example.data.auth.AuthUser
import com.example.data.auth.BackendAuthClient
import com.example.data.auth.BackendAuthCoordinator
import com.example.data.auth.BackendSessionStore
import com.example.data.auth.GoogleAuthGateway
import com.example.data.auth.GoogleAuthResult
import com.example.data.auth.fakes.FakeAuthGateway
import com.example.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Bản phát hành đăng nhập qua app-backend: tài khoản vẫn phải mang uid Firebase thì ghép đôi và đồng bộ mới chạy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SsoLoginFirebaseUidTest {
  private lateinit var db: AppDatabase
  private lateinit var repo: AuthRepository
  private lateinit var scope: CoroutineScope
  private val gateway = FakeAuthGateway()
  private val hooks = RecordingSessionHooks()
  private val paths = mutableListOf<String>()

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("sso_uid_test", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    context.getSharedPreferences("inlove_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
    val http = OkHttpClient.Builder().addInterceptor { chain ->
      paths += chain.request().url.encodedPath
      val body = """{"accessToken":"a","refreshToken":"r","expiresIn":3600,"user":{"id":"sso-1","email":"a@b.com","displayName":"An"}}"""
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody("application/json".toMediaType())).build()
    }.build()
    val coordinator = BackendAuthCoordinator(
      backendClient = BackendAuthClient(baseUrlProvider = { "https://api.example.com" }, httpClient = http),
      sessionStore = BackendSessionStore(prefs = prefs),
      googleAuthGateway = object : GoogleAuthGateway {
        override suspend fun signIn(activity: Activity): GoogleAuthResult = error("not used")
      },
      dao = db.inLoveDao(),
      firebaseAuthProvider = { null },
    )
    val online = OnlineCoupleRepository(db.inLoveDao(), context, scope, useFirestore = false)
    repo = AuthRepository(db.inLoveDao(), online, context, scope, gateway, hooks, backendAuth = coordinator)
    runBlocking { repo.restoreJob.join() }
  }

  @After
  fun tearDown() {
    runBlocking { scope.coroutineContext.job.cancelAndJoin() }
    db.close()
  }

  private fun uid() = runBlocking { db.inLoveDao().getUserAccountByEmail("a@b.com")?.uid }

  @Test
  fun accountCarriesTheFirebaseUid_andSyncStarts() {
    gateway.queued += Result.success(AuthUser("fb-1", "a@b.com", null, false, listOf("password")))
    assertTrue(runBlocking { repo.login("a@b.com", "secret123", true) }.first)
    assertEquals("fb-1", uid())
    assertEquals(listOf("fb-1"), hooks.started)
  }

  @Test
  fun firebaseUnreachableLater_keepsTheSameUid() {
    gateway.queued += Result.success(AuthUser("fb-1", "a@b.com", null, false, listOf("password")))
    runBlocking { repo.login("a@b.com", "secret123", true) }
    gateway.currentUser = null
    gateway.queued += Result.failure(AuthException(AuthErrorCode.NETWORK))
    assertTrue(runBlocking { repo.login("a@b.com", "secret123", true) }.first)
    assertEquals("fb-1", uid())
  }

  @Test
  fun forgotPassword_goesToTheServerThatChecksThePassword() {
    assertTrue(runBlocking { repo.requestPasswordResetOtp("a@b.com") }.first)
    assertEquals(listOf("/api/v1/auth/recover"), paths)
    assertFalse("sendPasswordResetEmail" in gateway.calls)
  }

  @Test
  fun changePassword_neverChangesOnlyTheFirebaseOne() {
    gateway.queued += Result.success(AuthUser("fb-1", "a@b.com", null, false, listOf("password")))
    runBlocking { repo.login("a@b.com", "secret123", true) }
    runBlocking { repo.changePassword("secret123", "NewSecure@12345", "NewSecure@12345") }
    assertFalse("updatePassword" in gateway.calls)
    assertTrue("/api/v1/auth/recover" in paths)
  }
}
