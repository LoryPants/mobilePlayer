package com.lorypants.musicplayer.domain.model

import java.util.UUID
import kotlin.random.Random

data class QueueReconcileResult(
    val state: PlaybackQueueState,
    val removedIndices: List<Int>,
    val metadataChanged: Boolean
) {
    val hasChanges: Boolean
        get() = removedIndices.isNotEmpty() || metadataChanged
}

/**
 * Immutable representation of the active playback queue and current item index,
 * providing deterministic operations for replacing, shuffling, appending, inserting next,
 * removing, and reordering queued tracks.
 */
data class PlaybackQueueState(
    val items: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val originalOrderIds: List<String>? = null
) {
    val currentItem: QueueItem?
        get() = items.getOrNull(currentIndex)

    fun replaceWith(
        tracks: List<Track>,
        startIndex: Int = 0,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): PlaybackQueueState {
        if (tracks.isEmpty()) {
            return PlaybackQueueState()
        }
        val newItems = tracks.map { track ->
            QueueItem(id = idGenerator(), track = track)
        }
        return PlaybackQueueState(
            items = newItems,
            currentIndex = startIndex.coerceIn(0, newItems.lastIndex),
            originalOrderIds = null
        )
    }

    fun replaceWithShuffled(
        tracks: List<Track>,
        startIndex: Int? = null,
        random: Random = Random.Default,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): PlaybackQueueState {
        if (tracks.isEmpty()) {
            return PlaybackQueueState()
        }
        val createdItems = tracks.map { track ->
            QueueItem(id = idGenerator(), track = track)
        }
        val originalIds = createdItems.map { it.id }

        val permutedItems = if (startIndex != null && startIndex in createdItems.indices) {
            val selected = createdItems[startIndex]
            val remaining = createdItems.filterIndexed { idx, _ -> idx != startIndex }.shuffled(random)
            listOf(selected) + remaining
        } else {
            createdItems.shuffled(random)
        }

        return PlaybackQueueState(
            items = permutedItems,
            currentIndex = 0,
            originalOrderIds = originalIds
        )
    }

    fun shuffleRemaining(random: Random = Random.Default): PlaybackQueueState {
        val baseOriginalIds = originalOrderIds ?: items.map { it.id }
        if (items.isEmpty() || currentIndex !in items.indices || currentIndex >= items.lastIndex) {
            return copy(originalOrderIds = baseOriginalIds)
        }
        val prefix = items.subList(0, currentIndex + 1)
        val tail = items.subList(currentIndex + 1, items.size).shuffled(random)
        return copy(
            items = prefix + tail,
            originalOrderIds = baseOriginalIds
        )
    }

    fun restoreRemainingOrder(): PlaybackQueueState {
        val savedOrder = originalOrderIds
        if (savedOrder == null || items.isEmpty() || currentIndex !in items.indices || currentIndex >= items.lastIndex) {
            return copy(originalOrderIds = null)
        }
        val orderMap = savedOrder.withIndex().associate { (idx, id) -> id to idx }
        val prefix = items.subList(0, currentIndex + 1)
        val tail = items.subList(currentIndex + 1, items.size)
            .sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }
        return copy(
            items = prefix + tail,
            originalOrderIds = null
        )
    }

    fun append(
        tracks: List<Track>,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): PlaybackQueueState {
        if (tracks.isEmpty()) {
            return this
        }
        val addedItems = tracks.map { track ->
            QueueItem(id = idGenerator(), track = track)
        }
        val nextIndex = if (items.isEmpty()) {
            0
        } else {
            currentIndex.coerceIn(0, items.lastIndex)
        }
        val updatedOriginalIds = originalOrderIds?.plus(addedItems.map { it.id })
        return PlaybackQueueState(
            items = items + addedItems,
            currentIndex = nextIndex,
            originalOrderIds = updatedOriginalIds
        )
    }

    fun insertNext(
        tracks: List<Track>,
        idGenerator: () -> String = { UUID.randomUUID().toString() }
    ): Pair<PlaybackQueueState, Int> {
        if (tracks.isEmpty()) {
            return this to -1
        }
        val addedItems = tracks.map { track ->
            QueueItem(id = idGenerator(), track = track)
        }
        if (items.isEmpty()) {
            val updatedOriginalIds = originalOrderIds?.plus(addedItems.map { it.id })
            return PlaybackQueueState(
                items = addedItems,
                currentIndex = 0,
                originalOrderIds = updatedOriginalIds
            ) to 0
        }
        val safeCurrent = currentIndex.coerceIn(-1, items.lastIndex)
        val insertIndex = (safeCurrent + 1).coerceIn(0, items.size)
        val updatedItems = items.toMutableList().apply {
            addAll(insertIndex, addedItems)
        }
        val updatedOriginalIds = originalOrderIds?.plus(addedItems.map { it.id })
        return PlaybackQueueState(
            items = updatedItems,
            currentIndex = if (currentIndex in items.indices) currentIndex else 0,
            originalOrderIds = updatedOriginalIds
        ) to insertIndex
    }

    fun removeAt(index: Int): PlaybackQueueState {
        if (index !in items.indices) {
            return this
        }
        val removedId = items[index].id
        val updatedItems = items.toMutableList().apply {
            removeAt(index)
        }
        if (updatedItems.isEmpty()) {
            return PlaybackQueueState()
        }
        val nextIndex = when {
            currentIndex < 0 -> -1
            index < currentIndex -> currentIndex - 1
            index == currentIndex -> currentIndex.coerceAtMost(updatedItems.lastIndex)
            else -> currentIndex.coerceAtMost(updatedItems.lastIndex)
        }
        val updatedOriginalIds = originalOrderIds?.filterNot { it == removedId }
        return PlaybackQueueState(
            items = updatedItems,
            currentIndex = nextIndex,
            originalOrderIds = updatedOriginalIds
        )
    }

    fun move(fromIndex: Int, toIndex: Int): PlaybackQueueState {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return this
        }
        val updatedItems = items.toMutableList().apply {
            val moved = removeAt(fromIndex)
            add(toIndex, moved)
        }
        val nextIndex = when {
            currentIndex !in items.indices -> currentIndex
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
        return copy(
            items = updatedItems,
            currentIndex = nextIndex
        )
    }

    fun selectIndex(index: Int): PlaybackQueueState {
        if (index !in items.indices) {
            return this
        }
        return copy(currentIndex = index)
    }

    fun clear(): PlaybackQueueState = PlaybackQueueState()

    fun reconcileWithCatalog(availableTracks: List<Track>): QueueReconcileResult {
        if (items.isEmpty()) {
            return QueueReconcileResult(
                state = this,
                removedIndices = emptyList(),
                metadataChanged = false
            )
        }

        val tracksById = availableTracks.associateBy { it.id.value }
        val updatedItems = mutableListOf<QueueItem>()
        val removedIndices = mutableListOf<Int>()
        var adjustedCurrentIndex = currentIndex
        var metadataChanged = false

        items.forEachIndexed { index, item ->
            val freshTrack = tracksById[item.track.id.value]
            if (freshTrack == null) {
                removedIndices.add(index)
                if (index < currentIndex) {
                    adjustedCurrentIndex -= 1
                }
            } else {
                if (freshTrack != item.track) {
                    metadataChanged = true
                }
                updatedItems.add(item.copy(track = freshTrack))
            }
        }

        if (updatedItems.isEmpty()) {
            return QueueReconcileResult(
                state = PlaybackQueueState(),
                removedIndices = removedIndices,
                metadataChanged = metadataChanged
            )
        }

        val resolvedIndex = adjustedCurrentIndex.coerceIn(0, updatedItems.lastIndex)
        val survivingIds = updatedItems.map { it.id }.toSet()
        val updatedOriginalIds = originalOrderIds
            ?.filter { survivingIds.contains(it) }
            ?.takeIf { it.isNotEmpty() }

        val updatedState = copy(
            items = updatedItems,
            currentIndex = resolvedIndex,
            originalOrderIds = updatedOriginalIds
        )
        return QueueReconcileResult(
            state = updatedState,
            removedIndices = removedIndices,
            metadataChanged = metadataChanged
        )
    }

    fun toSnapshot(
        positionMs: Long,
        repeatMode: RepeatMode,
        shuffleEnabled: Boolean
    ): PersistedQueueSnapshot {
        return PersistedQueueSnapshot(
            items = items.map { item ->
                PersistedQueueItem(
                    queueItemId = item.id,
                    trackId = item.track.id.value
                )
            },
            currentIndex = currentIndex,
            positionMs = positionMs.coerceAtLeast(0L),
            repeatMode = repeatMode,
            shuffleEnabled = shuffleEnabled,
            originalOrderIds = originalOrderIds
        )
    }

    companion object {
        fun restoreFromSnapshot(
            snapshot: PersistedQueueSnapshot,
            availableTracks: List<Track>
        ): PlaybackQueueState {
            if (snapshot.items.isEmpty() || availableTracks.isEmpty()) {
                return PlaybackQueueState()
            }
            val tracksById = availableTracks.associateBy { it.id.value }
            val restoredItems = mutableListOf<QueueItem>()
            var adjustedCurrentIndex = snapshot.currentIndex

            snapshot.items.forEachIndexed { index, persistedItem ->
                val track = tracksById[persistedItem.trackId]
                if (track != null) {
                    restoredItems.add(QueueItem(id = persistedItem.queueItemId, track = track))
                } else if (index < snapshot.currentIndex) {
                    adjustedCurrentIndex -= 1
                }
            }

            if (restoredItems.isEmpty()) {
                return PlaybackQueueState()
            }

            val resolvedIndex = adjustedCurrentIndex.coerceIn(0, restoredItems.lastIndex)
            val survivingIds = restoredItems.map { it.id }.toSet()
            val restoredOriginalIds = snapshot.originalOrderIds
                ?.filter { survivingIds.contains(it) }
                ?.takeIf { it.isNotEmpty() }

            return PlaybackQueueState(
                items = restoredItems,
                currentIndex = resolvedIndex,
                originalOrderIds = restoredOriginalIds
            )
        }
    }
}
