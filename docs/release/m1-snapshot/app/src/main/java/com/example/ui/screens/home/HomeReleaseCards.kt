@file:Suppress("FunctionName")
package com.example.ui.screens.home

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.update.UpdateNoticeChecker
import com.example.update.UpdateNoticeStore
import com.example.update.UpdateNoticeViewModel
import com.google.android.play.core.appupdate.AppUpdateManagerFactory

/** Home slot for release-related cards (currently only the notify-only update notice). */
@Composable
fun HomeReleaseCards(isEnglish: Boolean) {
  val ctx = LocalContext.current
  val vm = viewModel(key = "update_notice") {
    val fetch: suspend () -> Int? =
      if (BuildConfig.DEBUG) {
        { null }
      } else {
        UpdateNoticeChecker(AppUpdateManagerFactory.create(ctx))::fetch
      }
    UpdateNoticeViewModel(UpdateNoticeStore(ctx), BuildConfig.VERSION_CODE, fetch, System::currentTimeMillis)
  }
  LifecycleResumeEffect(Unit) {
    vm.onResume()
    onPauseOrDispose { }
  }
  val launch = remember(ctx) {
    { url: String ->
      try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
      } catch (_: ActivityNotFoundException) {
        false
      }
    }
  }
  Column { UpdateNoticeCard(isEnglish, vm, launch) }
}
