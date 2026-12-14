package org.iseroff.flowssh.ui.hosts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.iseroff.flowssh.domain.model.AuthType
import org.iseroff.flowssh.domain.model.HostProfile
import org.iseroff.flowssh.domain.model.HostReachability
import org.iseroff.flowssh.ui.theme.LocalAppMotion
import org.iseroff.flowssh.ui.theme.LocalHapticsEnabled
import org.iseroff.flowssh.ui.theme.StatusOffline
import org.iseroff.flowssh.ui.theme.StatusOnline
import org.iseroff.flowssh.ui.theme.TerminalFontFamily

private val HOSTS_HEADER_EXPANDED_HEIGHT = 225.dp
private val HOSTS_HEADER_COLLAPSED_HEIGHT = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostsScreen(
    viewModel: HostsViewModel,
    onHostSelected: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val motion = LocalAppMotion.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val totalCount = uiState.items.size
    val onlineCount = uiState.items.count { it.reachability == HostReachability.ONLINE }
    val checkingCount = uiState.items.count { it.reachability == HostReachability.CHECKING }

    val heightRangePx = with(density) {
        (HOSTS_HEADER_EXPANDED_HEIGHT - HOSTS_HEADER_COLLAPSED_HEIGHT).toPx()
    }
    SideEffect {
        scrollBehavior.state.heightOffsetLimit = -heightRangePx
    }

    // Expands the collapsible header on downward swipes BEFORE PullToRefreshBox consumes the gesture.
    val expandHeaderFirstConnection = remember(scrollBehavior) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && scrollBehavior.state.heightOffset < 0f) {
                    val prev = scrollBehavior.state.heightOffset
                    val next = (prev + available.y).coerceIn(scrollBehavior.state.heightOffsetLimit, 0f)
                    val consumed = next - prev
                    scrollBehavior.state.heightOffset = next
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }
        }
    }

    val nonScrollableDispatcher = remember { NestedScrollDispatcher() }
    val listState = rememberLazyListState()
    val canListScroll by remember {
        derivedStateOf {
            uiState.items.isNotEmpty() && (listState.canScrollForward || listState.canScrollBackward)
        }
    }

    val nonScrollableDragState = rememberDraggableState { delta ->
        val preConsumed = nonScrollableDispatcher.dispatchPreScroll(
            available = Offset(0f, delta),
            source = NestedScrollSource.UserInput
        )
        val remaining = delta - preConsumed.y
        if (remaining != 0f) {
            nonScrollableDispatcher.dispatchPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, remaining),
                source = NestedScrollSource.UserInput
            )
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            ExpressiveCollapsibleHostsHeader(
                scrollBehavior = scrollBehavior,
                heightRangePx = heightRangePx,
                totalCount = totalCount,
                onlineCount = onlineCount,
                checkingCount = checkingCount,
                onRefreshClick = viewModel::refreshAllReachability,
                headerColorSpec = motion.effectsColorSpring
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = viewModel::openAddEditor,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Добавить сервер") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(18.dp)
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshingReachability,
            onRefresh = viewModel::refreshAllReachability,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(expandHeaderFirstConnection, nonScrollableDispatcher)
                    .draggable(
                        orientation = Orientation.Vertical,
                        enabled = !canListScroll,
                        state = nonScrollableDragState,
                        onDragStopped = { velocity ->
                            coroutineScope.launch {
                                nonScrollableDispatcher.dispatchPostFling(
                                    consumed = Velocity.Zero,
                                    available = Velocity(0f, velocity)
                                )
                            }
                        }
                    )
            ) {
                if (uiState.items.isEmpty()) {
                    EmptyHostsPlaceholder(
                        onAddClick = viewModel::openAddEditor,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.items,
                            key = { it.profile.id }
                        ) { item ->
                            HostCard(
                                item = item,
                                onClick = { onHostSelected(item.profile.id) },
                                onEdit = { viewModel.openEditEditor(item.profile) },
                                onCheckReachability = { viewModel.checkSingleHost(item.profile) },
                                onDelete = { viewModel.requestDelete(item.profile) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.editorState.isVisible) {
        HostEditorSheet(
            state = uiState.editorState,
            onDismiss = viewModel::dismissEditor,
            onUpdate = viewModel::updateEditor,
            onSave = viewModel::saveEditor
        )
    }

    val pendingDelete = uiState.hostPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            title = { Text("Удалить сервер?") },
            text = {
                Text(
                    "Профиль «${pendingDelete.name}» (${pendingDelete.host}:${pendingDelete.port}) " +
                        "и сохранённые учётные данные будут удалены безвозвратно."
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteDialog) {
                    Text("Отмена")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpressiveCollapsibleHostsHeader(
    scrollBehavior: TopAppBarScrollBehavior,
    heightRangePx: Float,
    totalCount: Int,
    onlineCount: Int,
    checkingCount: Int,
    onRefreshClick: () -> Unit,
    headerColorSpec: androidx.compose.animation.core.FiniteAnimationSpec<Color>
) {
    val density = LocalDensity.current
    val currentOffsetPx = scrollBehavior.state.heightOffset.coerceIn(-heightRangePx, 0f)
    val collapsedFraction = if (heightRangePx > 0f) {
        (-currentOffsetPx / heightRangePx).coerceIn(0f, 1f)
    } else {
        0f
    }
    val currentContentHeight = with(density) {
        (HOSTS_HEADER_EXPANDED_HEIGHT.toPx() + currentOffsetPx)
            .coerceAtLeast(HOSTS_HEADER_COLLAPSED_HEIGHT.toPx())
            .toDp()
    }

    val headerContainerColor by animateColorAsState(
        targetValue = if (collapsedFraction > 0.6f) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = headerColorSpec,
        label = "hosts_header_color"
    )

    val primaryShapeColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryShapeColor = MaterialTheme.colorScheme.tertiaryContainer
    val secondaryShapeColor = MaterialTheme.colorScheme.secondaryContainer

    val headerDragState = rememberDraggableState { delta ->
        scrollBehavior.state.heightOffset =
            (scrollBehavior.state.heightOffset + delta).coerceIn(-heightRangePx, 0f)
    }

    val decorAlpha = (1f - collapsedFraction * 1.25f).coerceIn(0f, 1f)
    val expandedAlpha = (1f - collapsedFraction * 1.55f).coerceIn(0f, 1f)
    val collapsedAlpha = ((collapsedFraction - 0.5f) / 0.5f).coerceIn(0f, 1f)

    Surface(
        color = headerContainerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .draggable(
                orientation = Orientation.Vertical,
                state = headerDragState
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(currentContentHeight)
                .clipToBounds()
        ) {
            if (decorAlpha > 0.01f) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(decorAlpha)
                ) {
                    // Large primary expressive squircle top-right
                    rotate(
                        degrees = -16f,
                        pivot = Offset(size.width * 0.86f, size.height * 0.25f)
                    ) {
                        drawRoundRect(
                            color = primaryShapeColor.copy(alpha = 0.48f),
                            topLeft = Offset(size.width * 0.66f, -24.dp.toPx()),
                            size = Size(168.dp.toPx(), 168.dp.toPx()),
                            cornerRadius = CornerRadius(48.dp.toPx(), 48.dp.toPx())
                        )
                    }
                    // Tertiary capsule / squircle mid-right
                    rotate(
                        degrees = 24f,
                        pivot = Offset(size.width * 0.62f, size.height * 0.66f)
                    ) {
                        drawRoundRect(
                            color = tertiaryShapeColor.copy(alpha = 0.42f),
                            topLeft = Offset(size.width * 0.50f, size.height * 0.40f),
                            size = Size(104.dp.toPx(), 78.dp.toPx()),
                            cornerRadius = CornerRadius(30.dp.toPx(), 30.dp.toPx())
                        )
                    }
                    // Secondary soft circle lower-right
                    drawCircle(
                        color = secondaryShapeColor.copy(alpha = 0.36f),
                        radius = 44.dp.toPx(),
                        center = Offset(size.width * 0.90f, size.height * 0.78f)
                    )
                    // Subtle small accent circle upper-mid
                    drawCircle(
                        color = primaryShapeColor.copy(alpha = 0.26f),
                        radius = 18.dp.toPx(),
                        center = Offset(size.width * 0.48f, size.height * 0.20f)
                    )
                }
            }

            // Collapsed 64.dp bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HOSTS_HEADER_COLLAPSED_HEIGHT)
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "FlowSSH",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alpha(collapsedAlpha)
                )

                IconButton(onClick = onRefreshClick) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Проверить доступность серверов"
                    )
                }
            }

            // Expanded expressive hero content
            if (expandedAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                        .alpha(expandedAlpha),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "FlowSSH",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Управление Linux-серверами",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    HostsSummaryPill(
                        totalCount = totalCount,
                        onlineCount = onlineCount,
                        checkingCount = checkingCount
                    )
                }
            }
        }
    }
}

@Composable
private fun HostsSummaryPill(
    totalCount: Int,
    onlineCount: Int,
    checkingCount: Int,
    modifier: Modifier = Modifier
) {
    val label = when {
        totalCount == 0 -> "Нет серверов"
        onlineCount > 0 -> "${pluralizeServers(totalCount)} · Онлайн: $onlineCount"
        checkingCount > 0 -> "${pluralizeServers(totalCount)} · Проверка..."
        else -> pluralizeServers(totalCount)
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onlineCount > 0) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(StatusOnline)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun pluralizeServers(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    val word = when {
        mod100 in 11..14 -> "серверов"
        mod10 == 1 -> "сервер"
        mod10 in 2..4 -> "сервера"
        else -> "серверов"
    }
    return "$count $word"
}

@Composable
private fun HostCard(
    item: HostListItem,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onCheckReachability: () -> Unit,
    onDelete: () -> Unit
) {
    val profile: HostProfile = item.profile
    var menuExpanded by remember { mutableStateOf(false) }
    val motion = LocalAppMotion.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    val buttonCorner by animateDpAsState(
        targetValue = if (menuExpanded) 12.dp else 20.dp,
        animationSpec = motion.spatialDpSpring,
        label = "host_menu_btn_corner"
    )
    val buttonContainerColor by animateColorAsState(
        targetValue = if (menuExpanded) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = motion.effectsColorSpring,
        label = "host_menu_btn_bg"
    )
    val buttonIconTint by animateColorAsState(
        targetValue = if (menuExpanded) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.effectsColorSpring,
        label = "host_menu_btn_tint"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 90f else 0f,
        animationSpec = motion.spatialSpring,
        label = "host_menu_btn_rotation"
    )

    ElevatedCard(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (profile.tag.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = profile.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${profile.username}@${profile.host}:${profile.port}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = TerminalFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Surface(
                        onClick = {
                            if (!menuExpanded && hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            menuExpanded = !menuExpanded
                        },
                        shape = RoundedCornerShape(buttonCorner),
                        color = buttonContainerColor,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Действия с сервером",
                                tint = buttonIconTint,
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = iconRotation
                                }
                            )
                        }
                    }

                    ExpressiveHostActionMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onEdit = {
                            menuExpanded = false
                            onEdit()
                        },
                        onCheckReachability = {
                            menuExpanded = false
                            onCheckReachability()
                        },
                        onDelete = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (profile.authType == AuthType.PRIVATE_KEY) {
                                Icons.Rounded.Key
                            } else {
                                Icons.Rounded.Password
                            },
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (profile.authType == AuthType.PRIVATE_KEY) "Ключ" else "Пароль",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ReachabilityBadge(reachability = item.reachability)
            }
        }
    }
}

@Composable
private fun ExpressiveHostActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onCheckReachability: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = expanded

    if (!transitionState.currentState && !transitionState.targetState) {
        return
    }

    val yOffsetPx = with(density) { 44.dp.roundToPx() }

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = scaleIn(
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = 480f
                ),
                initialScale = 0.72f,
                transformOrigin = TransformOrigin(1f, 0f)
            ) + fadeIn(animationSpec = tween(durationMillis = 140)),
            exit = scaleOut(
                animationSpec = tween(durationMillis = 100),
                targetScale = 0.85f,
                transformOrigin = TransformOrigin(1f, 0f)
            ) + fadeOut(animationSpec = tween(durationMillis = 100))
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(224.dp)
                ) {
                    // Верхняя капсула: основные действия
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                        ),
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ExpressiveMenuActionRow(
                                label = "Редактировать",
                                icon = Icons.Rounded.Edit,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onEdit()
                                }
                            )

                            ExpressiveMenuActionRow(
                                label = "Проверить TCP-порт",
                                icon = Icons.Rounded.NetworkCheck,
                                containerColor = Color.Transparent,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    if (hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onCheckReachability()
                                }
                            )
                        }
                    }

                    // Нижняя отдельная капсула: удаление
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExpressiveMenuActionRow(
                            label = "Удалить",
                            icon = Icons.Rounded.Delete,
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            iconTint = MaterialTheme.colorScheme.onErrorContainer,
                            shape = RoundedCornerShape(22.dp),
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveMenuActionRow(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReachabilityBadge(reachability: HostReachability) {
    val (dotColor, bgColor, textColor, label) = when (reachability) {
        HostReachability.ONLINE -> Quad(
            StatusOnline,
            StatusOnline.copy(alpha = 0.14f),
            StatusOnline,
            "Порт открыт"
        )
        HostReachability.OFFLINE -> Quad(
            StatusOffline,
            StatusOffline.copy(alpha = 0.14f),
            StatusOffline,
            "Недоступен"
        )
        HostReachability.CHECKING -> Quad(
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Проверка..."
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun EmptyHostsPlaceholder(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        ElevatedCard(
            onClick = onAddClick,
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Text(
                    text = "Серверы ещё не добавлены",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Нажмите «Добавить сервер», чтобы сохранить SSH-профиль с паролем или приватным ключом.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
