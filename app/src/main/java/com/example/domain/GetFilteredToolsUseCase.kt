package com.example.domain

import com.example.model.AiCategory
import com.example.model.AiTool
import com.example.model.PricingTier
import javax.inject.Inject

class GetFilteredToolsUseCase @Inject constructor() {

    fun filter(
        tools: List<AiTool>,
        query: String,
        selectedCategory: AiCategory?,
        freeOnly: Boolean
    ): List<AiTool> {
        val normalizedQuery = query.trim().lowercase()
        return tools.filter { tool ->
            val matchesCategory = selectedCategory == null || tool.categoryEnum == selectedCategory
            val matchesFree = !freeOnly || tool.pricingTier == PricingTier.FREE || tool.free
            val matchesQuery = normalizedQuery.isEmpty() ||
                tool.name.lowercase().contains(normalizedQuery) ||
                tool.description.lowercase().contains(normalizedQuery) ||
                tool.category.lowercase().contains(normalizedQuery) ||
                tool.tags.any { it.lowercase().contains(normalizedQuery) }
            matchesCategory && matchesFree && matchesQuery
        }
    }

    fun relatedTools(target: AiTool, allTools: List<AiTool>, limit: Int = 6): List<AiTool> {
        return allTools
            .asSequence()
            .filter { it.id != target.id }
            .sortedByDescending { candidate ->
                var score = 0
                if (candidate.categoryEnum == target.categoryEnum) score += 10
                score += candidate.tags.count { it in target.tags } * 2
                if (candidate.featured) score += 1
                score
            }
            .take(limit)
            .toList()
    }
}
