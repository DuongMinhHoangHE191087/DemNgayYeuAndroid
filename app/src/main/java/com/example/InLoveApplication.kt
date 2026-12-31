package com.example

import android.util.Log
import com.app.plugin.MonetizationSdk
import com.app.plugin.app.AppPluginBase
import com.example.billing.VipProductIds
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class InLoveApplication : AppPluginBase(), androidx.work.Configuration.Provider {

    // SyncWorker takes InLoveDao via constructor (Task 6, data-sync-and-real-pairing plan),
    // so WorkManager's default reflection-based factory cannot build it — this is what makes
    // that work instead of crashing the first time SyncWorker.enqueuePeriodic/enqueueImmediate
    // actually runs outside a test.
    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder()
            .setWorkerFactory(
                com.example.data.sync.SyncWorkerFactory(
                    com.example.data.db.AppDatabase.getDatabase(this).inLoveDao()
                )
            )
            .build()

    /** Couple-board push token + widget cache upkeep; null without Firebase or in unit tests. */
    internal var boardAuthSync: com.example.data.board.BoardAuthSync? = null
        private set

    private val isRunningInTest: Boolean by lazy {
        try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (_: Throwable) {
            false
        }
    }

    override fun onCreate() {
        com.example.data.auth.CurrentActivityProvider.register(this)
        // Unit test không khởi tạo Firebase: trên Robolectric, Firebase Sessions ném
        // NameNotFoundException ở thread nền (applicationId không có trong PackageManager giả)
        // và lỗi đó làm hỏng runTest chạy sau. Test nào cần FirebaseApp tự gọi initializeApp.
        // ponytail: nếu sau này có test Firebase thật, dùng Application riêng cho test thay vì bỏ qua ở đây.
        if (isRunningInTest) return

        // Firebase + App Check PHẢI được cài đặt trước khi AppPluginBase.onCreate() chạy:
        // AppPluginBase -> AppPluginManager.initPlugin() tự gọi FirebaseApp.initializeApp()
        // rồi bắn ngay FirHelper.fetchRemoteCf{}/fetchFireStore{} — nếu App Check chưa có
        // provider factory tại thời điểm đó, những request đầu tiên đi không kèm token App
        // Check (mất tác dụng bảo vệ enforcement, nếu bật). Gọi FirebaseApp.initializeApp()
        // hai lần là an toàn (idempotent, và AppPluginManager tự bọc Throwable quanh lần gọi
        // thứ hai của nó).
        FirebaseApp.initializeApp(this)
        installAppCheckProviderFactory()

        // AppServiceLocator (Ads/Billing/SyncCoordinator/NetworkMonitor) phải tồn tại trước khi
        // bất kỳ UI nào hiện ra — trước đây chỉ được initialize lần đầu bên trong
        // InLoveViewModel.init, nghĩa là SyncCoordinator không tồn tại cho tới khi màn hình đầu
        // tiên dựng ViewModel. Enqueue công việc đồng bộ định kỳ ngay sau đó.
        com.example.di.AppServiceLocator.initialize(this)
        com.example.data.sync.SyncWorker.enqueuePeriodic(this)
        installBoardAuthSync()

        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO +
                kotlinx.coroutines.CoroutineExceptionHandler { _, t -> Log.w("InLoveApp", "remote sync bootstrap skipped: ${t.message}") }
        ).launch {
            val lang = com.example.ui.util.LocaleManager.getInitialLanguage(this@InLoveApplication)
            val locale = if (lang == com.example.ui.util.AppLanguage.VI) "vi" else "en"
            val devicePayload = com.example.data.remotesync.DeviceLocaleTimezoneCollector.collect(
                context = this@InLoveApplication,
                languageCode = locale,
            )
            com.example.di.AppServiceLocator.remoteSyncRepository.updateDeviceRegistrationTarget(devicePayload)
            com.example.di.AppServiceLocator.remoteSyncRepository.initialize(devicePayload.countryCode, locale)
        }

        // --- Sao lưu manifest kỷ niệm (T18a): restore xong rồi mới chạy collector ---
        val backupDao = com.example.data.db.AppDatabase.getDatabase(this).inLoveDao()
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO +
                kotlinx.coroutines.CoroutineExceptionHandler { _, t -> Log.e("InLoveApp", "memory backup failed", t) }
        ).launch { com.example.data.media.MemoryBackup(filesDir, noBackupFilesDir, backupDao).run() }
        // --- hết T18a ---

        // --- Đẩy avatar `file:` lên R2 khi bật cờ (T21); cờ tắt thì không làm gì ---
        com.example.data.media.AvatarUploadWorker.watch(this, backupDao)

        try {
            super.onCreate()
        } catch (t: Throwable) {
            Log.e("InLoveApp", "AppPluginBase onCreate failed: ${t.message}")
        }

        // App open ads are shown only by AdsManagerImpl, after the shared rules allow it (full_splash, full_resume).
        // The SDK's own "show on foreground" must stay off, or app open would run outside those rules.
        runCatching { com.app.plugin.ads.AdsHelper.instance.setAutoShowOpenAdOnForeground(false) }

        // Nguồn sự thật duy nhất cho Product ID billing: VipProductIds (khớp BillingManager,
        // billing client THẬT duy nhất chạy purchase flow). MonetizationSdk/IapHelper phía
        // appplugin chỉ dùng các ID này để đồng bộ Entitlements (tắt quảng cáo cho VIP), không
        // tự chạy một luồng mua hàng song song — xem VipProductIds.kt để biết chi tiết.
        // Third-party SDK: a failure here must degrade to "no ads", not kill the process at launch.
        try {
            val report = MonetizationSdk.configure(this) {
                // Off: InLove is not a game, has no backend training/BigQuery pipeline deployed
                // for this brain (per appplugin's own docs), and AdsManagerImpl's explicit 30s
                // interstitial interval cap is already the real, auditable gate. Re-enabling later
                // must follow the SDK's own staged rollout (5% -> 20% -> 100%, >=2 weeks per step
                // with a holdout comparison, appplugin/DOC/38_INTEGRATION_GUIDE.md:126-144) — the
                // value below is left in place as a starting point for that, not a live setting.
                brainEnabled = false
                brainRolloutFraction = 0.05
                childDirected = false
                underAgeOfConsent = false

                inappProducts = listOf(VipProductIds.LIFETIME)
                subsProducts = listOf(VipProductIds.MONTHLY, VipProductIds.YEARLY)
                removeAdsProducts = setOf(VipProductIds.MONTHLY, VipProductIds.YEARLY, VipProductIds.LIFETIME)
                removeAdsMasks = VipProductIds.ALL.associateWith { com.app.plugin.ads.RemoveAdsMask.ALL }
            }
            Log.i("InLoveApp", "MonetizationSdk initialized:\n${report.describe()}")
        } catch (t: Throwable) {
            Log.e("InLoveApp", "MonetizationSdk configure failed: ${t.message}")
        }
    }

    private fun installBoardAuthSync() {
        if (FirebaseApp.getApps(this).isEmpty()) return
        val cache = com.example.di.BoardServiceLocator.widgetCache(this)
        val sync = com.example.data.board.BoardAuthSync(
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO),
            register = { uid ->
                val token = com.google.firebase.messaging.FirebaseMessaging.getInstance().token.await()
                com.example.di.BoardServiceLocator.registrar(this).register(uid, token)
            },
            deleteToken = { com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken().await() },
            clearCache = { cache.clear(it) },
            refreshWidget = { com.example.widget.CoupleBoardWidgetProvider.refresh(this) },
            cachedRelId = { cache.read()?.relId },
        )
        boardAuthSync = sync
        com.google.firebase.auth.FirebaseAuth.getInstance().addAuthStateListener { sync.onAuth(it.currentUser?.uid) }
    }

    private fun installAppCheckProviderFactory() {
        val appCheck = FirebaseAppCheck.getInstance()
        if (BuildConfig.DEBUG) {
            try {
                // Use reflection to load DebugAppCheckProviderFactory safely
                // because firebase-appcheck-debug is a debugImplementation dependency
                val debugFactoryClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                val getInstanceMethod = debugFactoryClass.getMethod("getInstance")
                val debugFactory = getInstanceMethod.invoke(null) as AppCheckProviderFactory
                appCheck.installAppCheckProviderFactory(debugFactory)
                Log.d("InLoveApp", "Firebase App Check initialized with DebugAppCheckProviderFactory")
            } catch (e: Throwable) {
                Log.w("InLoveApp", "Could not initialize DebugAppCheckProviderFactory: ${e.message}")
            }
        } else {
            try {
                // Use reflection to load PlayIntegrityAppCheckProviderFactory safely
                val integrityFactoryClass = Class.forName("com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory")
                val getInstanceMethod = integrityFactoryClass.getMethod("getInstance")
                val integrityFactory = getInstanceMethod.invoke(null) as AppCheckProviderFactory
                appCheck.installAppCheckProviderFactory(integrityFactory)
                Log.i("InLoveApp", "Firebase App Check initialized with PlayIntegrityAppCheckProviderFactory")
            } catch (e: Throwable) {
                Log.w("InLoveApp", "Could not initialize PlayIntegrityAppCheckProviderFactory: ${e.message}")
            }
        }
    }
}
