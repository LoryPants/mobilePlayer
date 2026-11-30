package com.lorypants.musicplayer.data.local.prefs

import android.content.Context
import com.lorypants.musicplayer.domain.model.PersistedQueueItem
import com.lorypants.musicplayer.domain.model.PersistedQueueSnapshot
import com.lorypants.musicplayer.domain.model.PlaybackModePreferences
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.port.out.PlaybackQueueStoragePort
import org.json.JSONArray
import org.json.JSONObject

class PlaybackQueuePreferences(context: Context) : PlaybackQueueStoragePort {
    private val prefs = context.getSharedPreferences("music_player_queue_prefs", Context.MODE_PRIVATE)

    override fun loadSnapshot(): PersistedQueueSnapshot? {
        val rawJson = prefs.getString(KEY_QUEUE_SNAPSHOT, null) ?: return null
        return runCatching {
            val root = JSONObject(rawJson)
            val itemsArray = root.optJSONArray(KEY_ITEMS) ?: JSONArray()
            val items = buildList<PersistedQueueItem>(itemsArray.length()) {
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i) ?: continue
                    val queueItemId = obj.optString(KEY_QUEUE_ITEM_ID)
                    val trackId = obj.optString(KEY_TRACK_ID)
                    if (queueItemId.isNotBlank() && trackId.isNotBlank()) {
                        add(PersistedQueueItem(queueItemId = queueItemId, trackId = trackId))
                    }
                }
            }
            if (items.isEmpty()) {
                return null
            }

            val originalOrderIds = if (root.has(KEY_ORIGINAL_ORDER_IDS) && !root.isNull(KEY_ORIGINAL_ORDER_IDS)) {
                val arr = root.getJSONArray(KEY_ORIGINAL_ORDER_IDS)
                buildList<String>(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i)
                        if (id.isNotBlank()) add(id)
                    }
                }
            } else {
                null
            }

            val repeatMode = runCatching {
                RepeatMode.valueOf(root.optString(KEY_REPEAT_MODE, RepeatMode.OFF.name))
            }.getOrDefault(RepeatMode.OFF)

            PersistedQueueSnapshot(
                items = items,
                currentIndex = root.optInt(KEY_CURRENT_INDEX, 0),
                positionMs = root.optLong(KEY_POSITION_MS, 0L).coerceAtLeast(0L),
                repeatMode = repeatMode,
                shuffleEnabled = root.optBoolean(KEY_SHUFFLE_ENABLED, false),
                originalOrderIds = originalOrderIds
            )
        }.getOrNull()
    }

    override fun saveSnapshot(snapshot: PersistedQueueSnapshot) {
        if (snapshot.items.isEmpty()) {
            clearSnapshot()
            return
        }
        val itemsArray = JSONArray().apply {
            snapshot.items.forEach { item ->
                put(
                    JSONObject()
                        .put(KEY_QUEUE_ITEM_ID, item.queueItemId)
                        .put(KEY_TRACK_ID, item.trackId)
                )
            }
        }
        val root = JSONObject()
            .put(KEY_ITEMS, itemsArray)
            .put(KEY_CURRENT_INDEX, snapshot.currentIndex)
            .put(KEY_POSITION_MS, snapshot.positionMs.coerceAtLeast(0L))
            .put(KEY_REPEAT_MODE, snapshot.repeatMode.name)
            .put(KEY_SHUFFLE_ENABLED, snapshot.shuffleEnabled)

        val origIds = snapshot.originalOrderIds
        if (origIds != null) {
            val origArray = JSONArray().apply {
                origIds.forEach { put(it) }
            }
            root.put(KEY_ORIGINAL_ORDER_IDS, origArray)
        }

        prefs.edit().putString(KEY_QUEUE_SNAPSHOT, root.toString()).apply()
    }

    override fun clearSnapshot() {
        prefs.edit().remove(KEY_QUEUE_SNAPSHOT).apply()
    }

    override fun loadPlaybackModes(): PlaybackModePreferences {
        val repeatName = prefs.getString(KEY_SAVED_REPEAT_MODE, null)
        val repeatMode = repeatName?.let { name ->
            runCatching { RepeatMode.valueOf(name) }.getOrNull()
        } ?: RepeatMode.OFF
        val shuffleEnabled = prefs.getBoolean(KEY_SAVED_SHUFFLE_ENABLED, false)
        return PlaybackModePreferences(
            repeatMode = repeatMode,
            shuffleEnabled = shuffleEnabled
        )
    }

    override fun savePlaybackModes(modes: PlaybackModePreferences) {
        prefs.edit()
            .putString(KEY_SAVED_REPEAT_MODE, modes.repeatMode.name)
            .putBoolean(KEY_SAVED_SHUFFLE_ENABLED, modes.shuffleEnabled)
            .apply()
    }

    companion object {
        private const val KEY_QUEUE_SNAPSHOT = "queue_snapshot"
        private const val KEY_ITEMS = "items"
        private const val KEY_QUEUE_ITEM_ID = "queueItemId"
        private const val KEY_TRACK_ID = "trackId"
        private const val KEY_CURRENT_INDEX = "currentIndex"
        private const val KEY_POSITION_MS = "positionMs"
        private const val KEY_REPEAT_MODE = "repeatMode"
        private const val KEY_SHUFFLE_ENABLED = "shuffleEnabled"
        private const val KEY_ORIGINAL_ORDER_IDS = "originalOrderIds"
        private const val KEY_SAVED_REPEAT_MODE = "saved_repeat_mode"
        private const val KEY_SAVED_SHUFFLE_ENABLED = "saved_shuffle_enabled"
    }
}
