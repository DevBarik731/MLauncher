package dev.mlauncher.ui.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mlauncher.R
import dev.mlauncher.data.apps.AppInfo
import dev.mlauncher.ui.DrawerUiState
import dev.mlauncher.ui.theme.LocalMLauncherPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure settle-decision and Back-navigation math for the in-window drawer.
 */
object DrawerSettleMath {
    const val FLING_VELOCITY_THRESHOLD_PX_PER_SEC = 350f
    const val OPEN_PROGRESS_THRESHOLD = 0.14f
    const val CLOSE_PROGRESS_THRESHOLD = 0.78f

    enum class BackAction {
        DISMISS_KEYBOARD,
        CLOSE_DRAWER,
        NONE,
    }

    fun decideBackAction(
        isKeyboardVisible: Boolean,
        isDrawerOpenOrActive: Boolean,
    ): BackAction = when {
        isKeyboardVisible -> BackAction.DISMISS_KEYBOARD
        isDrawerOpenOrActive -> BackAction.CLOSE_DRAWER
        else -> BackAction.NONE
    }

    fun shouldSettleOpen(
        progress: Float,
        velocityY: Float,
        wasOpen: Boolean,
    ): Boolean {
        if (velocityY < -FLING_VELOCITY_THRESHOLD_PX_PER_SEC) return true
        if (velocityY > FLING_VELOCITY_THRESHOLD_PX_PER_SEC) return false
        val threshold = if (wasOpen) CLOSE_PROGRESS_THRESHOLD else OPEN_PROGRESS_THRESHOLD
        return progress >= threshold
    }
}

/**
 * Pure nested-scroll math ensuring the drawer consumes only the exact delta needed
 * and never steals upward grid scrolls or flings.
 */
object DrawerNestedScrollMath {

    fun computePreScrollConsumedY(
        dy: Float,
        offsetPx: Float,
        closedOffsetPx: Float,
        isGridAtTop: Boolean,
        isOpeningAnimation: Boolean,
    ): Float {
        if (closedOffsetPx <= 0f || dy == 0f) return 0f

        // Let the grid scroll upward immediately while an opening spring settles.
        if (isOpeningAnimation && dy < 0f) return 0f

        val sheetPartiallyClosed = offsetPx > 0.5f
        val shouldIntercept = if (dy > 0f) {
            isGridAtTop || sheetPartiallyClosed
        } else {
            sheetPartiallyClosed
        }
        if (!shouldIntercept) return 0f

        val clamped = (offsetPx + dy).coerceIn(0f, closedOffsetPx)
        return clamped - offsetPx
    }

    fun shouldConsumePreFling(
        offsetPx: Float,
        isDragging: Boolean,
        isOpeningAnimation: Boolean,
    ): Boolean {
        if (isOpeningAnimation) return false
        return isDragging && offsetPx > 0.5f
    }
}

@Stable
class DrawerMotionController(
    private val scope: CoroutineScope,
) {
    var closedOffsetPx by mutableFloatStateOf(0f)
        private set

    val offsetPx = Animatable(0f)

    var isDragging by mutableStateOf(false)
        private set

    var targetOpen by mutableStateOf(false)
        private set

    private var wasOpenAtDragStart = false

    val progress: Float
        get() {
            val max = closedOffsetPx
            if (max <= 0f) return 0f
            return (1f - (offsetPx.value / max)).coerceIn(0f, 1f)
        }

    val isVisible by derivedStateOf {
        closedOffsetPx > 0f && (isDragging || offsetPx.value < closedOffsetPx - 0.5f)
    }

    val isDrawerActive: Boolean
        get() = isDragging || (closedOffsetPx > 0f && offsetPx.value < closedOffsetPx - 0.5f)

    val isOpeningAnimation: Boolean
        get() = !isDragging && targetOpen && offsetPx.isRunning

    fun updateClosedOffset(newClosedOffsetPx: Float, isOpenInModel: Boolean) {
        if (newClosedOffsetPx <= 0f) return
        val wasUninitialized = closedOffsetPx <= 0f
        closedOffsetPx = newClosedOffsetPx
        if (wasUninitialized && !isDragging) {
            targetOpen = isOpenInModel
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                offsetPx.snapTo(if (isOpenInModel) 0f else newClosedOffsetPx)
            }
        } else if (!isDragging && !offsetPx.isRunning && !isOpenInModel && !targetOpen) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                offsetPx.snapTo(newClosedOffsetPx)
            }
        }
    }

    fun startDrag() {
        if (!isDragging) {
            wasOpenAtDragStart = progress >= 0.5f
            isDragging = true
        }
    }

    fun finishDragAtOpen(onOpened: () -> Unit) {
        isDragging = false
        targetOpen = true
        onOpened()
    }

    /**
     * Applies [deltaY] clamped to `[0f, closedOffsetPx]` and returns the exact consumed delta.
     */
    fun dragByReturningConsumed(deltaY: Float): Float {
        val max = closedOffsetPx
        if (max <= 0f) return 0f
        startDrag()
        val current = offsetPx.value
        val target = (current + deltaY).coerceIn(0f, max)
        val consumed = target - current
        if (consumed != 0f) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                offsetPx.snapTo(target)
            }
        }
        return consumed
    }

    fun dragBy(deltaY: Float) {
        dragByReturningConsumed(deltaY)
    }

    fun settle(
        velocityY: Float,
        onOpened: () -> Unit,
        onClosed: () -> Unit,
    ) {
        val max = closedOffsetPx
        isDragging = false
        if (max <= 0f) return

        val open = DrawerSettleMath.shouldSettleOpen(
            progress = progress,
            velocityY = velocityY,
            wasOpen = wasOpenAtDragStart,
        )
        if (open) {
            onOpened()
            animateToOpen(velocityY)
        } else {
            animateToClosed(velocityY, onClosed)
        }
    }

    fun animateToOpen(initialVelocity: Float = 0f) {
        isDragging = false
        targetOpen = true
        scope.launch {
            offsetPx.animateTo(
                targetValue = 0f,
                animationSpec = drawerSpringSpec,
                initialVelocity = initialVelocity,
            )
        }
    }

    fun animateToClosed(initialVelocity: Float = 0f, onFinished: () -> Unit = {}) {
        val max = closedOffsetPx
        isDragging = false
        targetOpen = false
        if (max <= 0f) {
            onFinished()
            return
        }
        scope.launch {
            offsetPx.animateTo(
                targetValue = max,
                animationSpec = drawerSpringSpec,
                initialVelocity = initialVelocity,
            )
            onFinished()
        }
    }

    companion object {
        private val drawerSpringSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
    }
}

/**
 * Lawnchair-responsive upward swipe detector for the home canvas using [PointerEventPass.Initial]
 * so swipes starting directly over interactive home widgets reliably open the drawer while
 * preserving taps, long-presses, horizontal gestures, and HyperOS bottom-edge navigation.
 */
suspend fun PointerInputScope.detectHomeDrawerOpenGesture(
    containerHeightPx: () -> Float,
    bottomExclusionPx: () -> Float,
    controller: DrawerMotionController,
    onDrawerOpened: () -> Unit,
    onDrawerClosed: () -> Unit,
    isGestureBlocked: () -> Boolean = { false },
) {
    val touchSlop = viewConfiguration.touchSlop
    val openSlop = touchSlop * 0.55f

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (controller.isDrawerActive) return@awaitEachGesture
        val height = containerHeightPx()
        if (height > 0f && down.position.y > height - bottomExclusionPx()) {
            return@awaitEachGesture
        }

        val velocityTracker = VelocityTracker()
        velocityTracker.addPosition(down.uptimeMillis, down.position)

        var totalDx = 0f
        var totalDy = 0f
        var captured = false

        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (!captured && isGestureBlocked()) {
                return@awaitEachGesture
            }
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (captured) {
                    val velocityY = velocityTracker.calculateVelocity().y
                    controller.settle(
                        velocityY = velocityY,
                        onOpened = onDrawerOpened,
                        onClosed = onDrawerClosed,
                    )
                }
                return@awaitEachGesture
            }

            val delta = change.position - change.previousPosition
            totalDx += delta.x
            totalDy += delta.y
            velocityTracker.addPosition(change.uptimeMillis, change.position)

            if (!captured) {
                if (totalDy > touchSlop) {
                    // Downward gesture; do not open drawer.
                    return@awaitEachGesture
                }
                if (abs(totalDx) > touchSlop * 1.25f && abs(totalDx) > abs(totalDy) * 1.4f) {
                    // Horizontal/diagonal swipe; do not open drawer.
                    return@awaitEachGesture
                }
                if (totalDy < -openSlop && abs(totalDy) >= abs(totalDx) * 0.75f) {
                    captured = true
                    change.consume()
                    controller.startDrag()
                    controller.dragBy(totalDy)
                }
            } else {
                change.consume()
                if (delta.y != 0f) {
                    controller.dragBy(delta.y)
                }
            }
        }
    }
}

@Composable
fun InWindowAppDrawer(
    drawerState: DrawerUiState,
    searchQueryFlow: StateFlow<String>,
    controller: DrawerMotionController,
    sheetHeightPx: Float,
    onSearchQueryChange: (String) -> Unit,
    onSelectApp: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onDrawerOpened: () -> Unit,
    onRequestClose: () -> Unit,
) {
    if (sheetHeightPx <= 0f) return

    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val palette = LocalMLauncherPalette.current
    val isInteractive = controller.isVisible || drawerState.isOpen

    // Reset list scroll position once offscreen so the next open starts cleanly at the top.
    LaunchedEffect(isInteractive) {
        if (!isInteractive && (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0)) {
            listState.scrollToItem(0)
        }
    }

    fun dismissKeyboardAndClose() {
        keyboardController?.hide()
        focusManager.clearFocus()
        onRequestClose()
    }

    val nestedScrollConnection = remember(controller, listState) {
        createDrawerNestedScrollConnection(
            controller = controller,
            listState = listState,
            onOpened = onDrawerOpened,
            onClosed = ::dismissKeyboardAndClose,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isInteractive) {
            // Scrim mounted only while open/dragging; alpha driven strictly in draw phase.
            val drawerScrimBase = palette.drawerScrimColor
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val progressAlpha = (controller.progress).coerceIn(0f, 1f)
                        if (progressAlpha > 0f) {
                            drawRect(color = drawerScrimBase.copy(alpha = drawerScrimBase.alpha * progressAlpha))
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::dismissKeyboardAndClose,
                    ),
            )
        }

        Surface(
            color = palette.surfaceCard,
            contentColor = palette.textPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxSize()
                .graphicsLayer {
                    translationY = controller.offsetPx.value
                    alpha = if (controller.isVisible || drawerState.isOpen) 1f else 0f
                }
                .nestedScroll(nestedScrollConnection)
                // Keeps sheet in hit-test chain to block scrim taps with zero per-frame pointer wakeups.
                .pointerInput(Unit) {
                    awaitCancellation()
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                DrawerHeaderHandle(
                    title = if (drawerState.slotPickerTarget != null) {
                        stringResource(R.string.choose_app_for_slot)
                    } else {
                        null
                    },
                    searchQueryFlow = searchQueryFlow,
                    isInteractive = isInteractive,
                    controller = controller,
                    onSearchQueryChange = onSearchQueryChange,
                    onOpened = onDrawerOpened,
                    onClosed = ::dismissKeyboardAndClose,
                    onSearchAction = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    },
                )

                DrawerAppList(
                    apps = drawerState.filteredApps,
                    listState = listState,
                    allowContextMenu = drawerState.slotPickerTarget == null,
                    onSelectApp = { app ->
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        onSelectApp(app)
                    },
                    onOpenAppInfo = onOpenAppInfo,
                )
            }
        }
    }
}

@Composable
private fun DrawerHeaderHandle(
    title: String?,
    searchQueryFlow: StateFlow<String>,
    isInteractive: Boolean,
    controller: DrawerMotionController,
    onSearchQueryChange: (String) -> Unit,
    onOpened: () -> Unit,
    onClosed: () -> Unit,
    onSearchAction: () -> Unit,
) {
    val searchQuery by searchQueryFlow.collectAsStateWithLifecycle()
    val palette = LocalMLauncherPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Only the handle and optional title region intercept vertical drag; the search field
        // stays uncontested so cursor scrubbing, selection, and paste work reliably.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .dragDrawerHandle(
                    controller = controller,
                    onOpened = onOpened,
                    onClosed = onClosed,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.textSecondary.copy(alpha = 0.45f)),
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accentPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(
                onSearch = { onSearchAction() },
            ),
            placeholder = { Text(text = stringResource(R.string.search_apps_hint)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                        )
                    }
                }
            },
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surfaceElevated,
                unfocusedContainerColor = palette.surfaceElevated,
                focusedBorderColor = palette.accentPrimary.copy(alpha = 0.6f),
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedPlaceholderColor = palette.textSecondary,
                unfocusedPlaceholderColor = palette.textSecondary,
                cursorColor = palette.accentPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusProperties { canFocus = isInteractive },
        )
    }
}

private fun Modifier.dragDrawerHandle(
    controller: DrawerMotionController,
    onOpened: () -> Unit,
    onClosed: () -> Unit,
): Modifier = pointerInput(controller) {
    val velocityTracker = VelocityTracker()
    detectVerticalDragGestures(
        onDragStart = {
            velocityTracker.resetTracking()
            controller.startDrag()
        },
        onVerticalDrag = { change, dragAmount ->
            change.consume()
            controller.dragBy(dragAmount)
            velocityTracker.addPosition(change.uptimeMillis, change.position)
        },
        onDragEnd = {
            controller.settle(
                velocityY = velocityTracker.calculateVelocity().y,
                onOpened = onOpened,
                onClosed = onClosed,
            )
        },
        onDragCancel = {
            controller.settle(
                velocityY = 0f,
                onOpened = onOpened,
                onClosed = onClosed,
            )
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppList(
    apps: List<DrawerAppItem>,
    listState: LazyListState,
    allowContextMenu: Boolean,
    onSelectApp: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
) {
    var menuTargetApp by remember { mutableStateOf<AppInfo?>(null) }
    val imeBottomDp = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val density = LocalDensity.current
    val tileCornerRadius = remember(density) {
        val px = with(density) { 12.dp.toPx() }
        CornerRadius(px, px)
    }
    val initialTextStyle = MaterialTheme.typography.titleMedium.let { base ->
        remember(base) {
            base.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
    val labelTextStyle = MaterialTheme.typography.bodyMedium.let { base ->
        remember(base) {
            base.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
    val palette = LocalMLauncherPalette.current
    val tileColors = palette.drawerTilePalette
    val tileInks = palette.drawerTileInks
    val textPrimary = palette.textPrimary
    val textSecondary = palette.textSecondary
    val rowRipple = ripple(bounded = true)

    if (apps.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = imeBottomDp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.no_apps_found),
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp + imeBottomDp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = apps,
            key = { it.app.stableKey },
            contentType = { "app_row" },
        ) { item ->
            val app = item.app
            val paletteIdx = item.colorIndex % tileColors.size
            val tileColor = tileColors[paletteIdx]
            val tileInk = tileInks[paletteIdx]

            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            interactionSource = null,
                            indication = rowRipple,
                            onClick = { onSelectApp(app) },
                            onLongClick = if (allowContextMenu) {
                                { menuTargetApp = app }
                            } else {
                                null
                            },
                        )
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .drawBehind {
                                drawRoundRect(
                                    color = tileColor,
                                    cornerRadius = tileCornerRadius,
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.initial,
                            style = initialTextStyle,
                            color = tileInk,
                        )
                    }
                    Text(
                        text = app.label,
                        style = labelTextStyle,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (allowContextMenu && menuTargetApp?.stableKey == app.stableKey) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuTargetApp = null },
                    ) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.app_info)) },
                            onClick = {
                                menuTargetApp = null
                                onOpenAppInfo(app)
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun createDrawerNestedScrollConnection(
    controller: DrawerMotionController,
    listState: LazyListState,
    onOpened: () -> Unit,
    onClosed: () -> Unit,
): NestedScrollConnection = object : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero

        val isListAtTop = listState.firstVisibleItemIndex == 0 &&
            listState.firstVisibleItemScrollOffset == 0

        val toConsume = DrawerNestedScrollMath.computePreScrollConsumedY(
            dy = available.y,
            offsetPx = controller.offsetPx.value,
            closedOffsetPx = controller.closedOffsetPx,
            isGridAtTop = isListAtTop,
            isOpeningAnimation = controller.isOpeningAnimation,
        )
        if (toConsume == 0f) return Offset.Zero

        val actuallyConsumed = controller.dragByReturningConsumed(toConsume)
        return Offset(0f, actuallyConsumed)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val currentOffset = controller.offsetPx.value
        val shouldConsume = DrawerNestedScrollMath.shouldConsumePreFling(
            offsetPx = currentOffset,
            isDragging = controller.isDragging,
            isOpeningAnimation = controller.isOpeningAnimation,
        )
        if (shouldConsume) {
            controller.settle(
                velocityY = available.y,
                onOpened = onOpened,
                onClosed = onClosed,
            )
            return available
        }
        if (controller.isDragging && currentOffset <= 0.5f) {
            controller.finishDragAtOpen(onOpened)
        }
        return Velocity.Zero
    }
}
