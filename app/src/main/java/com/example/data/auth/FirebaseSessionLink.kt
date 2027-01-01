package com.example.data.auth

/** [uid] null = chưa có phiên Firebase (ghép đôi tạm tắt). [passwordDrifted] = mật khẩu hai nơi lệch nhau, đã gửi email đặt lại. */
internal data class FirebaseLink(val uid: String?, val passwordDrifted: Boolean) {
  val note: String
    get() = if (passwordDrifted) " Để bật lại ghép đôi, hãy mở email đặt lại mật khẩu vừa gửi và nhập đúng mật khẩu này." else ""
}

/**
 * app-backend vừa xác nhận [email]/[password]; mở thêm phiên Firebase cho cùng người, tạo tài khoản nếu chưa có.
 * Firestore rules và Cloud Functions chỉ biết uid của Firebase, nên thiếu phiên này thì ghép đôi, đồng bộ và bảng đôi đều bị từ chối.
 * ponytail: hai nơi giữ hai mật khẩu, có thể lệch sau khi đặt lại mật khẩu; nâng cấp = app-backend phát custom token Firebase.
 */
internal suspend fun AuthGateway.linkAfterSso(email: String, password: String): FirebaseLink {
  currentUser?.takeIf { it.email.equals(email, ignoreCase = true) }?.let { return FirebaseLink(it.uid, false) }
  val signInError = try {
    return FirebaseLink(signInWithEmail(email, password).uid, false)
  } catch (e: AuthException) {
    e.code
  }
  var drifted = false
  // Firebase gộp "không có tài khoản" và "sai mật khẩu" thành INVALID_CREDENTIALS: thử tạo thì mới phân biệt được.
  if (signInError == AuthErrorCode.USER_NOT_FOUND || signInError == AuthErrorCode.INVALID_CREDENTIALS) {
    try {
      return FirebaseLink(createUserWithEmail(email, password).uid, false)
    } catch (e: AuthException) {
      drifted = e.code == AuthErrorCode.EMAIL_IN_USE
    }
  }
  signOut() // không để phiên của người khác sót lại
  if (drifted) runCatching { sendPasswordResetEmail(email) }
  return FirebaseLink(null, drifted)
}
