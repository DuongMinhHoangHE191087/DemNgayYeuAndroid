package com.example.data.dossier

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.fakes.FakeAuthGateway
import com.example.data.db.AccountDataVault
import com.example.data.db.AppDatabase
import com.example.data.repository.AuthRepository
import com.example.data.repository.OnlineCoupleRepository
import com.example.data.repository.RecordingSessionHooks
import com.example.shared.dossier.PartnerDossier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Đăng ký từ chế độ khách giữ hồ sơ người ấy (T5a): chép hồ sơ khách sang tài khoản mới, hoàn tác nếu chưa chốt. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuestDossierAdoptionTest {

  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var scope: CoroutineScope
  private lateinit var dossierDir: File
  private lateinit var dossiers: LocalJsonPartnerDossierRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    listOf("inlove_account_scope", "inlove_auth_prefs", "inlove_unlock_attempts").forEach {
      context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
    }
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
    dossierDir = File(context.filesDir, "dossier-t5a-${System.nanoTime()}")
    dossiers = LocalJsonPartnerDossierRepository(dossierDir = dossierDir)
  }

  @After
  fun tearDown() {
    runBlocking { scope.coroutineContext.job.cancelAndJoin() }
    db.close()
    dossierDir.deleteRecursively()
  }

  private fun fileCount() = dossierDir.listFiles { f -> f.name.endsWith(".json") }?.size ?: 0

  private fun authWith(vault: AccountDataVault): AuthRepository {
    runBlocking { vault.switchTo(AccountDataVault.GUEST) }
    val online = OnlineCoupleRepository(db.inLoveDao(), context, scope, useFirestore = false)
    val repo = AuthRepository(
      db.inLoveDao(), online, context, scope, FakeAuthGateway(), RecordingSessionHooks(),
      vault = vault, dossierFiles = dossiers
    )
    // The constructor starts a restore on an IO thread. Let it finish before the test writes its own "pending" pref: a restore that saw that
    // pref would run beforeSwitch inside a coroutine nobody awaits, and the exception would surface in whichever runTest comes next in this JVM.
    runBlocking { withTimeout(30_000) { repo.restoreJob.join() } }
    return repo
  }

  private suspend fun saveGuestNurse() {
    dossiers.save(PartnerDossier(scopeId = AccountDataVault.GUEST, occupation = "nurse"))
  }

  private suspend fun register(repo: AuthRepository, email: String) =
    runCatching { repo.register("Tester", email, "Passw0rd!x", "Passw0rd!x") }

  @Test
  fun copy_targetMissing_copiesAndKeepsOccupation() = runBlocking {
    saveGuestNurse()
    val target = AccountDataVault.scopeOf("a@x.com")
    assertTrue(dossiers.copyGuestDossierIfMissing(target))
    val fresh = LocalJsonPartnerDossierRepository(dossierDir = dossierDir)
    assertEquals("nurse", fresh.load(target).occupation)
  }

  @Test
  fun copy_targetPresent_unchangedAndFalse() = runBlocking {
    saveGuestNurse()
    val target = AccountDataVault.scopeOf("a@x.com")
    dossiers.save(PartnerDossier(scopeId = target, occupation = "teacher"))
    assertFalse(dossiers.copyGuestDossierIfMissing(target))
    assertEquals("teacher", LocalJsonPartnerDossierRepository(dossierDir = dossierDir).load(target).occupation)
  }

  @Test
  fun copy_guestFileMissing_noOpAndFalse() = runBlocking {
    val target = AccountDataVault.scopeOf("a@x.com")
    assertFalse(dossiers.copyGuestDossierIfMissing(target))
    assertEquals(0, fileCount())
  }

  @Test
  fun discardDossierFile_removesTargetFileOnly() = runBlocking {
    saveGuestNurse()
    val target = AccountDataVault.scopeOf("a@x.com")
    assertTrue(dossiers.copyGuestDossierIfMissing(target))
    assertEquals(2, fileCount())
    dossiers.discardDossierFile(target)
    assertEquals(1, fileCount())
    assertEquals("nurse", LocalJsonPartnerDossierRepository(dossierDir = dossierDir).load(AccountDataVault.GUEST).occupation)
  }

  @Test
  fun register_preCommitThrow_leavesNoTargetDossier() = runBlocking {
    saveGuestNurse()
    var attempts = 0
    val vault = AccountDataVault(context, db, beforeSwitch = { attempts++; error("before-switch boom") })
    val repo = authWith(vault)
    // An interrupted switch: recoverPending runs beforeSwitch (throws) before the scope flip commits.
    context.getSharedPreferences("inlove_account_scope", Context.MODE_PRIVATE)
      .edit().putString("pending", "guest|other|false").commit()

    register(repo, "pre@x.com")

    assertTrue(attempts > 0)
    assertEquals(AccountDataVault.GUEST, vault.currentScope)
    assertEquals(1, fileCount()) // only the guest file; the copy was rolled back
  }

  @Test
  fun register_postCommitThrow_keepsTargetDossier() = runBlocking {
    saveGuestNurse()
    val target = AccountDataVault.scopeOf("post@x.com")
    val vault = AccountDataVault(context, db, afterAdopt = { _, _ -> error("after-adopt boom") })
    val repo = authWith(vault)

    register(repo, "post@x.com")

    assertEquals(target, vault.currentScope)
    assertEquals(2, fileCount())
    assertEquals("nurse", LocalJsonPartnerDossierRepository(dossierDir = dossierDir).load(target).occupation)
  }
}
