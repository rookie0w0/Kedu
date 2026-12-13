package com.rylan.kedu.domain

import com.rylan.kedu.data.Tag

/** Keep orphaned and cyclic tags from old imports visible. */
class TagTree(tags: List<Tag>) {
    private val byId = tags.associateBy { it.id }
    fun lineage(id: Long?): List<Tag> {
        val seen = mutableSetOf<Long>()
        val chain = mutableListOf<Tag>()
        var current = byId[id]
        while (current != null && seen.add(current.id)) {
            chain.add(current)
            current = byId[current.parentId]
        }
        return chain.asReversed()
    }
    fun path(id: Long?) = lineage(id).joinToString(" / ") { it.name }
    val ordered = tags.sortedBy { path(it.id) }
    fun subtree(id: Long) = ordered.filter { tag -> lineage(tag.id).any { it.id == id } }.map { it.id }.toSet()
}
