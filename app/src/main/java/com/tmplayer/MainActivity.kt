package com.tmplayer

import com.tmplayer.ui.components.ToastKind
import com.tmplayer.ui.components.TopMessageHost
import androidx.compose.ui.zIndex
import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.onFocusChanged
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.key
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tmplayer.data.HomeRows
import com.tmplayer.data.AndroidPaths
import com.tmplayer.data.AndroidTransferNotifier
import com.tmplayer.data.AuthState
import com.tmplayer.data.LegacyDownloads
import com.tmplayer.data.LocalDownloads
import com.tmplayer.i18n.L
import com.tmplayer.ui.components.pageBackScale
import com.tmplayer.i18n.Translator
import com.tmplayer.platform.CoalescingTransferNotifier
import com.tmplayer.data.CacheShelf
import com.tmplayer.data.ChatKind
import com.tmplayer.data.ChatSummary
import com.tmplayer.data.DiskSpace
import com.tmplayer.data.AppLockSession
import com.tmplayer.data.FormFactor
import com.tmplayer.data.CopyHandoff
import com.tmplayer.data.MediaItem
import com.tmplayer.data.LowStorageOffers
import com.tmplayer.data.RoomOnDisk
import com.tmplayer.data.LocalFileAvailability
import com.tmplayer.data.NetworkMonitor
import com.tmplayer.data.OfflineDownloads
import com.tmplayer.data.restore
import com.tmplayer.data.NetworkStatus
import com.tmplayer.data.ResumeRecord
import com.tmplayer.data.CrashReports
import com.tmplayer.data.SettingsStore
import com.tmplayer.data.SupportReminder
import com.tmplayer.data.WatchedRecord
import com.tmplayer.data.WatchedStore
import com.tmplayer.data.WatchNextPublisher
import com.tmplayer.data.TvChannelsPublisher
import com.tmplayer.data.SizeFilter
import com.tmplayer.data.Td
import com.tmplayer.data.start
import com.tmplayer.data.UpdateState
import com.tmplayer.data.UpdateScheduler
import com.tmplayer.data.Updates
import com.tmplayer.data.release
import com.tmplayer.data.updateScheduler
import com.tmplayer.player.PlayerActivity
import com.tmplayer.ui.i18n.LocalStrings
import com.tmplayer.ui.theme.LocalDarkTheme
import com.tmplayer.ui.theme.Tone
import androidx.compose.ui.graphics.toArgb
import com.tmplayer.ui.theme.Tv
import com.tmplayer.ui.auth.LoginScreen
import com.tmplayer.ui.browse.BrowseScreen
import com.tmplayer.ui.browse.TouchChrome
import com.tmplayer.ui.browse.onChatsPage
import com.tmplayer.ui.browse.TouchNav
import com.tmplayer.ui.browse.TouchNavHost
import com.tmplayer.ui.browse.TouchPage
import com.tmplayer.ui.browse.TouchRoutes
import com.tmplayer.ui.browse.LocalTouchPageKey
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.CompositionLocalProvider
import com.tmplayer.ui.components.noteTouchOrigin
import com.tmplayer.ui.components.tvReachRoot
import com.tmplayer.ui.theme.Motion
import com.tmplayer.ui.theme.rememberReducedMotion
import com.tmplayer.ui.browse.KeyPresses
import com.tmplayer.ui.browse.TvBrowseHint
import com.tmplayer.ui.browse.BrowseSection
import com.tmplayer.ui.browse.BrowseTab
import com.tmplayer.ui.browse.HomeViewModel
import com.tmplayer.ui.lock.PinPad
import com.tmplayer.ui.lock.PinPurpose
import com.tmplayer.ui.browse.SeriesWatch
import com.tmplayer.ui.browse.rememberHomeRows
import com.tmplayer.ui.browse.HomeLaunch
import com.tmplayer.ui.browse.TvHomeChannels
import com.tmplayer.data.HomeRow
import com.tmplayer.ui.browse.ChatListViewModel
import com.tmplayer.ui.browse.MediaGridScreen
import com.tmplayer.ui.components.TvConfirm
import com.tmplayer.ui.settings.TickRow
import com.tmplayer.ui.downloads.DownloadsScreen
import com.tmplayer.ui.components.UiState
import com.tmplayer.ui.components.ConnectionNotice
import com.tmplayer.ui.components.ConnectionStatus
import com.tmplayer.ui.components.tvPillSlot
import com.tmplayer.ui.components.rememberToast
import com.tmplayer.ui.onboarding.Setup
import com.tmplayer.ui.onboarding.TourOnly
import com.tmplayer.ui.update.UpdateDialog
import com.tmplayer.ui.update.LinkQrDialog
import com.tmplayer.ui.update.openLink
import com.tmplayer.ui.settings.AboutScreen
import com.tmplayer.ui.settings.SettingsPage
import com.tmplayer.ui.settings.SettingsScreen
import com.tmplayer.ui.settings.CoffeeDialog
import com.tmplayer.ui.settings.LanguageDialog
import com.tmplayer.ui.settings.LanguageNoticeCard
import com.tmplayer.ui.onboarding.TipsCard
import com.tmplayer.ui.settings.LayoutNudgeHost
import com.tmplayer.ui.settings.WhatsNewDialog
import com.tmplayer.ui.i18n.rememberLanguageNotice
import com.tmplayer.ui.i18n.rememberWhatsNew
import com.tmplayer.data.WhatsNew
import com.tmplayer.data.AppLocales
import com.tmplayer.ui.settings.SupportDialog
import com.tmplayer.ui.theme.TMPlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import com.tmplayer.data.guardedLifecycleScope as lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The mandatory chat choice's picker ([com.tmplayer.data.ChatsGate]) keeps its view model under
 * this run (counting down by one for each time the gate is answered), apart from every opening
 * from Settings, so a rotation mid-choice keeps the ticks and a later sign in starts clean.
 */
private const val GATE_RUN = -1

/**
 * How long getting a video ready may take before the app says so.
 *
 * Long enough that the usual case, where everything asked for is already in TDLib's database and
 * the player is up almost at once, passes in silence. Short enough that a slow one is explained
 * before the viewer has decided their press was missed.
 */


/** Where the user is. Deliberately three screens deep and no more. */
internal sealed interface Screen {
    data object Chats : Screen
    data class Media(val chat: ChatSummary) : Screen
    data object Settings : Screen
    data object Downloads : Screen
    data object About : Screen

    /** The Add chats picker (HX27), a full screen of its own over whatever opened it. */
    data object AddChats : Screen
}

/**
 * Saves which screen is open across a rotation or a process death.
 *
 * [Media] carries a whole [ChatSummary], which is not parcelable and holds a blurred preview nobody
 * needs restored, so only the fields the media screen actually reads are written down and the row
 * is rebuilt from them. The picture reappears the moment the chat list lands.
 */
internal val ScreenSaver = listSaver<Screen, Any>(
    save = { screen ->
        when (screen) {
            is Screen.Chats -> listOf(SCREEN_CHATS)
            is Screen.Settings -> listOf(SCREEN_SETTINGS)
            is Screen.Downloads -> listOf(SCREEN_DOWNLOADS)
            is Screen.About -> listOf(SCREEN_ABOUT)
            is Screen.AddChats -> listOf(SCREEN_ADD_CHATS)
            is Screen.Media -> listOf(
                SCREEN_MEDIA,
                screen.chat.id,
                screen.chat.title,
                screen.chat.photoFileId,
                screen.chat.kind.name,
            )
        }
    },
    restore = { saved ->
        when (saved.firstOrNull()) {
            SCREEN_MEDIA -> Screen.Media(
                ChatSummary(
                    id = saved[1] as Long,
                    title = saved[2] as String,
                    miniThumbnail = null,
                    photoFileId = saved[3] as Int,
                    kind = ChatKind.valueOf(saved[4] as String),
                ),
            )
            SCREEN_SETTINGS -> Screen.Settings
            SCREEN_DOWNLOADS -> Screen.Downloads
            SCREEN_ABOUT -> Screen.About
            SCREEN_ADD_CHATS -> Screen.AddChats
            else -> Screen.Chats
        }
    },
)

/** The last window ground the shell drew, for the next launch to paint before its first frame (WP-44). */
private const val LAUNCH_PREFS = "launch"
private const val LAUNCH_GROUND = "ground"

private const val SCREEN_CHATS = "chats"
private const val SCREEN_MEDIA = "media"
private const val SCREEN_SETTINGS = "settings"
private const val SCREEN_DOWNLOADS = "downloads"
private const val SCREEN_ABOUT = "about"
private const val SCREEN_ADD_CHATS = "add_chats"

/** The phone's screens as the bar and its transitions see them. */
private object TouchScreens {
    /** A screen's key: what its saved state and its say over the bar are kept under. */
    fun key(screen: Screen): String = when (screen) {
        is Screen.Chats -> SCREEN_CHATS
        is Screen.Media -> SCREEN_MEDIA
        is Screen.Settings -> SCREEN_SETTINGS
        is Screen.Downloads -> SCREEN_DOWNLOADS
        is Screen.About -> SCREEN_ABOUT
        is Screen.AddChats -> SCREEN_ADD_CHATS
    }

    /**
     * Where a screen stands along the bar, left to right, for which way the next one slides in:
     * Home, Chats, Search, then the picture's pages. Null for a chat, Settings, About and the Add chats picker, which
     * are not places on the bar: a chat and About change without a slide, and Settings is pushed
     * over whatever opened it ([isPushed]).
     */
    fun order(screen: Screen, tab: BrowseSection?): Int? = when (screen) {
        is Screen.Chats -> when {
            tab == null || tab.isHome -> 0
            tab.onChatsPage -> 1
            else -> 3
        }
        is Screen.Downloads -> 3
        is Screen.Settings, is Screen.Media, is Screen.About, is Screen.AddChats -> null
    }

    /**
     * Settings, which the picture's popover opens as a screen of its own rather than a tab: it
     * comes in from the end and goes back out towards it, the way a pushed screen does, and no
     * swipe leads into it.
     */
    fun isPushed(screen: Screen): Boolean = screen is Screen.Settings

    /** How far a screen slides in as it fades: a twelfth of the width, as the browser's pages do. */
    const val SLIDE_PART = 12

    /** How far a pushed screen slides as it comes in, and the one under it as it goes: Material's shared axis. */
    const val PUSH_PART = 10
}

/**
 * A video that will not fit, and what the device is holding that the viewer could do something
 * about.
 *
 * The only prompt on this path. Making room does not ask: the watch cache is one video nobody chose
 * to keep, so it goes without a word, and downloads that are not cache are never touched. This
 * covers the case where even emptying the cache is not enough, which has no "do it" answer:
 * [reclaimBytes] is what is sitting in downloads, and the way out is the screen where those are
 * deleted by hand.
 */
private data class RoomPrompt(
    val item: MediaItem,
    val reclaimBytes: Long,
    val shortfallBytes: Long,
    val chatTitle: String,
    /** While streaming is on Keep video and the video would stream, so the message names Save space. */
    val lowStorageOff: Boolean = false,
)

class MainActivity : FragmentActivity() {

    // The TV resources follow the app's layout, not only the system's UI mode (HX78).
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        FormFactor.uiModeOverride(newBase)?.let { wanted ->
            runCatching { applyOverrideConfiguration(wanted) }
                .onFailure { com.tmplayer.platform.Logger.w("tm-form", "ui mode override failed", it) }
            forcedTv = FormFactor.isTv(newBase)
        }
    }

    /** The TV layout on a device the system does not call a TV: a box, or a tablet set to TV (HX78). */
    private var forcedTv = false

    override fun onCreate(savedInstanceState: Bundle?) {
        com.tmplayer.platform.Logger.i(
            "tm-form",
            "MainActivity ui mode type=${resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK}",
        )
        // The TV layout is drawn for a landscape screen; a phone or tablet set to it turns to one.
        if (forcedTv) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        // Asked for rather than inherited. API 35 and above draws behind the bars anyway, but the
        // stick and half the phones this runs on are older, so this makes the two the same
        // everywhere. Every screen already handles its own insets.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // `--ez lowend true` on a debug build: the low-end device verdict, short of memory and of
        // storage, so the setup step, the Settings card and the hint can be seen anywhere (CP68).
        if (BuildConfig.DEBUG && intent?.hasExtra("lowend") == true) {
            com.tmplayer.data.DeviceFitOverride.forced =
                if (intent.getBooleanExtra("lowend", false)) com.tmplayer.data.DeviceFit(true, true) else null
            if (intent.getBooleanExtra("devicehint", false)) com.tmplayer.data.DeviceFitHint.raise()
        }
        // `--ez fakechats true` on a debug build: the Add chats picker over 3,000 fake chats (HX76).
        if (BuildConfig.DEBUG && intent?.hasExtra("fakechats") == true) {
            com.tmplayer.ui.browse.DebugFakeChats.on = intent.getBooleanExtra("fakechats", false)
        }
        Td.start(this)
        // A PIN profile stays out of the recents screen (HX88).
        com.tmplayer.ui.profiles.SecureWindow.follow(this)
        // A debug or promo build can force the support card on, to check it by eye:
        // `adb shell am start -n com.tmplayer/.MainActivity --ez support_reminder true`.
        if (BuildConfig.DEBUG && intent?.getBooleanExtra(EXTRA_SUPPORT_REMINDER, false) == true) {
            SupportReminder.forced = true
        }
        // `--ei support_rung 2` forces the second rung's card, and so on (1 to 3).
        if (BuildConfig.DEBUG) {
            intent?.getIntExtra(EXTRA_SUPPORT_RUNG, 0)?.takeIf { it > 0 }?.let { SupportReminder.forcedRung = it }
        }
        // Debug builds only; R8 drops these from a release, where BuildConfig.DEBUG is false.
        if (BuildConfig.DEBUG) {
            debugCrashAtStart = intent?.getBooleanExtra(EXTRA_CRASH_AT_START, false) == true
            debugHangSeconds = intent?.getIntExtra(EXTRA_DEBUG_ANR, 0) ?: 0
            if (intent?.getBooleanExtra(EXTRA_DEBUG_NATIVE_CRASH, false) == true) {
                // A moment after the first frame, so the crash is the running app's and not the
                // launch's. SIGSEGV through debuggerd, as a real native crash goes, which leaves
                // a tombstone and an exit of REASON_CRASH_NATIVE in Android's list.
                window.decorView.postDelayed({ android.os.Process.sendSignal(android.os.Process.myPid(), 11) }, 3_000)
            }
        }
        noteRequestedScreen(intent)
        // The retired mini player switch (T12): an old stored value is dropped, never read.
        lifecycleScope.launch { runCatching { SettingsStore(this@MainActivity).dropRetiredMiniPlayer() } }
        // The window's ground from the theme the viewer chose, before the first frame (WP-44): the launch
        // resource follows the system's night mode only, so a dark choice under a light system (or the
        // reverse) flashed the wrong colour for a few frames. Mirrored from the shell's own ground below,
        // one synchronous read of a small file. A television paints its own ground and keeps none.
        if (!FormFactor.isTv(this)) {
            val ground = getSharedPreferences(LAUNCH_PREFS, MODE_PRIVATE).getInt(LAUNCH_GROUND, 0)
            if (ground != 0) window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(ground))
        }
        setContent {
            TMPlayerTheme {
                // Shared screens (a video's copies) open their sheets as the phone's own sheet.
                androidx.compose.runtime.CompositionLocalProvider(
                    com.tmplayer.ui.components.LocalSheetHost provides com.tmplayer.ui.components.PhoneSheetHost,
                ) {
                    // Where each tap lands, for a page it opens to grow out of (see PageMotion).
                    // On a TV, banners and lines with buttons are reached from the screen's edge (HX22).
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().noteTouchOrigin().tvReachRoot()) {
                        // What sits over the gate shows only while the open profile's shell does (HX88).
                        val shellShown = com.tmplayer.ui.lock.profileShellShown(
                            androidx.compose.runtime.remember { com.tmplayer.ui.profiles.AndroidProfiles.flow(this@MainActivity) },
                        )
                        // The last runs crashed as they started: the question alone, then the shell.
                        val holding by CrashReports.holdShell.collectAsStateWithLifecycle()
                        // On a remote, a list keeps still while the focused item is in full view.
                        com.tmplayer.ui.components.StillWhenVisible(enabled = !com.tmplayer.ui.components.isTouch()) {
                            // Trailers play in the app's own full screen player (TRAILERS-PLAN T3), from every detail page.
                            // The profiles (HX88): Who's watching? at launch with two or more, the
                            // shell keyed on the open profile. One profile: Root as it always was.
                            // Trailers, offline downloads and title reports inside the profiles, keyed
                            // on the open profile like the shell: a switch or a lock closes them, and
                            // nothing of one profile is drawn over the PIN pad or the next profile.
                            if (holding) StartupCrashQuestion() else ProfilesRoot {
                                com.tmplayer.ui.trailer.TrailerPlayerRoot {
                                    com.tmplayer.ui.browse.OfflineDownloadsHost { Root() }
                                }
                            }
                            // Once per safe start, over the shell, after any crash question is answered.
                            if (!holding) SafeModeNotice()
                        }
                        // Messages at the top, clear of the floating bar and the buttons at the foot.
                        TopMessageHost(suppressed = !shellShown)
                        // The layout nudge (HX78), over every screen: a box shown the touch layout
                        // meets it on the sign in screen already.
                        LayoutNudgeHost()
                        // "Wrong title?" and the question after a rename (N1): one place, over every
                        // screen, so it outlives the page whose rename asked it.
                        // Over everything as before, but only while the open profile's shell is
                        // what shows (HX88): never over its PIN or the picker, and keyed on the open
                        // profile, so a report never carries over a switch. One profile: as before.
                        if (shellShown) {
                            val openFolder by com.tmplayer.data.Accounts.activeFolder.collectAsStateWithLifecycle()
                            androidx.compose.runtime.key(openFolder) {
                                com.tmplayer.ui.components.TitleReportHost(tvPanel = { st, actions -> com.tmplayer.ui.components.TitleReportTvPanel(st, actions) })
                            }
                        }
                    }
                }
            }
        }
        if (savedInstanceState == null) playFromHomeScreen(intent)
    }

    /**
     * An entry picked in the home screen's "Play next" row (see [WatchNextPublisher]), or a video's
     * card on one of the app's own channels ([TvChannelsPublisher]), opens the
     * player straight away, over the app as it was. The intent's action is cleared once acted on,
     * so recreating the activity does not play it again.
     */
    @SuppressLint("UnsafeOptInUsageError")
    private fun playFromHomeScreen(intent: Intent?) {
        // A folded show's card on one of the app's own home screen channels: its page on Home.
        TvChannelsPublisher.showFrom(intent)?.let { show ->
            intent?.action = Intent.ACTION_MAIN
            lifecycleScope.launch {
                if (!com.tmplayer.data.KidsLock.allows(com.tmplayer.data.ChatGate.awaitReady(), show.chatId)) return@launch
                HomeLaunch.show.value = show
            }
            return
        }
        val video = WatchNextPublisher.videoFrom(intent) ?: return
        intent?.action = Intent.ACTION_MAIN
        // An entry published before the kids lock went on (CP57) still names its chat; one the
        // lock leaves out opens the app instead of the video.
        lifecycleScope.launch {
            // The app lock that asks when the app opens: a tap on the widget (or a Play next entry)
            // that was drawn before the lock went on must not open a video past it. The app opens on
            // its lock instead, and the next tap, from a widget now drawn locked, goes through it.
            val lock = runCatching { SettingsStore(this@MainActivity).appLock.first() }.getOrNull()
            if (lock?.onOpen == true && !AppLockSession.unlocked.value) return@launch
            if (!com.tmplayer.data.KidsLock.allows(com.tmplayer.data.ChatGate.awaitReady(), video.chatId)) return@launch
            // Known gone from Telegram this session (HX21) and not downloaded: the app says so
            // rather than opening a player that can only fail. The row itself goes with the entry.
            com.tmplayer.data.GoneVideos.reasonFor(video.chatId, video.messageId)?.let { reason ->
                val downloaded = withContext(Dispatchers.IO) {
                    runCatching { LocalDownloads.videoFor(SettingsStore(this@MainActivity), video.chatId, video.messageId) }.getOrNull()
                } != null
                if (!downloaded) {
                    com.tmplayer.ui.components.showMessage(this@MainActivity, com.tmplayer.data.GoneVideos.openMessage(reason))
                    return@launch
                }
            }
            startActivity(PlayerActivity.intent(this@MainActivity, video.toMediaItem(), video.chatTitle))
        }
    }

    /**
     * A language picked on Android's own page for this app (Android 13 and later) while it was in
     * the background becomes the in-app choice. See [AppLocales].
     */
    /** The player has the screen now; its own loader takes over from the press's spinner. */
    override fun onStop() {
        super.onStop()
        com.tmplayer.ui.components.PlayPress.end()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        lastInputAt = android.os.SystemClock.elapsedRealtime()
    }

    override fun onResume() {
        super.onResume()
        // Back from the player (or never left): no press of Play is still on its way.
        com.tmplayer.ui.components.PlayPress.end()
        lifecycleScope.launch {
            val store = SettingsStore(this@MainActivity)
            runCatching { AppLocales.adopt(this@MainActivity, store.language.first())?.let { store.setLanguage(it) } }
        }
    }

    /**
     * The debug-only hang (CP102d): the first key or touch after a start with the debug_anr extra
     * puts the main thread to sleep for that many seconds while the input waits, which is what
     * Android counts as not responding. Choose "Close app" in its dialog so the exit is recorded
     * as an ANR. Never in a release build.
     */
    private fun debugHangOnInput(down: Boolean) {
        if (!BuildConfig.DEBUG || !down || debugHangSeconds <= 0) return
        val seconds = debugHangSeconds
        debugHangSeconds = 0
        Thread.sleep(seconds * 1_000L)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        debugHangOnInput(event.action == android.view.KeyEvent.ACTION_DOWN)
        // A remote on the touch layout: offer the TV one (HX78). The key still goes through.
        runCatching { com.tmplayer.ui.settings.LayoutNudge.onKey(this, event) }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        debugHangOnInput(event.actionMasked == android.view.MotionEvent.ACTION_DOWN)
        runCatching { com.tmplayer.ui.settings.LayoutNudge.onTouch(this, event) }
        return super.dispatchTouchEvent(event)
    }

    /**
     * Esc on a keyboard plugged into a tablet or a phone is Back, as it is in every other app with
     * a keyboard: it closes a sheet, a search or a page the way the back gesture does. Only when
     * nothing on screen took the key first (these run after the views had it), and not on a
     * television, whose remote has a Back of its own.
     */
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (SearchKeyGuard.swallows(keyCode)) return true
        if (keyCode == android.view.KeyEvent.KEYCODE_ESCAPE && !FormFactor.isTv(this)) {
            event.startTracking()
            return true
        }
        // Ctrl+A in a chat's grid ticks every video it has loaded (a tablet or Chromebook keyboard, as
        // on the desktop). Not in a text field: the field has focus and takes the key before it comes here.
        if (keyCode == android.view.KeyEvent.KEYCODE_A && event.isCtrlPressed && !FormFactor.isTv(this) &&
            com.tmplayer.ui.browse.GridKeys.askSelectAll()
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (SearchKeyGuard.swallows(keyCode)) return true
        // The remote's Menu key, when no screen took it (a tile's actions do, so does the bar). On a
        // television with the bar on screen it opens the account's menu for every profile count (WP-02:
        // an empty Home, the carousel's background, a page where nothing claims Menu), the picker being
        // a button of it. Where no bar is shown (Settings, a phone) it is the profiles, with two or
        // more on this device (HX88); one profile: the key does what it always did.
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            val flow = com.tmplayer.ui.profiles.AndroidProfiles.flow(this)
            val free = flow == null || (flow.entered && !flow.asked)
            if (free && com.tmplayer.ui.browse.TvBarSignals.askAccountMenu()) return true
            if (flow != null && com.tmplayer.data.ProfilePicker.atLaunch(flow.switcher.profiles.value) && flow.entered && !flow.asked) {
                flow.ask()
                return true
            }
        }
        if (keyCode == android.view.KeyEvent.KEYCODE_ESCAPE && !FormFactor.isTv(this)) {
            if (event.isTracking && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    /**
     * The activity is `singleTask`, so a second launch arrives here rather than as a new instance.
     *
     * Pressing a download's notification while the app is already open is that case, and the new
     * intent is what says which screen it is asking for.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        noteRequestedScreen(intent)
        playFromHomeScreen(intent)
    }

    private fun noteRequestedScreen(intent: Intent?) {
        // A t.me or tg:// link another app handed over, TMPlayer picked from the chooser (CP79):
        // the window's link flow opens it once signed in. Taken off the intent, so a rotation
        // does not open it again.
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.toString()?.let(com.tmplayer.data.TelegramLinks::parse)?.let { link ->
                com.tmplayer.ui.browse.LinkRequests.ask(link)
                intent.data = null
                intent.action = Intent.ACTION_MAIN
            }
        }
        // A link shared to TMPlayer (WP-42): the first Telegram link in the text goes to the link flow; a
        // text with none is answered with what TMPlayer opens. Taken off the intent like a VIEW.
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().take(MAX_SHARED_TEXT)
            val link = com.tmplayer.data.TelegramLinks.find(shared)
            if (link != null) {
                com.tmplayer.ui.browse.LinkRequests.ask(link)
            } else {
                com.tmplayer.ui.components.showMessage(this, L.linkShareNotALink)
            }
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.action = Intent.ACTION_MAIN
        }
        // A new videos notification: the chat it is about, or the list (0). Taken off the intent,
        // so a rotation does not open it again.
        if (intent?.hasExtra(com.tmplayer.data.BackgroundChecks.EXTRA_OPEN_CHAT) == true) {
            requestedChat.value = intent.getLongExtra(com.tmplayer.data.BackgroundChecks.EXTRA_OPEN_CHAT, 0L)
            intent.removeExtra(com.tmplayer.data.BackgroundChecks.EXTRA_OPEN_CHAT)
        }
        val asked = intent?.getStringExtra(EXTRA_OPEN) ?: return
        // The sponsor reminder: the Buy Me a Coffee window, once the shell is free for it.
        if (asked == com.tmplayer.data.BackgroundChecks.OPEN_SUPPORT) {
            intent.removeExtra(EXTRA_OPEN)
            SupportReminder.requestOpen()
            return
        }
        requestedScreen.value = asked
    }

    companion object {
        /** When the last key or touch reached the app, for Home's auto-refresh to stop when idle. */
        @Volatile
        var lastInputAt = 0L
            private set

        /** Which screen a launch is asking for, when it is asking for one. */
        const val EXTRA_OPEN = "com.tmplayer.extra.OPEN"

        /** A shared text longer than this is cut before it is searched for a link: nothing outside is trusted to be small. */
        private const val MAX_SHARED_TEXT = 8_000

        /** Debug and promo builds only: show the support card now. See [SupportReminder.forced]. */
        const val EXTRA_SUPPORT_REMINDER = "support_reminder"

        /** Debug and promo builds only: `--ei support_rung N` shows rung N's card (1 to 3). */
        const val EXTRA_SUPPORT_RUNG = "support_rung"

        /**
         * Debug and promo builds only, for the crash questions (CP102c):
         * `adb shell am start -n com.tmplayer/.MainActivity --ez crash_at_start true` makes the
         * shell throw as it is first composed. Leave it off the next start to see the shell again.
         */
        const val EXTRA_CRASH_AT_START = "crash_at_start"

        /** Whether this start was asked to crash in the shell. See [EXTRA_CRASH_AT_START]. */
        @Volatile
        internal var debugCrashAtStart = false

        /**
         * Debug and promo builds only, for the ANR question (CP102d): `--ei debug_anr 10` hangs the
         * main thread for 10 s on the next key or touch. See [debugHangOnInput].
         */
        const val EXTRA_DEBUG_ANR = "debug_anr"

        /** Seconds the next key or touch hangs the main thread for, from [EXTRA_DEBUG_ANR]. */
        private var debugHangSeconds = 0

        /**
         * Debug and promo builds only, for the native crash question (CP102d):
         * `--ez debug_native_crash true` sends the app a SIGSEGV three seconds after it opens.
         */
        const val EXTRA_DEBUG_NATIVE_CRASH = "debug_native_crash"

        const val OPEN_DOWNLOADS = SCREEN_DOWNLOADS

        /** Downloads with Free up space already up: the player's "Not enough space" button. */
        const val OPEN_FREE_UP_SPACE = "free_up_space"

        /**
         * The ask, waiting to be read by the composition.
         *
         * A flow rather than the intent itself, because the composable that owns the current
         * screen cannot see the activity's intent. Must be cleared once acted on: left set, a
         * rotation would send the viewer back to Downloads every time they turned the phone.
         */
        internal val requestedScreen = MutableStateFlow<String?>(null)

        /** The chat a new videos notification asks for (0: the chat list), until it is opened. */
        internal val requestedChat = MutableStateFlow<Long?>(null)
    }
}

/**
 * Where the chat list and Home keep their view models: the process, not the activity.
 *
 * Both hold what Telegram took seconds to answer, and neither has anything to do with which
 * activity instance draws it. Owned by the activity they died with it whenever the system finished
 * the activity behind the player, so Back from a video opened on a skeleton and the first-visit
 * tip. A sign out still empties them, through the auth effect in [Root].
 */
private object ShellViewModels : ViewModelStoreOwner {
    private var profile: String? = null
    private var store = ViewModelStore()

    /**
     * The open profile's (HX88): a switch clears the last profile's view models, so the chat list
     * and Home are built again for the profile the shell is now keyed on, never shown from the
     * last one's memory.
     */
    override val viewModelStore: ViewModelStore
        get() = synchronized(this) {
            val now = com.tmplayer.data.Accounts.active.id
            if (profile != null && profile != now) {
                store.clear()
                store = ViewModelStore()
            }
            profile = now
            store
        }
}

/**
 * [content] behind the profiles (HX88, [com.tmplayer.ui.lock.ProfilesGate]): the picker at launch
 * with two profiles or more, and the shell keyed on the open profile. With one, nothing changes.
 */
@Composable
private fun ProfilesRoot(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val flow = remember { com.tmplayer.ui.profiles.AndroidProfiles.flow(context) }
    val auth by Td.auth.collectAsStateWithLifecycle()
    com.tmplayer.ui.lock.ProfilesGate(
        flow,
        signInStep = Setup.isSignInStep(auth),
        sendLogs = { com.tmplayer.ui.settings.SendLogsButton() },
        content = content,
    )
}

@Composable
@SuppressLint("UnsafeOptInUsageError")
private fun Root() {
    // A debug or promo build started with the crash_at_start extra: the shell throws as it is
    // first composed, as 1.27.0's Home did, to try the start-up crash question (CP102c). Twice in
    // a row and the third start asks before building anything.
    if (BuildConfig.DEBUG && MainActivity.debugCrashAtStart) {
        error("Debug crash at start, asked for with crash_at_start")
    }
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth by Td.auth.collectAsStateWithLifecycle()
    val networkStatus by NetworkMonitor.status.collectAsStateWithLifecycle()
    val telegramConnected by Td.connected.collectAsStateWithLifecycle()

    // For now the catalog is the app: the Telegram sign in stays out of the way, and TDLib is
    // reached in the background (Td.start, in onCreate). Nothing of the shell is built here until
    // a session is ready, so no loader and no sign in pane stands in front of the screen.
    if (auth !is AuthState.Ready) {
        val activity = LocalActivity.current
        // The screen is dark: its bars get light icons, whatever the system's own theme is.
        LaunchedEffect(activity) {
            val window = activity?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
        com.tmplayer.ui.cinevo.CinevoHome()
        return
    }

    val settings = remember { SettingsStore(context) }
    // Resume across devices, when turned on: the other devices' places in, this one's out, once
    // Telegram is reachable (ResumeSync).
    LaunchedEffect(telegramConnected) { if (telegramConnected) com.tmplayer.data.ResumeSync.syncSoon(settings) }
    val watchedStore = remember { WatchedStore(context) }

    // The status and gesture bars draw their icons over the app's own background, and
    // `enableEdgeToEdge` decides their colour once at launch from the system setting. The app's
    // own theme can disagree with it, so the icon appearance is kept in step here.
    val dark = LocalDarkTheme.current
    val activity = LocalActivity.current
    LaunchedEffect(dark, activity) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    // The window's own ground, from the theme rather than the launch resource, so what shows
    // behind a screen's edge or during a transition is true black under Pure black too.
    val ground = Tone.background
    LaunchedEffect(ground, activity) {
        // None on a television: the shell's root paints the same ground over the whole window on
        // every frame (the box round the loader below), so the window's own was a second
        // full-screen fill under it, which a TV stick's GPU paid for on each frame of every press.
        if (activity != null && FormFactor.isTv(activity)) {
            activity.window?.setBackgroundDrawable(null)
            return@LaunchedEffect
        }
        activity?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(ground.toArgb()))
        // Kept for the next cold start (onCreate reads it before the first frame).
        activity?.getSharedPreferences(LAUNCH_PREFS, android.content.Context.MODE_PRIVATE)?.edit()?.putInt(LAUNCH_GROUND, ground.toArgb())?.apply()
    }
