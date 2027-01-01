package com.example.data.auth

import android.app.Activity
import com.example.data.db.AccountDataVault
import com.example.data.db.InLoveDao
import com.example.data.model.OnlineStatus
import com.example.data.model.OnlineUserEntity
import com.example.data.model.SecurityAuditLogEntity
import com.example.data.model.UserAccountEntity
import com.example.data.remotesync.RemoteSyncRepository
import com.example.ui.util.AuthSecurityManager
import com.example.ui.util.ProfileUtils
import com.example.ui.util.WELCOME_BIO
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Coordinates app-backend SSO authentication (Email/Password + Google ID Token),
 * token storage/refresh, and post-login synchronization of Room + RemoteSyncRepository.
 * Falls back cleanly to Firebase Auth when `INLOVE_API_BASE_URL` is unconfigured.
 */
class BackendAuthCoordinator(
    private val backendClient: BackendAuthClient,
    private val sessionStore: BackendSessionStore,
    private val googleAuthGateway: GoogleAuthGateway,
    private val dao: InLoveDao,
    private val remoteSyncRepositoryProvider: () -> RemoteSyncRepository? = { null },
    private val firebaseAuthProvider: () -> FirebaseAuth? = {
        runCatching { FirebaseAuth.getInstance() }.getOrNull()
    },
) {
    private val _pendingVerificationEmail = MutableStateFlow<String?>(null)
    val pendingVerificationEmail: StateFlow<String?> = _pendingVerificationEmail.asStateFlow()

    fun clearPendingVerification() {
        _pendingVerificationEmail.value = null
    }

    fun isBackendEnabled(): Boolean = backendClient.isConfigured()

    suspend fun getValidBackendToken(): String? =
        sessionStore.getValidAccessToken { refreshToken ->
            when (val res = backendClient.refresh(refreshToken)) {
                is BackendAuthOutcome.Success -> res.value
                else -> null
            }
        }

    suspend fun loginViaBackend(
        emailInput: String,
        passwordInput: String,
        rememberMe: Boolean,
        isEnglish: Boolean = false,
    ): BackendAuthOutcome<BackendAuthSession> {
        val email = emailInput.trim().lowercase()
        val outcome = backendClient.login(email, passwordInput)
        if (outcome is BackendAuthOutcome.Success) {
            _pendingVerificationEmail.value = null
            if (rememberMe) sessionStore.save(outcome.value) else sessionStore.save(outcome.value)
        } else if (outcome is BackendAuthOutcome.Error && outcome.code == "EMAIL_NOT_CONFIRMED") {
            _pendingVerificationEmail.value = email
        }
        return outcome
    }

    suspend fun signupViaBackend(
        displayName: String,
        emailInput: String,
        passwordInput: String,
    ): BackendAuthOutcome<Unit> {
        val email = emailInput.trim().lowercase()
        val outcome = backendClient.signup(email, passwordInput, displayName)
        if (outcome is BackendAuthOutcome.Success) {
            _pendingVerificationEmail.value = email
        }
        return outcome
    }

    suspend fun resendVerification(emailInput: String, isEnglish: Boolean = false): Pair<Boolean, String> {
        val email = emailInput.trim().lowercase()
        if (email.isBlank()) {
            return false to if (isEnglish) "Please enter your email first." else "Vui lòng nhập email trước."
        }
        return when (val res = backendClient.resendVerification(email)) {
            is BackendAuthOutcome.Success -> true to if (isEnglish) {
                "Verification email sent to $email. Please check your inbox."
            } else {
                "Đã gửi lại email xác nhận tới $email. Vui lòng kiểm tra hộp thư!"
            }
            is BackendAuthOutcome.Error -> false to if (isEnglish) res.messageEn else res.messageVi
            BackendAuthOutcome.Unconfigured -> false to if (isEnglish) {
                "Server verification is unavailable offline."
            } else {
                "Máy chủ xác nhận hiện chưa được cấu hình."
            }
        }
    }

    suspend fun recoverPassword(email: String): Pair<Boolean, String> = when (val res = backendClient.recoverPassword(email)) {
        is BackendAuthOutcome.Success -> true to "Liên kết đặt lại mật khẩu đã được gửi đến email $email. Vui lòng kiểm tra hộp thư!"
        is BackendAuthOutcome.Error -> false to res.messageVi
        BackendAuthOutcome.Unconfigured -> false to "Máy chủ hiện chưa sẵn sàng."
    }

    suspend fun signInWithGoogle(
        activity: Activity,
        rememberMe: Boolean,
        prefs: android.content.SharedPreferences,
        vault: AccountDataVault?,
        enterScope: suspend (String?) -> Unit,
        syncOnlineUser: suspend (UserAccountEntity) -> Unit,
        onAuthenticated: (UserAccountEntity) -> Unit,
        onPinLocked: (UserAccountEntity) -> Unit,
        isEnglish: Boolean = false,
    ): Pair<Boolean, String> {
        val googleResult = try {
            googleAuthGateway.signIn(activity)
        } catch (e: SocialAuthException) {
            return false to googleErrorText(e.reason, isEnglish)
        }

        return withContext(Dispatchers.IO) {
            var resolvedUid: String
            var resolvedEmail: String
            var resolvedName: String
            var resolvedPhoto = ""
            var backendSession: BackendAuthSession? = null

            when (googleResult) {
                is GoogleAuthResult.IdToken -> {
                    if (backendClient.isConfigured()) {
                        when (val sso = backendClient.loginWithGoogle(googleResult.idToken, googleResult.rawNonce)) {
                            is BackendAuthOutcome.Success -> {
                                backendSession = sso.value
                                sessionStore.save(sso.value)
                            }
                            is BackendAuthOutcome.Error -> {
                                return@withContext false to (if (isEnglish) sso.messageEn else sso.messageVi)
                            }
                            BackendAuthOutcome.Unconfigured -> Unit
                        }
                    }

                    // Link/sign-in Firebase Auth using the Google ID token when Firebase is active
                    val fbUser = runCatching {
                        val fbAuth = firebaseAuthProvider() ?: return@runCatching null
                        val cred = GoogleAuthProvider.getCredential(googleResult.idToken, null)
                        fbAuth.signInWithCredential(cred).await().user
                    }.getOrNull()

                    // Firestore chỉ nhận uid Firebase, nên uid SSO chỉ dùng khi không mở được phiên Firebase.
                    resolvedUid = fbUser?.uid ?: backendSession?.uid ?: "gg_${googleResult.email.orEmpty().hashCode()}"
                    resolvedEmail = (backendSession?.email?.takeIf { it.isNotBlank() }
                        ?: googleResult.email
                        ?: fbUser?.email
                        ?: "google_${resolvedUid}@google.inlove.local").trim().lowercase()
                    if (fbUser == null) dao.getUserAccountByEmail(resolvedEmail)?.let { resolvedUid = it.uid }
                    resolvedName = (backendSession?.displayName?.takeIf { it.isNotBlank() }
                        ?: googleResult.displayName
                        ?: fbUser?.displayName
                        ?: resolvedEmail.substringBefore('@')).trim()
                    resolvedPhoto = googleResult.photoUrl ?: fbUser?.photoUrl?.toString().orEmpty()
                }
                is GoogleAuthResult.FirebaseSignedIn -> {
                    val p = googleResult.profile
                    resolvedUid = p.uid
                    resolvedEmail = (p.email ?: "google_${p.uid}@google.inlove.local").trim().lowercase()
                    resolvedName = (p.displayName ?: resolvedEmail.substringBefore('@')).trim()
                    resolvedPhoto = p.photoUrl.orEmpty()
                }
            }

            val token = AuthSecurityManager.generateSessionToken()
            val existing = dao.getUserAccountByUid(resolvedUid) ?: dao.getUserAccountByEmail(resolvedEmail)
            val account = if (existing == null) {
                UserAccountEntity(
                    uid = resolvedUid,
                    email = resolvedEmail,
                    passwordHash = "__PROVIDER_ONLY__:google",
                    salt = AuthSecurityManager.generateSalt(),
                    displayName = resolvedName.ifBlank { resolvedEmail.substringBefore('@') },
                    coupleCode = ProfileUtils.generateRandomCoupleCode(),
                    avatarUrl = resolvedPhoto,
                    securityQuestion = AuthSecurityManager.SECURITY_QUESTIONS[0],
                    lastLoginAt = System.currentTimeMillis(),
                    sessionToken = token,
                ).also { dao.insertUserAccount(it) }
            } else {
                existing.copy(
                    uid = resolvedUid,
                    displayName = existing.displayName.ifBlank { resolvedName },
                    avatarUrl = existing.avatarUrl.ifBlank { resolvedPhoto },
                    lastLoginAt = System.currentTimeMillis(),
                    sessionToken = token,
                ).also {
                    if (existing.uid != resolvedUid) {
                        dao.deleteUserAccount(existing)
                        dao.insertUserAccount(it)
                    } else {
                        dao.updateUserAccount(it)
                    }
                }
            }

            prefs.edit()
                .putBoolean("key_remember_me", rememberMe)
                .putString("key_session_token", if (rememberMe) token else null)
                .putString("key_saved_email", account.email)
                .apply()

            dao.insertSecurityLog(
                SecurityAuditLogEntity(
                    accountEmail = account.email,
                    action = "LOGIN_SUCCESS",
                    detail = "Đăng nhập Google thành công, UID: ${account.uid}",
                ),
            )

            enterScope(account.email)
            if (dao.getOnlineUserByUidSync(account.uid) == null) {
                dao.insertOnlineUser(
                    OnlineUserEntity(
                        uid = account.uid,
                        displayName = account.displayName,
                        email = account.email,
                        coupleCode = account.coupleCode,
                        partnerId = null,
                        relationshipId = null,
                        status = OnlineStatus.SINGLE,
                        avatarUrl = account.avatarUrl,
                        gender = "MALE",
                        birthDate = "",
                        age = 0,
                        zodiac = "",
                        bio = WELCOME_BIO,
                        isProfileSetup = true,
                        isCurrentUser = true,
                    ),
                )
            }
            syncOnlineUser(account)
            syncBackendProfileAfterLogin(account, isEnglish)

            if (account.isPinEnabled && account.appPin.isNotEmpty()) {
                onPinLocked(account)
            } else {
                onAuthenticated(account)
            }

            true to if (isEnglish) {
                "Signed in with Google! Welcome ${account.displayName}"
            } else {
                "Đăng nhập Google thành công! Chào mừng ${account.displayName} 💕"
            }
        }
    }

    suspend fun syncBackendProfileAfterLogin(account: UserAccountEntity, isEnglish: Boolean = false) {
        if (!backendClient.isConfigured()) return
        val token = getValidBackendToken() ?: return
        backendClient.updateMe(
            accessToken = token,
            displayName = account.displayName,
            locale = if (isEnglish) "en" else "vi",
        )
        backendClient.ensureCoupleCode(token)
        remoteSyncRepositoryProvider()?.syncNow(
            countryCode = java.util.Locale.getDefault().country.ifBlank { "VN" },
            locale = if (isEnglish) "en" else "vi",
        )
    }

    /** uid của phiên SSO đang lưu, null khi người dùng vào bằng Firebase hoặc là khách. */
    fun ssoUid(): String? = sessionStore.currentSession()?.uid

    /** Xoá dữ liệu trên app-backend bằng phiên SSO, hoặc bằng phiên Firebase khi không có SSO. False = chưa xoá được, thử lại sau. */
    suspend fun deleteBackendAccount(): Boolean {
        if (!backendClient.isConfigured()) return true
        val token = getValidBackendToken()
            ?: runCatching { firebaseAuthProvider()?.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
            ?: return false
        return backendClient.deleteMe(token) is BackendAuthOutcome.Success
    }

    suspend fun logoutFromBackend() {
        val token = sessionStore.currentSession()?.accessToken
        sessionStore.clear()
        _pendingVerificationEmail.value = null
        if (!token.isNullOrBlank() && backendClient.isConfigured()) {
            runCatching { backendClient.logout(token) }
        }
    }

    private fun googleErrorText(reason: SocialAuthException.Reason, english: Boolean): String = when (reason) {
        SocialAuthException.Reason.CANCELLED ->
            if (english) "Google sign-in was cancelled." else "Bạn đã hủy đăng nhập Google."
        SocialAuthException.Reason.NETWORK ->
            if (english) "No connection. Please try again." else "Không có kết nối mạng. Vui lòng thử lại."
        SocialAuthException.Reason.ACCOUNT_EXISTS ->
            if (english) "This email is linked to another sign-in method." else "Email này đã được dùng với phương thức đăng nhập khác."
        SocialAuthException.Reason.NOT_CONFIGURED ->
            if (english) "Google sign-in is not configured on this device yet." else "Chưa tìm thấy tài khoản Google hoặc cấu hình Google Sign-In trên máy."
        else ->
            if (english) "Google sign-in failed. Please try again." else "Đăng nhập Google thất bại. Vui lòng thử lại."
    }
}
