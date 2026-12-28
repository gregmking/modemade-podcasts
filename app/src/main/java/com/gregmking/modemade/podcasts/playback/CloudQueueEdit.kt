package com.gregmking.modemade.podcasts.playback

import androidx.media3.common.MediaItem

/**
 * The identity-based meaning of an edit against the queue visible before a late restore.
 * Anchors are ordered nearest-first; missing anchors fall through to the next survivor/end.
 * Never apply a pre-restore index to the restored timeline.
 */
internal sealed interface CloudQueueEdit {
    fun apply(items: MutableList<MediaItem>)

    data class Insert(val added: List<MediaItem>, val before: List<Long>, val current: Long?) : CloudQueueEdit {
        override fun apply(items: MutableList<MediaItem>) {
            val insert = added.distinctBy { it.episodeId }.filter { it.episodeId != current }
            val ids = insert.mapNotNullTo(HashSet()) { it.episodeId }
            // The late restore may already have resolved this item; the explicit edit wins,
            // without a duplicate, and the item's manual-pick metadata comes from the edit.
            items.removeAll { it.episodeId in ids }
            items.addAll(anchor(items, before), insert)
        }
    }

    data class Remove(val ids: Set<Long>) : CloudQueueEdit {
        override fun apply(items: MutableList<MediaItem>) { items.removeAll { it.episodeId in ids } }
    }

    data class Move(val ids: List<Long>, val before: List<Long>) : CloudQueueEdit {
        override fun apply(items: MutableList<MediaItem>) {
            val moving = ids.mapNotNull { id -> items.firstOrNull { it.episodeId == id } }
            items.removeAll { it.episodeId in ids }
            items.addAll(anchor(items, before), moving)
        }
    }

    data object ClearAll : CloudQueueEdit {
        override fun apply(items: MutableList<MediaItem>) = items.clear()
    }

    data class Replace(val remove: Remove, val insert: Insert) : CloudQueueEdit {
        override fun apply(items: MutableList<MediaItem>) {
            remove.apply(items)
            insert.apply(items)
        }
    }

    companion object {
        private fun anchor(items: List<MediaItem>, before: List<Long>): Int {
            for (id in before) {
                val index = items.indexOfFirst { it.episodeId == id }
                if (index >= 0) return index
            }
            return items.size
        }

        private fun identities(items: List<MediaItem>) = items.mapNotNull { it.episodeId }

        fun insert(old: List<MediaItem>, index: Int, new: List<MediaItem>, current: Long?): CloudQueueEdit? {
            if (index !in 0..old.size || identities(old).size != old.size || identities(new).size != new.size) return null
            return Insert(new, identities(old.drop(index)), current)
        }

        fun remove(old: List<MediaItem>, from: Int, to: Int): CloudQueueEdit? {
            if (from !in 0..old.size || to < from || identities(old).size != old.size) return null
            val end = to.coerceAtMost(old.size)
            if (from == end) return null
            return Remove(identities(old.subList(from, end)).toSet())
        }

        fun move(old: List<MediaItem>, from: Int, to: Int, destination: Int): CloudQueueEdit? {
            if (from !in old.indices || to <= from || destination < 0 || identities(old).size != old.size) return null
            val end = to.coerceAtMost(old.size)
            val remaining = old.take(from) + old.drop(end)
            return Move(identities(old.subList(from, end)), identities(remaining.drop(destination.coerceAtMost(remaining.size))))
        }

        fun replace(old: List<MediaItem>, from: Int, to: Int, new: List<MediaItem>, current: Long?): CloudQueueEdit? {
            if (from !in 0..old.size || to < from || identities(old).size != old.size || identities(new).size != new.size) return null
            val end = to.coerceAtMost(old.size)
            return Replace(Remove(identities(old.subList(from, end)).toSet()), Insert(new, identities(old.drop(end)), current))
        }
    }
}
