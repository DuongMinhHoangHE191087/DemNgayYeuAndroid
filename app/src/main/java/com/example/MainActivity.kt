@file:Suppress("FunctionName")
package com.example

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.AuthState
import com.example.ui.components.AppOpeningSplashScreen
import com.example.ui.components.DigitalTrophyRewardDialog
import com.example.ui.components.FloatingHeartsOverlay
import com.example.ui.components.InLoveBottomNav
import com.example.ui.components.InLoveTopBar
import com.example.ui.components.MilestoneBadgeShowcaseDialog
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.rememberHasUnreadNotifications
import com.example.ui.screens.board.CoupleBoardHost
import com.example.ui.screens.board.HomeCoupleBoardCard
import com.example.ui.screens.AddAnniversaryDateDialog
import com.example.ui.screens.AddChecklistDialog
import com.example.ui.screens.AddGiftReminderDialog
import com.example.ui.screens.AddMemoryDialog
import com.example.ui.screens.AddMilestoneDialog
import com.example.ui.screens.AddReminderDialog
import com.example.ui.screens.AppPinLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.EditCoupleDialog
import com.example.ui.screens.EditMyProfileDialog
import com.example.ui.screens.GiftDetailDialog
import com.example.ui.screens.GiftScreen
import com.example.ui.screens.LanguageSelectionDialog
import com.example.ui.screens.LoveHomeScreen
import com.example.ui.screens.MemoriesGridScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PairingScreen
import com.example.ui.screens.SetAlarmReminderDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UserGuideDialog
import com.example.ui.screens.VipProposalDialog
import com.example.ui.screens.WallpaperPickerDialog
import com.example.ui.theme.LocalSeasonalTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SeasonalThemeOverlay
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainerLowest
import com.example.ui.util.AppLanguage
import com.example.ui.components.ComposeBannerAd
import com.example.ui.screens.PaywallScreen
import com.example.ui.util.LocalizedStrings
import com.example.ui.util.withCardFallback
import com.example.ui.viewmodel.InLoveViewModel

class MainActivity : FragmentActivity() {
  internal val widgetIntentEpoch = androidx.compose.runtime.mutableIntStateOf(0)

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    widgetIntentEpoch.intValue += 1
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Giao diện v1 chỉ có chế độ sáng: ép thanh hệ thống kiểu sáng để icon không bị trắng-trên-trắng khi máy ở dark mode.
    enableEdgeToEdge(
      statusBarStyle = androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
      navigationBarStyle = androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    )

    // Khởi tạo AppServiceLocator & Ads / Billing Services
    com.example.di.AppServiceLocator.initialize(applicationContext)
    try {
      com.app.plugin.ads.adsmob.AdsMobMy.instance.startSdkInit(applicationContext)
    } catch (e: Exception) {
      android.util.Log.d("MainActivity", "AdsMobMy.startSdkInit skipped: ${e.message}")
    }
    val adsManager = com.example.di.AppServiceLocator.adsManager
    adsManager.requestConsentAndInitialize(this)
    com.example.di.AppServiceLocator.billingManager.startBillingConnection()

    setContent {
      androidx.compose.runtime.CompositionLocalProvider(
        androidx.activity.compose.LocalActivityResultRegistryOwner provides this
      ) {
        MyApplicationTheme {
          InLoveApp()
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InLoveApp(viewModel: InLoveViewModel = viewModel()) {
  val selectedTab by viewModel.selectedTab.collectAsState()
  val toastMessage by viewModel.toastMessage.collectAsState()
  val floatingHeartsTrigger by viewModel.floatingHeartsTrigger.collectAsState()
  val isMilestoneCelebration by viewModel.isMilestoneCelebration.collectAsState()

  val showNotifications by viewModel.showNotifications.collectAsState()
  val hasUnreadNotifications = rememberHasUnreadNotifications(viewModel)
  val showAddReminderDialog by viewModel.showAddReminderDialog.collectAsState()
  val showAddMilestoneDialog by viewModel.showAddMilestoneDialog.collectAsState()
  val showAddChecklistDialog by viewModel.showAddChecklistDialog.collectAsState()
  val showAddAnniversaryDialog by viewModel.showAddAnniversaryDialog.collectAsState()
  val prefilledAnniversaryDate by viewModel.prefilledAnniversaryDate.collectAsState()
  val showAddGiftReminderDialog by viewModel.showAddGiftReminderDialog.collectAsState()
  val showEditCoupleDialog by viewModel.showEditCoupleDialog.collectAsState()
  val showAuthScreen by viewModel.showAuthScreen.collectAsState()
  val selectedGiftDetail by viewModel.selectedGiftDetail.collectAsState()
  val showVipProposalDetail by viewModel.showVipProposalDetail.collectAsState()

  val showLanguageDialog by viewModel.showLanguageDialog.collectAsState()
  val showWallpaperDialog by viewModel.showWallpaperDialog.collectAsState()
  val showMemoryDialog by viewModel.showMemoryDialog.collectAsState()
  val showSetAlarmDialog by viewModel.showSetAlarmDialog.collectAsState()
  val alarmDialogPresetTitle by viewModel.alarmDialogPresetTitle.collectAsState()
  val alarmDialogPresetMessage by viewModel.alarmDialogPresetMessage.collectAsState()
  val alarmDialogReminderId by viewModel.alarmDialogReminderId.collectAsState()
  val showGuideDialog by viewModel.showGuideDialog.collectAsState()
  val showBadgeShowcaseDialog by viewModel.showBadgeShowcaseDialog.collectAsState()
  val selectedBadge by viewModel.selectedBadge.collectAsState()
  val loveDays by viewModel.loveDays.collectAsState()
  val appLanguage by viewModel.appLanguage.collectAsState()
  val selectedWallpaperUrl by viewModel.selectedWallpaperUrl.collectAsState()
  val themeMode by viewModel.themeMode.collectAsState()
  val presetWallpapers by viewModel.presetWallpapers.collectAsState()
  val presetPhotos by viewModel.presetPhotos.collectAsState()

  val locale = remember(appLanguage) {
    when (appLanguage) {
      AppLanguage.VI -> java.util.Locale.forLanguageTag("vi")
      AppLanguage.EN -> java.util.Locale.forLanguageTag("en")
    }
  }
  val currentConfig = androidx.compose.ui.platform.LocalConfiguration.current
  val configuration = remember(locale, currentConfig) {
    android.content.res.Configuration(currentConfig).apply {
      setLocale(locale)
    }
  }
  val rawContext = androidx.compose.ui.platform.LocalContext.current
  val currentRegistryOwner = androidx.activity.compose.LocalActivityResultRegistryOwner.current
    ?: (rawContext as? androidx.activity.result.ActivityResultRegistryOwner)

  // Wrap the real Activity (not createConfigurationContext's bare ContextImpl) so startActivity()
  // and findActivity() keep working; only the resources are localized.
  val context = remember(rawContext, configuration) {
    val localizedResources = rawContext.createConfigurationContext(configuration).resources
    object : android.content.ContextWrapper(rawContext) {
      override fun getResources() = localizedResources
    }
  }

  val compositionLocals = remember(configuration, context, currentRegistryOwner) {
    val locals = mutableListOf<androidx.compose.runtime.ProvidedValue<*>>(
      androidx.compose.ui.platform.LocalConfiguration provides configuration,
      androidx.compose.ui.platform.LocalContext provides context
    )
    if (currentRegistryOwner != null) {
      locals.add(androidx.activity.compose.LocalActivityResultRegistryOwner provides currentRegistryOwner)
    }
    locals.toTypedArray()
  }

  androidx.compose.runtime.CompositionLocalProvider(*compositionLocals) {
    SeasonalThemeOverlay(themeMode = themeMode) {
      val strings = LocalizedStrings.fromContext(context, appLanguage)
      val seasonal = LocalSeasonalTheme.current

    val boyName by viewModel.boyName.collectAsState()
    val boyBirthDate by viewModel.boyBirthDate.collectAsState()
    val boyAvatarUrl by viewModel.boyAvatarUrl.collectAsState()
    val boyAge by viewModel.boyAge.collectAsState()
    val boyZodiac by viewModel.boyZodiac.collectAsState()

    val girlName by viewModel.girlName.collectAsState()
    val girlBirthDate by viewModel.girlBirthDate.collectAsState()
    val girlAvatarUrl by viewModel.girlAvatarUrl.collectAsState()
    val girlAge by viewModel.girlAge.collectAsState()
    val girlZodiac by viewModel.girlZodiac.collectAsState()

    val loveTitle by viewModel.loveTitle.collectAsState()
    val loveDays by viewModel.loveDays.collectAsState()
    val anniversaryDate by viewModel.anniversaryDate.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    val authState by viewModel.authState.collectAsState()
    val isVip by viewModel.isVip.collectAsState()
    val showVipDialog by viewModel.showVipDialog.collectAsState()
    val currentTier by viewModel.subscriptionTier.collectAsState()

    LaunchedEffect(toastMessage) {
      toastMessage?.let { msg ->
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
      }
    }

    // Request notification permission for Android 13+ (API 33+)
    val registryOwner = androidx.activity.compose.LocalActivityResultRegistryOwner.current
    val permissionLauncher = if (registryOwner != null) {
      androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
      ) { isGranted ->
        if (isGranted) {
          viewModel.showToast(if (appLanguage == AppLanguage.VI) "Đã kích hoạt quyền thông báo kỷ niệm" else "Anniversary notifications enabled")
          viewModel.resyncAllAnniversaryAlarms()
        }
      }
    } else null

    // Asked when the user first sets an alarm or anniversary, not at launch.
    val requestNotificationPermission = {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && permissionLauncher != null &&
        androidx.core.content.ContextCompat.checkSelfPermission(
          context,
          android.Manifest.permission.POST_NOTIFICATIONS
        ) != android.content.pm.PackageManager.PERMISSION_GRANTED
      ) {
        com.example.ads.AppOpenGuard.beforeExternalFlow()
        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
      }
    }

    val activity = rawContext as? androidx.activity.ComponentActivity
    var showBoard by rememberSaveable { mutableStateOf(false) }
    val widgetEpoch = (activity as? MainActivity)?.widgetIntentEpoch?.intValue ?: 0
    LaunchedEffect(activity?.intent, widgetEpoch) {
      com.example.ui.util.WidgetActionRouter.handleIntent(activity?.intent, viewModel) { showBoard = true }
    }
    val boardRelId = viewModel.activeRelationship.collectAsState().value?.relationshipId
    LaunchedEffect(boardRelId) {
      // BoardAuthSync (application scope) remembers the last relationship, so unpair survives recreation.
      (context.applicationContext as? InLoveApplication)?.boardAuthSync?.onRelationship(boardRelId)
    }

    // Trigger floating hearts on first open
    LaunchedEffect(Unit) {
      viewModel.triggerFloatingHearts()
    }

    val screenTitle = when (selectedTab) {
      0 -> strings.navHome
      1 -> strings.navMemories
      2 -> strings.navCalendar
      3 -> strings.navGifts
      else -> strings.navSettings
    }

    val currentOnlineUser by viewModel.currentOnlineUser.collectAsState()
    val cardUser = currentOnlineUser.withCardFallback(boyName, boyBirthDate, boyAvatarUrl)
    LifecycleResumeEffect(Unit) {
      viewModel.refreshLoveDays()
      onPauseOrDispose {}
    }

    val isFirstLaunch by viewModel.isFirstLaunch.collectAsState()
    var showAppOpening by rememberSaveable { mutableStateOf(true) }

    if (isFirstLaunch) {
      OnboardingScreen(
        viewModel = viewModel,
        onFinishOnboarding = {
          viewModel.completeFirstLaunch()
        }
      )
    } else if (showAuthScreen) {
      AuthScreen(
        viewModel = viewModel,
        onBackToGuest = { viewModel.closeAuthScreen() }
      )
    } else if (authState is AuthState.PinLocked) {
      AppPinLockScreen(account = (authState as AuthState.PinLocked).account, viewModel = viewModel)
    } else {
      Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(seasonal.appShellGradient)
            )
        ) {
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        Column(modifier = Modifier.fillMaxWidth()) {
          // Khoảng trắng phía trên ứng dụng dành cho Banner Quảng Cáo AdMob ở trên cùng; luật 8 slot (bn_default) quyết định có hiện không
          val hasMemories = viewModel.sharedMemories.collectAsState().value.isNotEmpty()
          val showTopBanner = com.example.ui.components.rememberTopBannerVisible(isVip, onMemoriesTab = selectedTab == 1, hasMemories = hasMemories)
          if (showTopBanner) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 4.dp, bottom = 2.dp)
            ) {
              val bannerAdUnitId by com.example.di.AppServiceLocator.adsManager.bannerAdUnitId.collectAsState()
              ComposeBannerAd(
                isVip = false,
                adUnitId = bannerAdUnitId,
              )
            }
          }

          InLoveTopBar(
            title = screenTitle,
            avatarUrl = cardUser.avatarUrl,
            latest = null,
            isEnglish = appLanguage == AppLanguage.EN,
            hasUnread = hasUnreadNotifications,
            onBellClick = { viewModel.setShowNotifications(true) },
            onProfileClick = { viewModel.openEditProfileDialog() },
            onSeeAll = { viewModel.setShowNotifications(true) },
            includeStatusBarPadding = !showTopBanner
          )
        }
      },
      bottomBar = {
        InLoveBottomNav(
          selectedTab = selectedTab,
          onTabSelected = { tabIndex ->
            viewModel.setTab(tabIndex)
          },
          labels = listOf(
            strings.navHome,
            strings.navMemories,
            strings.navCalendar,
            strings.navGifts,
            strings.navSettings
          )
        )
      },
      snackbarHost = { SnackbarHost(snackbarHostState) },
      modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        AnimatedContent(
          targetState = selectedTab,
          transitionSpec = {
            if (targetState > initialState) {
              (androidx.compose.animation.slideInHorizontally(
                animationSpec = androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> (fullWidth * 0.25f).toInt() }
              ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(280)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)))
                .togetherWith(
                  androidx.compose.animation.slideOutHorizontally(
                    animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> (-fullWidth * 0.25f).toInt() }
                  ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(220)) + androidx.compose.animation.scaleOut(targetScale = 0.96f, animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                )
            } else {
              (androidx.compose.animation.slideInHorizontally(
                animationSpec = androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> (-fullWidth * 0.25f).toInt() }
              ) + fadeIn(animationSpec = androidx.compose.animation.core.tween(280)) + androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = androidx.compose.animation.core.tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)))
                .togetherWith(
                  androidx.compose.animation.slideOutHorizontally(
                    animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> (fullWidth * 0.25f).toInt() }
                  ) + fadeOut(animationSpec = androidx.compose.animation.core.tween(220)) + androidx.compose.animation.scaleOut(targetScale = 0.96f, animationSpec = androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                )
            }
          },
          label = "screen_transition"
        ) { targetIndex ->
          when (targetIndex) {
            0 -> LoveHomeScreen(
              viewModel = viewModel,
              onNavigateToCalendar = { viewModel.setTab(2) },
              onNavigateToGifts = { viewModel.setTab(3) },
              onNavigateToMemories = { viewModel.setTab(1) },
              coupleBoardCard = { HomeCoupleBoardCard(viewModel, onOpen = { showBoard = true }) }
            )
            1 -> MemoriesGridScreen(viewModel = viewModel)
            2 -> CalendarScreen(
              viewModel = viewModel,
              onNavigateToGifts = { viewModel.setTab(3) }
            )
            3 -> GiftScreen(viewModel = viewModel)
            4 -> SettingsScreen(viewModel = viewModel)
            else -> LoveHomeScreen(
              viewModel = viewModel,
              onNavigateToCalendar = { viewModel.setTab(2) },
              onNavigateToGifts = { viewModel.setTab(3) },
              onNavigateToMemories = { viewModel.setTab(1) },
              coupleBoardCard = { HomeCoupleBoardCard(viewModel, onOpen = { showBoard = true }) }
            )
          }
        }
      }

      // Romantic App Opening Entrance Animation
      AnimatedVisibility(
        visible = showAppOpening,
        enter = fadeIn(),
        exit = fadeOut(animationSpec = tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
               androidx.compose.animation.scaleOut(targetScale = 1.05f, animationSpec = tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing))
      ) {
        AppOpeningSplashScreen(
          isEnglish = appLanguage == AppLanguage.EN,
          onFinished = { showAppOpening = false }
        )
      }
    }

    // Romantic Floating Hearts Animation Overlay (Particle System with Milestone Celebration mode)
    FloatingHeartsOverlay(
      trigger = floatingHeartsTrigger,
      isMilestoneCelebration = isMilestoneCelebration
    )

    // Dialogs
    if (showEditCoupleDialog) {
      EditCoupleDialog(
        viewModel = viewModel,
        onDismiss = { viewModel.closeEditCoupleDialog() }
      )
    }

    if (showNotifications) {
      NotificationsSheet(viewModel = viewModel, onDismiss = { viewModel.setShowNotifications(false) })
    }

    if (showAddReminderDialog) {
      AddReminderDialog(
        isEnglish = appLanguage == AppLanguage.EN,
        onDismiss = { viewModel.closeAddReminderDialog() },
        onConfirm = { title, dateText, note ->
          viewModel.addCustomReminder(title, dateText, note)
        }
      )
    }

    if (showAddMilestoneDialog) {
      AddMilestoneDialog(
        presetPhotos = presetPhotos,
        isEnglish = appLanguage == AppLanguage.EN,
        onDismiss = { viewModel.closeAddMilestoneDialog() },
        onConfirm = { title, dateText, subtitle, catTag, secTag, img, days, important ->
          requestNotificationPermission()
          viewModel.addMilestone(title, dateText, subtitle, catTag, secTag, img, days, important)
        }
      )
    }

    if (showAddChecklistDialog) {
      AddChecklistDialog(
        isEnglish = appLanguage == AppLanguage.EN,
        onDismiss = { viewModel.closeAddChecklistDialog() },
        onConfirm = { text ->
          viewModel.addChecklist(text)
          viewModel.closeAddChecklistDialog()
        }
      )
    }

    if (showAddAnniversaryDialog) {
      AddAnniversaryDateDialog(
        isEnglish = appLanguage == com.example.ui.util.AppLanguage.EN,
        initialDateText = prefilledAnniversaryDate,
        onDismiss = { viewModel.closeAddAnniversaryDialog() },
        onConfirm = { title, dateText, type, description, isAnnual, notificationEnabled, reminderDaysBefore ->
          if (notificationEnabled) requestNotificationPermission()
          viewModel.addAnniversaryDate(title, dateText, type, description, isAnnual, notificationEnabled, reminderDaysBefore)
        }
      )
    }

    if (showAddGiftReminderDialog) {
      AddGiftReminderDialog(
        isEnglish = appLanguage == AppLanguage.EN,
        onDismiss = { viewModel.closeAddGiftReminderDialog() },
        onConfirm = { title, recipient, occasion, dueDateText, estimatedBudget, notes ->
          viewModel.addGiftReminder(title, recipient, occasion, dueDateText, estimatedBudget, notes)
        }
      )
    }

    selectedGiftDetail?.let { gift ->
      GiftDetailDialog(
        gift = gift,
        onDismiss = { viewModel.closeGiftDetail() },
        onToggleFavorite = { viewModel.toggleGiftFavorite(gift) },
        isEnglish = appLanguage == AppLanguage.EN
      )
    }

    if (showVipProposalDetail) {
      VipProposalDialog(
        onDismiss = { viewModel.closeVipProposal() },
        isEnglish = appLanguage == AppLanguage.EN
      )
    }

    if (showLanguageDialog) {
      LanguageSelectionDialog(
        currentLanguage = appLanguage,
        onLanguageSelected = { lang ->
          viewModel.setLanguage(lang)
        },
        onDismiss = { viewModel.closeLanguageDialog() }
      )
    }

    if (showWallpaperDialog) {
      WallpaperPickerDialog(
        language = appLanguage,
        currentWallpaperUrl = selectedWallpaperUrl,
        presetWallpapers = presetWallpapers,
        onApplyWallpaper = { url ->
          viewModel.setWallpaper(url)
        },
        onDismiss = { viewModel.closeWallpaperDialog() }
      )
    }

    // Home's quick "Capture Memory" action now opens the same real device-photo/video +
    // Cloudinary upload dialog the Memories tab's own FAB uses (AddMemoryDialog), instead of
    // the old CaptureMemoryDialog which only accepted a pasted URL or a preset, and saved into
    // a MilestoneEntity rather than the actual shared_memories table the Memories gallery reads.
    if (showMemoryDialog) {
      AddMemoryDialog(
        strings = strings,
        currentLanguage = appLanguage,
        presetPhotos = presetPhotos,
        onDismiss = { viewModel.closeMemoryDialog() },
        onSaveMemory = { title, dateText, photoUri, note, location, media, coverUri, privacyLevel ->
          viewModel.saveSharedMemory(title, dateText, photoUri, note, location, media, coverUri, privacyLevel)
        }
      )
    }

    if (showSetAlarmDialog) {
      SetAlarmReminderDialog(
        initialTitle = alarmDialogPresetTitle,
        initialMessage = alarmDialogPresetMessage,
        reminderId = alarmDialogReminderId,
        onDismiss = { viewModel.closeSetAlarmDialog() },
        onSchedule = { title, message, triggerMillis, reminderId ->
          requestNotificationPermission()
          viewModel.scheduleReminderAlarm(title, message, triggerMillis, reminderId)
          viewModel.closeSetAlarmDialog()
        },
        onTestNow = { title, message ->
          requestNotificationPermission()
          viewModel.testReminderAlarm(title, message)
        },
        isEnglish = appLanguage == AppLanguage.EN
      )
    }

    if (showGuideDialog) {
      UserGuideDialog(
        language = appLanguage,
        onDismiss = { viewModel.closeGuideDialog() },
        onQuickAction = { action ->
          viewModel.closeGuideDialog()
          when (action) {
            com.example.shared.guide.GuideQuickAction.OPEN_HOME -> viewModel.setTab(0)
            com.example.shared.guide.GuideQuickAction.OPEN_PAIRING -> viewModel.openPairingScreen()
            com.example.shared.guide.GuideQuickAction.OPEN_DOSSIER -> { viewModel.setTab(3); viewModel.openPartnerDossierSheet() }
            com.example.shared.guide.GuideQuickAction.OPEN_CALENDAR -> viewModel.setTab(2)
          }
        }
      )
    }

    if (showBadgeShowcaseDialog) {
      MilestoneBadgeShowcaseDialog(viewModel = viewModel, onDismiss = { viewModel.closeBadgeShowcase() })
    }

    selectedBadge?.let { badge ->
      DigitalTrophyRewardDialog(badge = badge, currentLoveDays = loveDays, viewModel = viewModel, onDismiss = { viewModel.selectBadge(null) })
    }

    val showPairingScreen by viewModel.showPairingScreen.collectAsState()
    if (showPairingScreen) {
      com.example.ui.components.AppDialog(
        onDismissRequest = { viewModel.closePairingScreen() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
      ) {
        PairingScreen(viewModel = viewModel, onNavigateBack = { viewModel.closePairingScreen() })
      }
    }

    val showEditProfileDialog by viewModel.showEditProfileDialog.collectAsState()
    val dynamicPresetAvatars by viewModel.presetAvatars.collectAsState()
    if (showEditProfileDialog) {
      EditMyProfileDialog(
        currentUser = cardUser,
        presetAvatars = dynamicPresetAvatars,
        isEnglish = appLanguage == AppLanguage.EN,
        canEditPhoto = true,
        onPhotoPicked = { viewModel.saveLocalAvatar(it, false) },
        onPhotoDiscarded = { viewModel.deleteUnsavedAvatar(it) },
        onDismiss = { viewModel.closeEditProfileDialog() },
        onSave = { name, birth, avatar, gender, bio, clearBirthday -> viewModel.updateMyProfile(name, birth, avatar, gender, bio, clearBirthday) }
      )
    }

    if (showBoard) CoupleBoardHost(viewModel, onDismiss = { showBoard = false })
    val showWidgetStudio by viewModel.showWidgetStudio.collectAsState()
    if (showWidgetStudio) {
      com.example.ui.screens.widget.WidgetStudioSheet(loveDays, boyName, girlName, anniversaryDate, viewModel.nextOccasionSummary(), appLanguage == AppLanguage.EN, viewModel::showToast, viewModel::closeWidgetStudio)
    }

    if (showVipDialog) {
      com.example.ui.components.AppDialog(
        onDismissRequest = { viewModel.setVipDialogVisible(false) },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
      ) {
        androidx.compose.runtime.CompositionLocalProvider(*compositionLocals) {
          PaywallScreen(
            billingManager = com.example.di.AppServiceLocator.billingManager,
            adsManager = com.example.di.AppServiceLocator.adsManager,
            onDismiss = { viewModel.setVipDialogVisible(false) },
            hostActivity = registryOwner as? android.app.Activity
          )
        }
      }
    }
  }
}
}
}
}
