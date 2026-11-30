package com.lorypants.musicplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.QueueItem
import com.lorypants.musicplayer.ui.screens.formatDurationMs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    playbackState: PlaybackState,
    onDismiss: () -> Unit,
    onPlayQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onClearQueue: () -> Unit,
    onSetShuffleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
        ) {
            QueueContent(
                playbackState = playbackState,
                onPlayQueueItem = onPlayQueueItem,
                onRemoveQueueItem = onRemoveQueueItem,
                onMoveQueueItem = onMoveQueueItem,
                onClearQueue = onClearQueue,
                onSetShuffleEnabled = onSetShuffleEnabled
            )
        }
    }
}

@Composable
fun QueueContent(
    playbackState: PlaybackState,
    onPlayQueueItem: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onClearQueue: () -> Unit,
    onSetShuffleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null
) {
    val lazyListState = rememberLazyListState()
    var localQueue by remember { mutableStateOf(playbackState.queue) }
    var draggedItemId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playbackState.queue, draggedItemId) {
        if (draggedItemId == null) {
            localQueue = playbackState.queue
        }
    }

    val currentLocalQueue by rememberUpdatedState(localQueue)
    val currentOnMoveQueueItem by rememberUpdatedState(onMoveQueueItem)
    val currentPlaybackQueue by rememberUpdatedState(playbackState.queue)

    Column(modifier = modifier.fillMaxSize()) {
        // Minimal header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Torna al player"
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "Coda",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    playbackState.queue.isEmpty() -> "Vuota"
                    playbackState.currentIndex in playbackState.queue.indices ->
                        "${playbackState.currentIndex + 1} di ${playbackState.queue.size}"
                    else -> "${playbackState.queue.size} brani"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (playbackState.queue.isNotEmpty()) {
                TextButton(
                    onClick = onClearQueue,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("Svuota")
                }
            }
        }

        if (playbackState.shuffleEnabled && playbackState.queue.size > 1) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Riproduzione casuale attiva",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSetShuffleEnabled(false) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Disattiva", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        HorizontalDivider()

        if (localQueue.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "Coda vuota",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Aggiungi brani dal menu opzioni per ascoltarli in sequenza.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(
                    items = localQueue,
                    key = { _, item -> item.id }
                ) { index, item ->
                    val isDragged = draggedItemId == item.id
                    val isCurrent = item.id == playbackState.currentQueueItemId

                    QueueTrackRow(
                        item = item,
                        index = index,
                        totalCount = localQueue.size,
                        isCurrent = isCurrent,
                        isDragged = isDragged,
                        dragOffsetY = if (isDragged) dragOffsetY else 0f,
                        onRowClick = { onPlayQueueItem(index) },
                        onMoveUp = {
                            if (index > 0) {
                                onMoveQueueItem(index, index - 1)
                            }
                        },
                        onMoveDown = {
                            if (index < localQueue.lastIndex) {
                                onMoveQueueItem(index, index + 1)
                            }
                        },
                        onRemove = { onRemoveQueueItem(index) },
                        dragHandleModifier = Modifier.pointerInput(item.id) {
                            detectDragGestures(
                                onDragStart = {
                                    val idx = currentLocalQueue.indexOfFirst { it.id == item.id }
                                    if (idx != -1) {
                                        draggedItemId = item.id
                                        dragStartIndex = idx
                                        dragCurrentIndex = idx
                                        dragOffsetY = 0f
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (draggedItemId != item.id || dragCurrentIndex == -1) {
                                        return@detectDragGestures
                                    }
                                    dragOffsetY += dragAmount.y
                                    val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
                                    val currentInfo = visibleItems.firstOrNull { it.key == item.id }
                                        ?: return@detectDragGestures
                                    val draggedCenter = currentInfo.offset + dragOffsetY + currentInfo.size / 2f

                                    val nextInfo = visibleItems.firstOrNull { it.index == dragCurrentIndex + 1 }
                                    val prevInfo = visibleItems.firstOrNull { it.index == dragCurrentIndex - 1 }

                                    if (nextInfo != null && draggedCenter > nextInfo.offset + nextInfo.size / 2f) {
                                        val mutable = currentLocalQueue.toMutableList()
                                        if (dragCurrentIndex in mutable.indices && dragCurrentIndex + 1 in mutable.indices) {
                                            val moved = mutable.removeAt(dragCurrentIndex)
                                            mutable.add(dragCurrentIndex + 1, moved)
                                            localQueue = mutable
                                            dragOffsetY -= (nextInfo.offset - currentInfo.offset)
                                            dragCurrentIndex += 1
                                        }
                                    } else if (prevInfo != null && draggedCenter < prevInfo.offset + prevInfo.size / 2f) {
                                        val mutable = currentLocalQueue.toMutableList()
                                        if (dragCurrentIndex in mutable.indices && dragCurrentIndex - 1 in mutable.indices) {
                                            val moved = mutable.removeAt(dragCurrentIndex)
                                            mutable.add(dragCurrentIndex - 1, moved)
                                            localQueue = mutable
                                            dragOffsetY += (currentInfo.offset - prevInfo.offset)
                                            dragCurrentIndex -= 1
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val from = dragStartIndex
                                    val to = dragCurrentIndex
                                    draggedItemId = null
                                    dragStartIndex = -1
                                    dragCurrentIndex = -1
                                    dragOffsetY = 0f
                                    if (from != -1 && to != -1 && from != to) {
                                        currentOnMoveQueueItem(from, to)
                                    }
                                },
                                onDragCancel = {
                                    draggedItemId = null
                                    dragStartIndex = -1
                                    dragCurrentIndex = -1
                                    dragOffsetY = 0f
                                    localQueue = currentPlaybackQueue
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueTrackRow(
    item: QueueItem,
    index: Int,
    totalCount: Int,
    isCurrent: Boolean,
    isDragged: Boolean,
    dragOffsetY: Float,
    onRowClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    dragHandleModifier: Modifier
) {
    val track = item.track
    var showMoveMenu by remember { mutableStateOf(false) }

    val backgroundColor = when {
        isDragged -> MaterialTheme.colorScheme.surfaceVariant
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> Color.Transparent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                shadowElevation = if (isDragged) 8.dp.toPx() else 0f
            }
            .clickable(onClick = onRowClick),
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Box(
                    modifier = dragHandleModifier
                        .size(32.dp)
                        .clickable { showMoveMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = "Riordina",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }

                DropdownMenu(
                    expanded = showMoveMenu,
                    onDismissRequest = { showMoveMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Sposta su") },
                        leadingIcon = {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = null)
                        },
                        enabled = index > 0,
                        onClick = {
                            onMoveUp()
                            showMoveMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Sposta giù") },
                        leadingIcon = {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                        },
                        enabled = index < totalCount - 1,
                        onClick = {
                            onMoveDown()
                            showMoveMenu = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            ArtworkImage(
                artworkUri = track.artworkUri,
                size = 40.dp,
                isHighlighted = isCurrent,
                contentDescription = track.title
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isCurrent) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "In riproduzione",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val subtitle = listOfNotNull(
                    track.artistName.takeIf {
                        it.isNotBlank() &&
                            !it.equals("Artista sconosciuto", ignoreCase = true) &&
                            !it.equals("<unknown>", ignoreCase = true)
                    },
                    formatDurationMs(track.durationMs)
                ).joinToString(" • ")

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Rimuovi dalla coda",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}
