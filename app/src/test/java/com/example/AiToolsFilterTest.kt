package com.example

import com.example.domain.GetFilteredToolsUseCase
import com.example.model.AiCategory
import com.example.model.AiTool
import com.example.model.PricingTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiToolsFilterTest {

    private val useCase = GetFilteredToolsUseCase()

    private val sampleTools = listOf(
        AiTool(
            id = "chatgpt",
            name = "ChatGPT",
            category = AiCategory.CHAT.displayName,
            categoryEnum = AiCategory.CHAT,
            description = "Conversational AI assistant",
            website = "https://chatgpt.com",
            free = true,
            pricingTier = PricingTier.FREEMIUM,
            logo = "",
            rating = 4.9,
            featured = true,
            trending = true,
            isNew = false,
            previewGroup = "chat",
            features = listOf("Web search"),
            tags = listOf("chat", "assistant")
        ),
        AiTool(
            id = "notebooklm",
            name = "NotebookLM",
            category = AiCategory.EDUCATION.displayName,
            categoryEnum = AiCategory.EDUCATION,
            description = "Grounded PDF study notebook",
            website = "https://notebooklm.google",
            free = true,
            pricingTier = PricingTier.FREE,
            logo = "",
            rating = 4.9,
            featured = true,
            trending = true,
            isNew = true,
            previewGroup = "chat",
            features = listOf("Audio overview"),
            tags = listOf("free", "study")
        ),
        AiTool(
            id = "pro-editor",
            name = "Pro Studio",
            category = AiCategory.VIDEO.displayName,
            categoryEnum = AiCategory.VIDEO,
            description = "Paid studio video suite",
            website = "https://example.com",
            free = false,
            pricingTier = PricingTier.PAID,
            logo = "",
            rating = 4.2,
            featured = false,
            trending = false,
            isNew = false,
            previewGroup = "visual",
            features = listOf("4K render"),
            tags = listOf("video", "studio")
        )
    )

    @Test
    fun filter_byCategory_returnsMatchingCategoryOnly() {
        val result = useCase.filter(sampleTools, query = "", selectedCategory = AiCategory.EDUCATION, freeOnly = false)
        assertEquals(listOf("notebooklm"), result.map { it.id })
    }

    @Test
    fun filter_byQuery_matchesNameDescriptionAndTags() {
        assertEquals(
            listOf("notebooklm"),
            useCase.filter(sampleTools, query = "study", selectedCategory = null, freeOnly = false).map { it.id }
        )
        assertEquals(
            listOf("chatgpt"),
            useCase.filter(sampleTools, query = "ChatGPT", selectedCategory = null, freeOnly = false).map { it.id }
        )
    }

    @Test
    fun filter_freeOnly_excludesPaidTools() {
        val result = useCase.filter(sampleTools, query = "", selectedCategory = null, freeOnly = true)
        assertFalse(result.any { it.id == "pro-editor" })
        assertTrue(result.any { it.id == "notebooklm" })
        assertTrue(result.any { it.id == "chatgpt" })
    }

    @Test
    fun relatedTools_excludesSelfAndPrioritizesSameCategory() {
        val related = useCase.relatedTools(sampleTools.first(), sampleTools, limit = 2)
        assertFalse(related.any { it.id == "chatgpt" })
        assertEquals(2, related.size)
    }
}
