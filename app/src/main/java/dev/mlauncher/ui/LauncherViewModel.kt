package dev.mlauncher.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.mlauncher.data.apps.AppCatalogFilters
import dev.mlauncher.data.apps.AppInfo
import dev.mlauncher.data.apps.HomeDefaultsResolver
import dev.mlauncher.data.apps.InstalledAppsRepository
import dev.mlauncher.data.prefs.HeroArtworkPreset
import dev.mlauncher.data.prefs.HeroArtworkRotator
import dev.mlauncher.data.prefs.HomeSlotGroup
import dev.mlauncher.data.prefs.HomeWidgetId
import dev.mlauncher.data.prefs.LauncherPreferencesRepository
import dev.mlauncher.data.prefs.LauncherThemeMode
import dev.mlauncher.data.system.BatteryStatus
import dev.mlauncher.data.system.DeviceStatusProvider
import dev.mlauncher.data.system.LeftPageScreenTimeState
import dev.mlauncher.data.system.MusicPlaybackRepository
import dev.mlauncher.data.system.MusicPlaybackState
import dev.mlauncher.data.system.ScreenTimeRepository
import dev.mlauncher.data.system.ScreenTimeState
import dev.mlauncher.data.system.WallpaperColorSeed
import dev.mlauncher.data.system.WallpaperThemeProvider
import dev.mlauncher.ui.home.components.DrawerAppItem
import dev.mlauncher.ui.home.components.DrawerTypographicStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SlotPickerTarget(
    val group: HomeSlotGroup,
    val index: Int,
)

private data class HomeOverlayState(
    val isDefaultLauncher: Boolean = true,
    val statusMessage: String? = null,
)

private data class DrawerOverlayState(
    val isOpen: Boolean = false,
    val slotPickerTarget: SlotPickerTarget? = null,
)

private data class HomeSurfacePrefsSlice(
    val textListAppKeys: List<String>,
    val petalAppKeys: List<String>,
    val showWallpaperScrim: Boolean,
    val scrimOpacity: Float,
    val showBatteryStatsCard: Boolean,
    val greetingName: String,
)

@Immutable
data class HeroCardUiState(
    val artworkPreset: HeroArtworkPreset = HeroArtworkPreset.MINIMAL_DUSK,
    val showClockView: Boolean = false,
    val lastRotatedAtMillis: Long = 0L,
    val artworkBlurDp: Float = 0f,
    val dynamicArtworkEnabled: Boolean = true,
    val artworkIntervalMinutes: Int = HeroArtworkRotator.DEFAULT_INTERVAL_MINUTES,
)

@Immutable
data class ThemeUiState(
    val themeMode: LauncherThemeMode = LauncherThemeMode.BASE_DARK,
    val wallpaperSeed: WallpaperColorSeed? = null,
)

@Immutable
data class HomeUiState(
    val textListApps: List<AppInfo> = emptyList(),
    val petalApps: List<AppInfo> = emptyList(),
    val totalAppCount: Int = 0,
    val showWallpaperScrim: Boolean = true,
    val scrimOpacity: Float = 0.92f,
    val showBatteryStatsCard: Boolean = false,
    val greetingName: String = "friend",
    val hiddenWidgets: Set<HomeWidgetId> = emptySet(),
    val screenTimeEnabled: Boolean = true,
    val batteryStatus: BatteryStatus = BatteryStatus(),
    val isDefaultLauncher: Boolean = true,
    val statusMessage: String? = null,
)

@Immutable
data class DrawerUiState(
    val filteredApps: List<DrawerAppItem> = emptyList(),
    val isOpen: Boolean = false,
    val slotPickerTarget: SlotPickerTarget? = null,
)

class LauncherViewModel(
    private val appsRepository: InstalledAppsRepository,
    private val preferencesRepository: LauncherPreferencesRepository,
    private val deviceStatusProvider: DeviceStatusProvider,
    private val screenTimeRepository: ScreenTimeRepository,
    private val musicPlaybackRepository: MusicPlaybackRepository,
    private val wallpaperThemeProvider: WallpaperThemeProvider,
) : ViewModel() {

    private val homeOverlayState = MutableStateFlow(HomeOverlayState())
    private val drawerOverlayState = MutableStateFlow(DrawerOverlayState())
    private val _heroCardUiState = MutableStateFlow(HeroCardUiState())
    val heroCardUiState: StateFlow<HeroCardUiState> = _heroCardUiState
    private val _themeMode = MutableStateFlow(LauncherThemeMode.BASE_DARK)
    private val _hiddenWidgets = MutableStateFlow<Set<HomeWidgetId>>(emptySet())
    private val _screenTimeEnabled = MutableStateFlow(true)
    val screenTimeEnabled: StateFlow<Boolean> = _screenTimeEnabled
    private val _showScreenTimeOnLeftPage = MutableStateFlow(false)
    val showScreenTimeOnLeftPage: StateFlow<Boolean> = _showScreenTimeOnLeftPage
    private val _musicPlayerEnabled = MutableStateFlow(true)
    val musicPlayerEnabled: StateFlow<Boolean> = _musicPlayerEnabled
    private val _musicDynamicColorEnabled = MutableStateFlow(true)
    val musicDynamicColorEnabled: StateFlow<Boolean> = _musicDynamicColorEnabled
    private val _hasMediaListenerAccess = MutableStateFlow(
        musicPlaybackRepository.hasNotificationListenerPermission(),
    )
    val hasMediaListenerAccess: StateFlow<Boolean> = _hasMediaListenerAccess
    private val _wallpaperBlurDp = MutableStateFlow(0f)
    val wallpaperBlurDp: StateFlow<Float> = _wallpaperBlurDp
    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen
    private val _homePageResetSignal = MutableStateFlow(0)
    val homePageResetSignal: StateFlow<Int> = _homePageResetSignal
    private var hasThemeInteraction = false
    private var hasWidgetVisibilityInteraction = false
    private var hasScreenTimeEnabledInteraction = false
    private var hasLeftPageToggleInteraction = false
    private var hasMusicPlayerEnabledInteraction = false
    private var hasMusicDynamicColorInteraction = false
    private var hasWallpaperBlurInteraction = false
    private var hasArtworkBlurInteraction = false
    private var hasDynamicArtworkToggleInteraction = false
    private var hasArtworkIntervalInteraction = false
    private var hasHeroInteraction = false
    private var hasInitializedHeroPrefs = false
    private var wallpaperBlurPersistJob: Job? = null
    private var artworkBlurPersistJob: Job? = null
    private var artworkIntervalPersistJob: Job? = null
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery
    private val screenTimeRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val wallpaperRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val installedAppsFlow = appsRepository.observeInstalledApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val allDrawerItemsFlow = installedAppsFlow
        .map { apps ->
            apps.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
                .map(DrawerTypographicStyle::toDrawerItem)
        }
        .flowOn(Dispatchers.Default)

    private val homeSurfacePrefsFlow = preferencesRepository.preferences
        .map { prefs ->
            HomeSurfacePrefsSlice(
                textListAppKeys = prefs.textListAppKeys,
                petalAppKeys = prefs.petalAppKeys,
                showWallpaperScrim = prefs.showWallpaperScrim,
                scrimOpacity = prefs.scrimOpacity,
                showBatteryStatsCard = prefs.showBatteryStatsCard,
                greetingName = prefs.greetingName,
            )
        }
        .distinctUntilChanged()

    val homeUiState: StateFlow<HomeUiState> = combine(
        installedAppsFlow,
        homeSurfacePrefsFlow,
        combine(_hiddenWidgets, _screenTimeEnabled, ::Pair),
        deviceStatusProvider.observeBatteryStatus(),
        homeOverlayState,
    ) { apps, prefs, (hiddenWidgets, screenTimeEnabled), battery, overlay ->
        HomeUiState(
            textListApps = AppCatalogFilters.resolvePinnedApps(apps, prefs.textListAppKeys).take(5),
            petalApps = AppCatalogFilters.resolvePinnedApps(apps, prefs.petalAppKeys).take(4),
            totalAppCount = apps.size,
            showWallpaperScrim = prefs.showWallpaperScrim,
            scrimOpacity = prefs.scrimOpacity,
            showBatteryStatsCard = prefs.showBatteryStatsCard,
            greetingName = prefs.greetingName,
            hiddenWidgets = hiddenWidgets,
            screenTimeEnabled = screenTimeEnabled,
            batteryStatus = battery,
            isDefaultLauncher = overlay.isDefaultLauncher,
            statusMessage = overlay.statusMessage,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    val drawerUiState: StateFlow<DrawerUiState> = combine(
        allDrawerItemsFlow,
        _searchQuery,
        drawerOverlayState,
    ) { items, rawQuery, drawer ->
        val query = rawQuery.trim()
        val filtered = if (query.isEmpty()) {
            items
        } else {
            items.filter { item ->
                item.app.label.contains(query, ignoreCase = true) ||
                    item.app.packageName.contains(query, ignoreCase = true)
            }
        }
        DrawerUiState(
            filteredApps = filtered,
            isOpen = drawer.isOpen,
            slotPickerTarget = drawer.slotPickerTarget,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DrawerUiState(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val wallpaperSeedFlow = merge(
        wallpaperThemeProvider.observeWallpaperColors(),
        wallpaperRefreshTrigger.mapLatest { wallpaperThemeProvider.readCurrentSeedNow() },
    )
        .flowOn(Dispatchers.IO)
        .distinctUntilChanged()

    val themeUiState: StateFlow<ThemeUiState> = combine(
        _themeMode,
        wallpaperSeedFlow,
    ) { mode, seed ->
        ThemeUiState(themeMode = mode, wallpaperSeed = seed)
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeUiState(),
        )

    val hasLeftScreenTimePage: StateFlow<Boolean> = combine(
        _screenTimeEnabled,
        _showScreenTimeOnLeftPage,
    ) { enabled, showLeftPage -> enabled && showLeftPage }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val screenTimeState: StateFlow<ScreenTimeState> = combine(
        _screenTimeEnabled,
        _hiddenWidgets,
    ) { enabled, hidden -> enabled && (HomeWidgetId.SCREEN_TIME !in hidden) }
        .distinctUntilChanged()
        .flatMapLatest { enabled ->
            if (!enabled) {
                flowOf(ScreenTimeState())
            } else {
                merge(
                    screenTimeRefreshTrigger,
                    flow {
                        while (true) {
                            emit(Unit)
                            delay(60_000L)
                        }
                    },
                ).mapLatest { screenTimeRepository.queryTodayScreenTime() }
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ScreenTimeState(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val leftPageScreenTimeState: StateFlow<LeftPageScreenTimeState> = hasLeftScreenTimePage
        .flatMapLatest { active ->
            if (!active) {
                flowOf(LeftPageScreenTimeState())
            } else {
                merge(
                    screenTimeRefreshTrigger,
                    flow {
                        while (true) {
                            emit(Unit)
                            delay(60_000L)
                        }
                    },
                ).mapLatest { screenTimeRepository.queryLeftPageScreenTime() }
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LeftPageScreenTimeState(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val musicPlaybackState: StateFlow<MusicPlaybackState> = combine(
        _musicPlayerEnabled,
        _hasMediaListenerAccess,
    ) { enabled, hasAccess -> enabled to hasAccess }
        .distinctUntilChanged()
        .flatMapLatest { (enabled, hasAccess) ->
            when {
                !enabled -> flowOf(MusicPlaybackState())
                !hasAccess -> flowOf(MusicPlaybackState(hasPermission = false))
                else -> musicPlaybackRepository.observeMusicState()
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MusicPlaybackState(hasPermission = _hasMediaListenerAccess.value),
        )

    init {
        viewModelScope.launch {
            val persisted = preferencesRepository.preferences.first()
            val now = System.currentTimeMillis()
            if (!hasThemeInteraction) {
                _themeMode.value = persisted.themeMode
            }
            if (!hasWidgetVisibilityInteraction) {
                _hiddenWidgets.value = persisted.hiddenWidgets
            }
            if (!hasScreenTimeEnabledInteraction) {
                _screenTimeEnabled.value = persisted.screenTimeEnabled
            }
            if (!hasLeftPageToggleInteraction) {
                _showScreenTimeOnLeftPage.value = persisted.showScreenTimeOnLeftPage
            }
            if (!hasMusicPlayerEnabledInteraction) {
                _musicPlayerEnabled.value = persisted.musicPlayerEnabled
            }
            if (!hasMusicDynamicColorInteraction) {
                _musicDynamicColorEnabled.value = persisted.musicDynamicColorEnabled
            }
            if (!hasWallpaperBlurInteraction) {
                _wallpaperBlurDp.value = persisted.wallpaperBlurDp
            }
            val resolvedDynamicEnabled = if (hasDynamicArtworkToggleInteraction) {
                _heroCardUiState.value.dynamicArtworkEnabled
            } else {
                persisted.dynamicArtworkEnabled
            }
            val resolvedIntervalMinutes = if (hasArtworkIntervalInteraction) {
                _heroCardUiState.value.artworkIntervalMinutes
            } else {
                persisted.artworkIntervalMinutes
            }
            if (!hasHeroInteraction) {
                val intervalMs = HeroArtworkRotator.intervalMillis(resolvedIntervalMinutes)
                val (resolvedPreset, resolvedRotatedAt) = when {
                    persisted.heroArtworkLastRotatedAtMillis <= 0L -> {
                        preferencesRepository.setHeroArtworkWithTimestamp(
                            preset = persisted.heroArtworkPreset,
                            rotatedAtMillis = now,
                        )
                        persisted.heroArtworkPreset to now
                    }
                    resolvedDynamicEnabled && HeroArtworkRotator.isRotationDue(
                        persisted.heroArtworkLastRotatedAtMillis,
                        now,
                        intervalMs,
                    ) -> {
                        val nextPreset = HeroArtworkRotator.pickNextRandom(persisted.heroArtworkPreset)
                        preferencesRepository.setHeroArtworkWithTimestamp(
                            preset = nextPreset,
                            rotatedAtMillis = now,
                        )
                        nextPreset to now
                    }
                    else -> persisted.heroArtworkPreset to persisted.heroArtworkLastRotatedAtMillis
                }
                _heroCardUiState.update { current ->
                    HeroCardUiState(
                        artworkPreset = resolvedPreset,
                        showClockView = persisted.showClockInHeroCard,
                        lastRotatedAtMillis = resolvedRotatedAt,
                        artworkBlurDp = if (hasArtworkBlurInteraction) {
                            current.artworkBlurDp
                        } else {
                            persisted.artworkBlurDp
                        },
                        dynamicArtworkEnabled = resolvedDynamicEnabled,
                        artworkIntervalMinutes = resolvedIntervalMinutes,
                    )
                }
            } else {
                _heroCardUiState.update { current ->
                    current.copy(
                        artworkBlurDp = if (hasArtworkBlurInteraction) {
                            current.artworkBlurDp
                        } else {
                            persisted.artworkBlurDp
                        },
                        dynamicArtworkEnabled = resolvedDynamicEnabled,
                        artworkIntervalMinutes = resolvedIntervalMinutes,
                    )
                }
            }
            hasInitializedHeroPrefs = true
        }
        viewModelScope.launch {
            val initialApps = appsRepository.observeInstalledApps().first { it.isNotEmpty() }
            val seeded = HomeDefaultsResolver.seedFromInstalled(initialApps)
            preferencesRepository.seedInitialHomeLayoutIfNeeded(
                textListKeys = seeded.textListKeys,
                petalKeys = seeded.petalKeys,
            )
        }
    }

    fun onLauncherResumed(isDefault: Boolean) {
        homeOverlayState.update { it.copy(isDefaultLauncher = isDefault) }
        refreshScreenTime()
        refreshMediaAccessStatus()
        checkArtworkRotationIfDue()
        wallpaperRefreshTrigger.tryEmit(Unit)
    }

    fun refreshMediaAccessStatus() {
        _hasMediaListenerAccess.value = musicPlaybackRepository.hasNotificationListenerPermission()
    }

    fun createNotificationListenerSettingsIntent() =
        musicPlaybackRepository.createNotificationListenerSettingsIntent()

    fun onMusicPrevious() = musicPlaybackRepository.skipToPrevious()

    fun onMusicPlayPause() = musicPlaybackRepository.togglePlayPause()

    fun onMusicNext() = musicPlaybackRepository.skipToNext()

    fun onMusicSeekTo(positionMs: Long) = musicPlaybackRepository.seekTo(positionMs)

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun resetToPrimaryHomePage() {
        _homePageResetSignal.update { it + 1 }
    }

    fun setScreenTimeEnabled(enabled: Boolean) {
        hasScreenTimeEnabledInteraction = true
        _screenTimeEnabled.value = enabled
        if (enabled) {
            screenTimeRefreshTrigger.tryEmit(Unit)
        }
        viewModelScope.launch {
            preferencesRepository.setScreenTimeEnabled(enabled)
        }
    }

    fun setShowScreenTimeOnLeftPage(showOnLeftPage: Boolean) {
        hasLeftPageToggleInteraction = true
        _showScreenTimeOnLeftPage.value = showOnLeftPage
        if (showOnLeftPage && _screenTimeEnabled.value) {
            screenTimeRefreshTrigger.tryEmit(Unit)
        }
        viewModelScope.launch {
            preferencesRepository.setShowScreenTimeOnLeftPage(showOnLeftPage)
        }
    }

    fun setMusicPlayerEnabled(enabled: Boolean) {
        hasMusicPlayerEnabledInteraction = true
        _musicPlayerEnabled.value = enabled
        if (enabled) {
            refreshMediaAccessStatus()
        }
        viewModelScope.launch {
            preferencesRepository.setMusicPlayerEnabled(enabled)
        }
    }

    fun setMusicDynamicColorEnabled(enabled: Boolean) {
        hasMusicDynamicColorInteraction = true
        _musicDynamicColorEnabled.value = enabled
        viewModelScope.launch {
            preferencesRepository.setMusicDynamicColorEnabled(enabled)
        }
    }

    fun setThemeMode(mode: LauncherThemeMode) {
        hasThemeInteraction = true
        _themeMode.value = mode
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setWidgetVisibility(widget: HomeWidgetId, visible: Boolean) {
        hasWidgetVisibilityInteraction = true
        _hiddenWidgets.update { current ->
            if (visible) current - widget else current + widget
        }
        viewModelScope.launch {
            preferencesRepository.setWidgetVisibility(widget, visible)
        }
    }

    fun setWallpaperBlurDp(blurDp: Float) {
        hasWallpaperBlurInteraction = true
        val clamped = blurDp.coerceIn(0f, LauncherPreferencesRepository.MAX_BLUR_DP)
        _wallpaperBlurDp.value = clamped
        wallpaperBlurPersistJob?.cancel()
        wallpaperBlurPersistJob = viewModelScope.launch {
            delay(120L)
            preferencesRepository.setWallpaperBlurDp(clamped)
        }
    }

    fun setArtworkBlurDp(blurDp: Float) {
        hasArtworkBlurInteraction = true
        val clamped = blurDp.coerceIn(0f, LauncherPreferencesRepository.MAX_BLUR_DP)
        _heroCardUiState.update { it.copy(artworkBlurDp = clamped) }
        artworkBlurPersistJob?.cancel()
        artworkBlurPersistJob = viewModelScope.launch {
            delay(120L)
            preferencesRepository.setArtworkBlurDp(clamped)
        }
    }

    fun setDynamicArtworkEnabled(enabled: Boolean) {
        hasDynamicArtworkToggleInteraction = true
        val now = System.currentTimeMillis()
        var presetToAnchor: HeroArtworkPreset? = null
        _heroCardUiState.update { current ->
            val shouldResetAnchor = enabled && (
                current.lastRotatedAtMillis <= 0L ||
                    HeroArtworkRotator.isRotationDue(
                        current.lastRotatedAtMillis,
                        now,
                        HeroArtworkRotator.intervalMillis(current.artworkIntervalMinutes),
                    )
                )
            if (shouldResetAnchor) {
                presetToAnchor = current.artworkPreset
            }
            current.copy(
                dynamicArtworkEnabled = enabled,
                lastRotatedAtMillis = if (shouldResetAnchor) now else current.lastRotatedAtMillis,
            )
        }
        viewModelScope.launch {
            preferencesRepository.setDynamicArtworkEnabled(enabled)
            presetToAnchor?.let { preset ->
                preferencesRepository.setHeroArtworkWithTimestamp(preset, now)
            }
        }
    }

    fun setArtworkIntervalMinutes(intervalMinutes: Int) {
        hasArtworkIntervalInteraction = true
        val normalized = HeroArtworkRotator.normalizeIntervalMinutes(intervalMinutes)
        val now = System.currentTimeMillis()
        _heroCardUiState.update {
            it.copy(
                artworkIntervalMinutes = normalized,
                lastRotatedAtMillis = now,
            )
        }
        artworkIntervalPersistJob?.cancel()
        artworkIntervalPersistJob = viewModelScope.launch {
            delay(120L)
            preferencesRepository.setArtworkIntervalMinutes(
                intervalMinutes = normalized,
                resetAnchorMillis = now,
            )
        }
    }

    fun checkArtworkRotationIfDue() {
        if (!hasInitializedHeroPrefs) return
        val current = _heroCardUiState.value
        if (!current.dynamicArtworkEnabled) return
        val now = System.currentTimeMillis()
        val intervalMs = HeroArtworkRotator.intervalMillis(current.artworkIntervalMinutes)
        if (HeroArtworkRotator.isRotationDue(current.lastRotatedAtMillis, now, intervalMs)) {
            val nextPreset = HeroArtworkRotator.pickNextRandom(current.artworkPreset)
            _heroCardUiState.update {
                it.copy(artworkPreset = nextPreset, lastRotatedAtMillis = now)
            }
            viewModelScope.launch {
                preferencesRepository.setHeroArtworkWithTimestamp(nextPreset, now)
            }
        }
    }

    fun refreshScreenTime() {
        screenTimeRefreshTrigger.tryEmit(Unit)
    }

    fun createUsageAccessSettingsIntent() = screenTimeRepository.createUsageAccessSettingsIntent()

    fun openDigitalWellbeingOrUsageAccess() = screenTimeRepository.openDigitalWellbeingOrUsageAccess()

    fun openAppSheet() {
        _searchQuery.value = ""
        drawerOverlayState.update {
            it.copy(isOpen = true, slotPickerTarget = null)
        }
    }

    fun openSlotPicker(group: HomeSlotGroup, index: Int) {
        _searchQuery.value = ""
        drawerOverlayState.update {
            it.copy(
                isOpen = true,
                slotPickerTarget = SlotPickerTarget(group, index),
            )
        }
    }

    fun closeAppSheet() {
        _searchQuery.value = ""
        drawerOverlayState.update {
            it.copy(isOpen = false, slotPickerTarget = null)
        }
    }

    fun requestCloseAppSheet() {
        drawerOverlayState.update {
            it.copy(isOpen = false)
        }
    }

    fun onDrawerCloseSettled() {
        if (!drawerOverlayState.value.isOpen) {
            _searchQuery.value = ""
            drawerOverlayState.update {
                it.copy(slotPickerTarget = null)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun onAppSelectedInSheet(app: AppInfo) {
        val target = drawerOverlayState.value.slotPickerTarget
        if (target != null) {
            viewModelScope.launch {
                preferencesRepository.assignSlotApp(target.group, target.index, app.stableKey)
            }
            requestCloseAppSheet()
        } else {
            launchApp(app)
        }
    }

    fun launchApp(app: AppInfo) {
        appsRepository.launchApp(app)
            .onFailure {
                homeOverlayState.update { it.copy(statusMessage = "Unable to launch ${app.label}") }
            }
        if (drawerOverlayState.value.isOpen) {
            requestCloseAppSheet()
        }
    }

    fun openAppInfo(app: AppInfo) {
        appsRepository.openAppInfo(app)
            .onFailure {
                homeOverlayState.update { it.copy(statusMessage = "Unable to open info for ${app.label}") }
            }
    }

    fun toggleHeroCardMode() {
        hasHeroInteraction = true
        var nextShowClock = false
        _heroCardUiState.update { current ->
            nextShowClock = !current.showClockView
            current.copy(showClockView = nextShowClock)
        }
        viewModelScope.launch {
            preferencesRepository.setShowClockInHeroCard(nextShowClock)
        }
    }

    fun setHeroArtworkPreset(preset: HeroArtworkPreset) {
        hasHeroInteraction = true
        val now = System.currentTimeMillis()
        _heroCardUiState.update {
            it.copy(artworkPreset = preset, lastRotatedAtMillis = now)
        }
        viewModelScope.launch {
            preferencesRepository.setHeroArtworkWithTimestamp(preset, now)
        }
    }

    fun toggleGreetingCardMode() {
        viewModelScope.launch {
            preferencesRepository.toggleGreetingCardMode()
        }
    }

    fun setGreetingName(name: String) {
        viewModelScope.launch {
            preferencesRepository.setGreetingName(name)
        }
    }

    fun clearStatusMessage() {
        homeOverlayState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val appsRepository: InstalledAppsRepository,
        private val preferencesRepository: LauncherPreferencesRepository,
        private val deviceStatusProvider: DeviceStatusProvider,
        private val screenTimeRepository: ScreenTimeRepository,
        private val musicPlaybackRepository: MusicPlaybackRepository,
        private val wallpaperThemeProvider: WallpaperThemeProvider,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LauncherViewModel(
                appsRepository = appsRepository,
                preferencesRepository = preferencesRepository,
                deviceStatusProvider = deviceStatusProvider,
                screenTimeRepository = screenTimeRepository,
                musicPlaybackRepository = musicPlaybackRepository,
                wallpaperThemeProvider = wallpaperThemeProvider,
            ) as T
        }
    }
}
