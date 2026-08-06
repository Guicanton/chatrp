package br.com.sentinel.world

import org.springframework.stereotype.Component

@Component
class RegionCatalog {
    private val regions = WorldRegion.entries.map(::RegionDefinition)
    private val byId = regions.associateBy { it.id }

    fun all(): List<RegionDefinition> = regions.filter { it.parent == null }

    fun childrenOf(parent: WorldRegion): List<RegionDefinition> =
        regions.filter { it.parent == parent }

    fun find(id: WorldRegion): RegionDefinition =
        byId[id] ?: error("Unknown region: ${id.slug}.")

    fun findBySlug(slug: String): RegionDefinition = find(WorldRegion.fromSlug(slug))
}
