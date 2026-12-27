package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity

object PunchListSelection {
    fun canSelect(item: PunchItemEntity): Boolean = item.deletedAt == null

    fun enter(item: PunchItemEntity): Set<Long> =
        if (canSelect(item)) setOf(item.id) else emptySet()

    fun toggle(selected: Set<Long>, item: PunchItemEntity): Set<Long> {
        if (!canSelect(item)) return selected
        return if (item.id in selected) selected - item.id else selected + item.id
    }

    fun selectVisible(items: List<PunchItemEntity>): Set<Long> =
        items.filter(::canSelect).map { it.id }.toSet()

    fun prune(selected: Set<Long>, visible: List<PunchItemEntity>): Set<Long> {
        val allowed = selectVisible(visible)
        return selected.intersect(allowed)
    }
}
