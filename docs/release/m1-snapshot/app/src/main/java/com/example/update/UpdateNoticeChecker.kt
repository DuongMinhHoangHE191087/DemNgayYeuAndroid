package com.example.update

import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.install.model.UpdateAvailability
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Read-only Play update probe: never starts or completes an update. */
class UpdateNoticeChecker(private val manager: AppUpdateManager) {

    suspend fun fetch(): Int? = suspendCancellableCoroutine { cont ->
        manager.appUpdateInfo
            .addOnSuccessListener { info ->
                cont.resume(
                    if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                        info.availableVersionCode()
                    } else {
                        null
                    },
                )
            }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}
