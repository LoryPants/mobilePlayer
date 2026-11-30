package com.lorypants.musicplayer.domain.model

import java.util.UUID

/**
 * Immutable representation of the active playback queue and current item index,
 * providing deterministic operations for replacing, appending, inserting next,
 * removing, and reordering queued tracks.
 */
data class PlaybackQueueState(
    val items: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1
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
            currentIndex = startIndex.coerceIn(0, newItems.lastIndex)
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
        return PlaybackQueueState(
            items = items + addedItems,
            currentIndex = nextIndex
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
            return PlaybackQueueState(items = addedItems, currentIndex = 0) to 0
        }
        val safeCurrent = currentIndex.coerceIn(-1, items.lastIndex)
        val insertIndex = (safeCurrent + 1).coerceIn(0, items.size)
        val updatedItems = items.toMutableList().apply {
            addAll(insertIndex, addedItems)
        }
        return PlaybackQueueState(
            items = updatedItems,
            currentIndex = if (currentIndex in items.indices) currentIndex else 0
        ) to insertIndex
    }

    fun removeAt(index: Int): PlaybackQueueState {
        if (index !in items.indices) {
            return this
        }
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
        return PlaybackQueueState(
            items = updatedItems,
            currentIndex = nextIndex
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
        return PlaybackQueueState(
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
}
