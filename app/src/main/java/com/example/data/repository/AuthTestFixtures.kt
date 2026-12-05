package com.example.data.repository

import com.example.data.db.InLoveDao
import com.example.data.model.UserAccountEntity
import com.example.ui.util.AuthSecurityManager
import com.example.ui.util.ProfileUtils

/**
 * Helper object holding debug-only test fixture creation outside [AuthRepository]
 * to keep file size compact and modular.
 */
internal object AuthTestFixtures {
    fun buildFixture(docId: String): CloudTestFixture =
        if (docId == "tester_partner") {
            CloudTestFixture(
                email = "tester_b@inlove.test",
                password = "Password123!",
                displayName = "Tester B (Partner)",
                role = "USER_VIP",
                tier = "VIP_YEARLY",
            )
        } else {
            CloudTestFixture(
                email = "tester_a@inlove.test",
                password = "Password123!",
                displayName = "Tester A (Primary)",
                role = "USER_VIP",
                tier = "VIP_YEARLY",
            )
        }

    suspend fun ensureInDatabase(dao: InLoveDao, fixture: CloudTestFixture) {
        val existing = dao.getUserAccountByEmail(fixture.email)
        if (existing != null) return
        val salt = AuthSecurityManager.generateSalt()
        val hash = AuthSecurityManager.hashPassword(fixture.password, salt)
        val secAnswerHash = AuthSecurityManager.hashSecurityAnswer("InLove", salt)
        val account = UserAccountEntity(
            uid = "uid_" + fixture.email.hashCode().toUInt().toString(),
            email = fixture.email,
            passwordHash = hash,
            salt = salt,
            displayName = fixture.displayName,
            coupleCode = ProfileUtils.generateRandomCoupleCode(),
            avatarUrl = "",
            securityQuestion = AuthSecurityManager.SECURITY_QUESTIONS[0],
            securityAnswerHash = secAnswerHash,
            appPin = "",
            isPinEnabled = false,
            role = fixture.role,
            subscriptionTier = fixture.tier,
            isVip = (fixture.role == "USER_VIP" || fixture.tier != "FREE"),
        )
        dao.insertUserAccount(account)
    }
}
