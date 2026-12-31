package app.dodora.dodostream.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.dodora.dodostream.core.data.addons.AddonStore
import app.dodora.dodostream.core.data.addons.FoundAddon
import app.dodora.dodostream.core.data.db.JdbcDatabaseDrivers
import app.dodora.dodostream.core.data.db.UserStore
import app.dodora.dodostream.core.data.download.DownloadHost
import app.dodora.dodostream.core.data.download.Downloads
import app.dodora.dodostream.core.data.legacy.LegacyContent
import app.dodora.dodostream.core.data.log.BugLog
import app.dodora.dodostream.core.data.network.createDodoHttpClient
import app.dodora.dodostream.core.data.platform.AppChannel
import app.dodora.dodostream.core.data.platform.Connectivity
import app.dodora.dodostream.core.data.platform.PlatformEnvironment
import app.dodora.dodostream.core.data.profile.ProfileStore
import app.dodora.dodostream.core.data.start.StartSettingsRepository
import app.dodora.dodostream.core.data.sync.SecretBox
import app.dodora.dodostream.core.data.testing.LineUps
import app.dodora.dodostream.core.data.testing.ScriptedAddons
import app.dodora.dodostream.core.data.update.AppInstaller
import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.Manifest
import app.dodora.dodostream.core.model.ProfileId
import app.dodora.dodostream.core.model.profile.Avatar
import app.dodora.dodostream.core.model.profile.AvatarColor
import app.dodora.dodostream.core.model.profile.AvatarSymbol
import app.dodora.dodostream.core.model.streams.GIGABYTE
import app.dodora.dodostream.shared.di.appModule
import app.dodora.dodostream.shared.feature.player.SimulatedPlayerEngine
import app.dodora.dodostream.shared.feature.player.SimulatedStream
import app.dodora.dodostream.shared.launcher.LauncherHost
import app.dodora.dodostream.shared.launcher.LauncherRow
import app.dodora.dodostream.shared.launcher.LauncherRowId
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.setMain
import okio.FileSystem
import okio.IOException
import okio.Path
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** How long a test waits for something, in real time. Long, because a computer of the CI is many times slower; only a failure takes this long. */
const val PATIENCE_MILLIS = 60_000L

/**
 * Runs the real [App] with its real wiring, at real window sizes and without a device. Only the edges are replaced:
 * network, player, connectivity and the window. This is the end-to-end level of the app; a device check covers what
 * only Android can show.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class, DelicateCoilApi::class)
abstract class AppTest {
    /** Back events the app left to the system, which leaves the app. */
    protected var exits = 0
    protected val directory = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "dodo-app-${Random.nextLong()}"
    protected val startFile = directory / "start.json"
    protected val online = MutableStateFlow(true)

    /** False on mobile data. */
    protected val unmetered = MutableStateFlow(true)

    /** Where a phone reaches the app of the test. */
    protected val homeAddress = MutableStateFlow<String?>("127.0.0.1")
    protected lateinit var focusManager: FocusManager
    private lateinit var inputModeManager: InputModeManager
    private var storeJob: Job = SupervisorJob()
    protected var userStore: UserStore? = null
    private val databaseThreads = CountingDispatcher(Dispatchers.IO)
    private val backInput = DirectNavigationEventInput()
    protected val backOwner =
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher =
                NavigationEventDispatcher(onBackCompletedFallback = { exits++ }).apply { addInput(backInput) }
        }

    /** The add-ons of the test, such as [LineUps.normal]. Any other address fails like a missing page. */
    protected open val addons = ScriptedAddons(emptyList())

    protected val window = TestWindow()

    /** The time of day, when it must stand still because a screenshot shows it. */
    protected var stoppedAt: Long? = null

    /** The time the device shows, when it is not the one the app goes by. */
    protected var shownAt: Long? = null

    /** What the player does with an address; any other one plays. */
    protected val videos = mutableMapOf<String, SimulatedStream>()

    /** Every player the app made. */
    protected val engines = mutableListOf<SimulatedPlayerEngine>()

    /** Every request the app sent. A flow states here what it may cost. */
    protected val requests: List<String> get() = addons.requests

    @BeforeTest
    fun setUp() {
        // Collecting with the lifecycle needs a main dispatcher, which the JVM does not have.
        // Without a scheduler of its own a test takes over the clock of the one before it.
        Dispatchers.setMain(UnconfinedTestDispatcher(TestCoroutineScheduler()))
        // Pictures load at once, so a test sees the same frame every time.
        SingletonImageLoader.setUnsafe(
            ImageLoader
                .Builder(PlatformContext.INSTANCE)
                .coroutineContext(Dispatchers.Unconfined)
                .components { add(NoNetwork) }
                .build(),
        )
    }

    @AfterTest
    fun tearDown() {
        // The main dispatcher stays: work that was just cancelled may still have to return to it.
        forgetEverything()
    }

    /** A read that was just cancelled still finishes on its thread, and would write into the directory while it is deleted. */
    private suspend fun closeStore() {
        databaseThreads.awaitIdle()
        userStore?.close()
        databaseThreads.awaitIdle()
    }

    /** Older than everything the app has news about, so most tests see none. */
    protected open val appVersion: String = "0.0.1"

    /** Where the app looks for updates. It does not in most tests. */
    protected open val releasesUrl: String? = null

    /** Without one the app does not offer the service. Most tests do not need it. */
    protected open val traktClientId: String? = null
    protected open val simklClientId: String? = null

    private var scheduler: TestCoroutineScheduler? = null

    /** The clock of the running app. */
    protected fun elapsed(): Long = scheduler?.currentTime ?: 0

    /** The updates the app handed to the system. */
    protected val updated = mutableListOf<String>()
    protected var hasInstaller = true

    /** What the old app (up to 0.12) left on the device. */
    protected var legacy: LegacyContent = LegacyContent.None
    private val installer =
        object : AppInstaller {
            override val directory = this@AppTest.directory / "updates"

            override fun install(file: Path): Boolean {
                if (hasInstaller) updated += file.name
                return hasInstaller
            }
        }

    /** The device of the test as a place for downloads. */
    protected val downloads = TestDownloadHost()

    /** Works like the worker of Android, as long as the app of the test runs. */
    protected inner class TestDownloadHost : DownloadHost {
        private var scope: CoroutineScope? = null
        private var work: Job? = null

        fun begin(io: TestDispatcher) {
            scope = CoroutineScope(SupervisorJob() + io)
        }

        /** Its last steps need the clock of the test, which nobody moves between two apps. */
        fun end() {
            val job = scope?.coroutineContext?.get(Job) ?: return
            job.cancel()
            while (!job.isCompleted) {
                scheduler?.runCurrent()
                Thread.sleep(1)
            }
            scope = null
        }

        /** What is left on the device. */
        var free = 64 * GIGABYTE
        override var isSupported = false
        override val directory = this@AppTest.directory / "downloads"

        /** The files on the device by name, without what is unfinished. */
        val files get() = FileSystem.SYSTEM.listOrNull(directory).orEmpty().map { it.name }.filter { !it.endsWith(".part") }

        /** What has come of files that are not whole yet. */
        val unfinishedBytes
            get() =
                FileSystem.SYSTEM.listOrNull(directory).orEmpty().filter { it.name.endsWith(".part") }.sumOf {
                    FileSystem.SYSTEM.metadata(it).size ?: 0
                }

        override fun freeBytes() = free

        override fun start(
            anyNetwork: Boolean,
            anew: Boolean,
        ) {
            if (anew) work?.cancel()
            work = scope?.launch { GlobalContext.get().get<Downloads>().run() }
        }
    }

    /** The home screen of the TV. No test has one unless it says so. */
    protected val launcher = TestLauncherHost()

    /** Behaves like Android: the first row an app ever shows appears by itself, any other one after a yes. */
    protected class TestLauncherHost : LauncherHost {
        override var isSupported = false

        @Volatile
        var rows: List<LauncherRow> = emptyList()
            private set

        @Volatile
        var visibleRows: Set<LauncherRowId> = emptySet()
            private set

        /** The rows the system asked about. */
        @Volatile
        var questions: List<LauncherRowId> = emptyList()
            private set

        /** What the person answers. */
        var answer = true
        private var hasShownRows = false

        override suspend fun visible() = visibleRows

        override suspend fun show(rows: List<LauncherRow>) {
            this.rows = rows
            val ids = rows.map { it.id }
            visibleRows = visibleRows.filterTo(mutableSetOf()) { it in ids }
            if (!hasShownRows && ids.isNotEmpty()) {
                hasShownRows = true
                visibleRows = setOf(ids.first())
            }
        }

        override suspend fun ask(row: LauncherRowId): Boolean {
            check(rows.any { it.id == row }) { "asked about a row that is not there" }
            questions += row
            if (answer) visibleRows += row
            return answer
        }
    }

    /** The addresses the app opened in the browser. */
    protected val opened = mutableListOf<String>()
    private val browser =
        object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }

    private lateinit var lifecycle: LifecycleRegistry

    /** Another app was in front for a while. */
    protected fun ComposeUiTest.leaveAndReturn() {
        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.RESUMED)
    }

    protected fun ComposeUiTest.moveTo(state: Lifecycle.State) {
        runOnUiThread { lifecycle.currentState = state }
        waitForIdle()
    }

    /** The next app of the test starts as if it was just installed. */
    protected fun forgetEverything() {
        stopKoin()
        runBlocking {
            downloads.end()
            storeJob.cancelAndJoin()
            closeStore()
        }
        FileSystem.SYSTEM.deleteRecursively(directory)
    }

    /** [people] exist before the first start of a test; without them the app opens its setup. */
    protected fun startApp(
        channel: AppChannel,
        people: List<String> = listOf("Mia"),
    ) {
        // Several apps in one test follow each other; the file has one owner at a time.
        downloads.end()
        runBlocking { storeJob.cancelAndJoin() }
        runBlocking { closeStore() }
        storeJob = SupervisorJob()
        val databaseDrivers = JdbcDatabaseDrivers(directory)
        val userStore = UserStore(databaseDrivers, databaseThreads).also { this.userStore = it }
        val scope = CoroutineScope(storeJob + Dispatchers.Unconfined)
        val startSettings = StartSettingsRepository(startFile, scope)
        runBlocking { seed(people, ProfileStore(userStore, startSettings) { NOW_MILLIS }, startSettings, userStore) }
        // On the clock of the test, where the eight seconds of a slow add-on cost nothing.
        val io = StandardTestDispatcher().also { scheduler = it.scheduler }
        downloads.begin(io)
        startKoin {
            modules(
                appModule(
                    environment =
                        PlatformEnvironment(
                            appVersion = appVersion,
                            deviceName = "Living room",
                            deviceModel = "Dodo Box & Co, Android 14",
                            commit = "0dd0c0de",
                            channel = channel,
                            releasesUrl = releasesUrl,
                            traktClientId = traktClientId,
                            simklClientId = simklClientId,
                            // Android says whether a device is a TV; here it is the one that cannot be touched.
                            isTelevision = !downloads.isSupported,
                        ),
                    platformUi = window,
                    bugLog = BugLog(directory / "bug.log", { NOW_MILLIS }),
                    connectivity =
                        object : Connectivity {
                            override val online = this@AppTest.online
                            override val unmetered = this@AppTest.unmetered
                            override val homeAddress = this@AppTest.homeAddress
                        },
                    httpClient = createDodoHttpClient(addons.engine(io)),
                    startSettings = startSettings,
                    databaseDrivers = databaseDrivers,
                    userStore = userStore,
                    legacyStorage = { legacy },
                    playerEngineFactory = {
                        SimulatedPlayerEngine(CoroutineScope(SupervisorJob() + io)) { videos[it.url] ?: SimulatedStream.Plays() }
                            .also { engines += it }
                    },
                    installer = installer,
                    downloadHost = downloads,
                    launcherHost = launcher,
                    secrets = NoSecrets,
                    accounts = directory / "accounts",
                    nowMillis = { stoppedAt ?: (NOW_MILLIS + io.scheduler.currentTime) },
                    shownMillis = { shownAt ?: stoppedAt ?: (NOW_MILLIS + io.scheduler.currentTime) },
                    elapsedMillis = { io.scheduler.currentTime },
                    libraries = { LIBRARIES },
                    io = io,
                    random = InOrder,
                ),
            )
        }
    }

    /** The default of the app. Most tests are about the list of streams and what follows from a choice, so they switch it off. */
    protected open val startsFirstStream = false

    /** Fills the database of a test before its app appears. The profiles exist, and the wiring of the app is there. */
    protected open suspend fun prepare() = Unit

    private suspend fun seed(
        people: List<String>,
        profiles: ProfileStore,
        startSettings: StartSettingsRepository,
        userStore: UserStore,
    ) {
        if (people.isEmpty()) return
        profiles.load()
        val isNew = profiles.profiles.value?.all.orEmpty().isEmpty()
        if (isNew) {
            people.forEachIndexed { index, name ->
                profiles.create(
                    name,
                    Avatar(
                        PeopleSymbols[index % PeopleSymbols.size],
                        AvatarColor.entries[
                            index * 2 %
                                AvatarColor.entries.size,
                        ],
                    ),
                )
            }
        }
        startSettings.settings.first { it?.profiles?.isNotEmpty() == true }
        if (!isNew || startsFirstStream) return
        profiles.profiles.value?.all.orEmpty().forEach { profile ->
            userStore.write { settingQueriesQueries.setProfileSetting(profile.id.value, "starts_first_stream", "false") }
        }
    }

    /** Installs scripted add-ons by name, without the page for it and without a request. */
    protected suspend fun install(
        profile: ProfileId,
        vararg names: String,
    ) {
        val store = GlobalContext.get().get<AddonStore>()
        names.forEach { name ->
            val addon = addons.addons.first { it.name == name }
            val json = DodoJson.encodeToString(Manifest.serializer(), addon.manifest)
            val _ = store.install(profile, FoundAddon(addon.manifestUrl, addon.manifest, json))
        }
    }

    protected fun runApp(
        size: Size,
        channel: AppChannel = AppChannel.Dev,
        density: Float = 1f,
        people: List<String> = listOf("Mia"),
        block: suspend SkikoComposeUiTest.() -> Unit,
    ) {
        exits = 0
        // Android says whether a device can be touched; here it is the TV that cannot.
        downloads.isSupported = size != Tv
        startApp(channel, people)
        runBlocking { prepare() }
        val viewModels =
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this).also { it.currentState = Lifecycle.State.RESUMED }
            }
        lifecycle = owner.lifecycle
        try {
            runWindowTest(size * density, Density(density), databaseThreads) {
                setContent {
                    focusManager = LocalFocusManager.current
                    inputModeManager = LocalInputModeManager.current
                    CompositionLocalProvider(
                        LocalNavigationEventDispatcherOwner provides backOwner,
                        LocalViewModelStoreOwner provides viewModels,
                        LocalUriHandler provides browser,
                        LocalLifecycleOwner provides owner,
                        // A blinking cursor makes every second image another one.
                        LocalCursorBlinkEnabled provides false,
                    ) {
                        Box(Modifier.onKeyEvent(::moveFocusLikeAndroid)) { App() }
                    }
                }
                waitForIdle()
                try {
                    block()
                } finally {
                    // A film that still plays would keep the clock of the test running for ever.
                    viewModels.viewModelStore.clear()
                }
            }
        } finally {
            viewModels.viewModelStore.clear()
        }
    }

    /** Android moves the focus with arrow keys nobody used; Compose on the desktop does that only with Tab. */
    private fun moveFocusLikeAndroid(event: KeyEvent): Boolean {
        val direction = ArrowDirections[event.key]
        return event.type == KeyEventType.KeyDown && direction != null && focusManager.moveFocus(direction)
    }

    /** A short press on the remote. It does not wait for animations. */
    protected fun ComposeUiTest.pressKey(key: Key) {
        onAllNodes(isRoot())[0].performKeyInput {
            keyDown(key)
            advanceEventTime(KEY_PRESS_MILLIS)
            keyUp(key)
        }
    }

    /** Presses a control that may lie under the tab bar after scrolling, where a click by position would miss it. */
    protected fun ComposeUiTest.press(tag: String) {
        onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    /** Presses the control with this text, as soon as it is there: a message may come a moment after what it reports. */
    protected fun ComposeUiTest.click(text: String) {
        val control = hasClickAction() and hasText(text)
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(control).fetchSemanticsNodes().isNotEmpty() }
        onNode(control).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    /** Presses a card of Home, wherever its row is. The hero is there from the start. */
    protected fun ComposeUiTest.openCard(tag: String) {
        if (onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()) {
            onNode(hasTestTag("stage-rows") or hasTestTag("stage-scroll")).performScrollToNode(hasTestTag(tag))
        }
        onNode((hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
    }

    /** From the "…" of the player. */
    protected fun ComposeUiTest.chooseMore(text: String) {
        waitForTag("player-more")
        onNode(hasClickAction() and hasAnyAncestor(hasTestTag("player-more"))).performSemanticsAction(SemanticsActions.OnClick)
        waitForText(text)
        click(text)
    }

    /** Opens the catalog behind a row of Home, with the button beside its title or the tile at its end. */
    protected fun ComposeUiTest.openCatalog(row: String) {
        val rows = onNode(hasTestTag("stage-rows") or hasTestTag("stage-scroll"))
        if (onAllNodes(hasTestTag(row)).fetchSemanticsNodes().isEmpty()) rows.performScrollToNode(hasTestTag(row))
        val button = hasTestTag("$row-show-all")
        if (onAllNodes(button).fetchSemanticsNodes().isEmpty()) {
            onNode(hasScrollToNodeAction() and hasAnyAncestor(hasTestTag(row))).performScrollToNode(button)
        }
        val control = onNode((button or hasAnyAncestor(button)) and hasClickAction())
        if (inputModeManager.inputMode == InputMode.Keyboard) {
            control.performSemanticsAction(SemanticsActions.RequestFocus)
        }
        control.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    /** Opens the page of a title from the menu of its card, because a press on it may start to play. */
    protected fun ComposeUiTest.openPage(card: String) {
        if (onAllNodes(hasTestTag(card)).fetchSemanticsNodes().isEmpty()) {
            onNode(hasTestTag("stage-rows") or hasTestTag("stage-scroll")).performScrollToNode(hasTestTag(card))
        }
        onNode(
            (hasTestTag(card) or hasAnyAncestor(hasTestTag(card))) and hasClickAction(),
        ).performSemanticsAction(SemanticsActions.OnLongClick)
        waitForIdle()
        onAllNodes(hasText("Details") and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    protected fun ComposeUiTest.openPanel(chrome: String) {
        onNodeWithTag("$chrome-gallery").performClick()
        onNodeWithTag("gallery-list").performScrollToNode(hasTestTag("gallery-section-overlays"))
        onNodeWithTag("gallery-open-panel").requestFocus()
        onNodeWithTag("gallery-open-panel").performClick()
        waitForIdle()
    }

    /** A click in a test is a touch; the remote switches the input mode back. */
    protected fun ComposeUiTest.useRemote() {
        runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
    }

    /** Phones and tablets start in touch mode, which the desktop does not. */
    protected fun ComposeUiTest.useTouch() {
        runOnIdle {
            inputModeManager.requestInputMode(InputMode.Touch)
            // In touch mode nothing takes the first focus.
            focusManager.clearFocus()
        }
        waitForIdle()
    }

    /** The cast of the open title, which comes with the answer of the add-on. */
    protected fun ComposeUiTest.scrollToPerson(name: String) =
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            try {
                onNodeWithTag("title-scroll").performScrollToNode(hasTestTag("person-$name"))
                true
            } catch (_: AssertionError) {
                false
            }
        }

    /** Sends Back through the dispatcher that Android's Back key feeds; unhandled events reach [exits]. */
    protected fun ComposeUiTest.pressBack() {
        runOnIdle { backInput.backCompleted() }
        waitForIdle()
    }

    /** The tag is on the whole control, the text on the field in it. */
    protected fun ComposeUiTest.field(tag: String) = onNode(hasAnyAncestor(hasTestTag(tag)) and hasSetTextAction())

    /** The database works on a real background thread. */
    protected fun ComposeUiTest.waitForText(
        text: String,
        substring: Boolean = false,
    ) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    /** The database works on a real background thread. */
    protected fun ComposeUiTest.waitForTag(tag: String) {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    /** Only then can a test seek: a stream that was just opened has no length yet, and nothing of it is recorded. */
    protected fun ComposeUiTest.waitUntilPlaying() {
        waitUntil(timeoutMillis = PATIENCE_MILLIS) {
            engines
                .lastOrNull()
                ?.state
                ?.value
                ?.isMoving == true
        }
    }

    protected fun ComposeUiTest.waitUntilFocused(tag: String) {
        fun hasTag(tag: String) = hasTestTag(tag) or hasAnyAncestor(hasTestTag(tag))
        try {
            waitUntil(timeoutMillis = PATIENCE_MILLIS) { onAllNodes(hasTag(tag) and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        } catch (timeout: ComposeTimeoutException) {
            val focused =
                onAllNodes(isFocused()).fetchSemanticsNodes().map { node ->
                    generateSequence(node) { it.parent }.mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }.toList()
                }
            throw AssertionError("focus is on $focused instead of $tag", timeout)
        }
    }

    private object NoSecrets : SecretBox {
        override fun seal(content: ByteArray) = content

        override fun open(sealed: ByteArray) = sealed
    }

    /** No test loads a picture from the internet. */
    private object NoNetwork : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
            val isRemote = chain.request.data.toString().startsWith("http")
            return if (isRemote) ErrorResult(null, chain.request, IOException("no network in tests")) else chain.proceed()
        }
    }

    protected companion object {
        const val NOW_MILLIS = 1_800_000_000_000L

        /** What the build finds, cut down to one library of each licence and one that comes in two parts. */
        const val LIBRARIES =
            """{"libraries":[
                {"name":"okhttp","licenses":["Apache-2.0"]},
                {"name":"Koin","licenses":["Apache-2.0"]},
                {"name":"Koin","licenses":["Apache-2.0"]},
                {"name":"QRose","licenses":["MIT"]},
                {"name":"NextLib Media3 Extensions","licenses":["GPL-3.0-only"]}
            ],"licenses":{}}"""

        const val KEY_PRESS_MILLIS = 60L
        val PeopleSymbols = listOf(AvatarSymbol.Cat, AvatarSymbol.Rocket, AvatarSymbol.Flower)
        val ArrowDirections =
            mapOf(
                Key.DirectionLeft to FocusDirection.Left,
                Key.DirectionRight to FocusDirection.Right,
                Key.DirectionUp to FocusDirection.Up,
                Key.DirectionDown to FocusDirection.Down,
            )

        // Window sizes in dp.
        val Tv = Size(960f, 540f)
        val TabletLandscape = Size(1280f, 800f)
        val TabletPortrait = Size(800f, 1280f)
        val Phone = Size(412f, 892f)
        val PhoneLandscape = Size(892f, 412f)
    }
}

/** Leaves every list as it is when it is shuffled, so that the hero of a test is always the same. */
private object InOrder : Random() {
    override fun nextBits(bitCount: Int): Int = 0

    override fun nextInt(until: Int): Int = until - 1
}
