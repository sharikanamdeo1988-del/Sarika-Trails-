package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.squareup.moshi.JsonClass

enum class AiCategory(
    val displayName: String,
    val shortName: String,
    val icon: ImageVector,
    val accentHex: Long,
    val subtitle: String
) {
    CHAT(
        displayName = "Chat AI",
        shortName = "Chat",
        icon = Icons.Rounded.ChatBubbleOutline,
        accentHex = 0xFF4F6BFF,
        subtitle = "Assistants & reasoning"
    ),
    IMAGE(
        displayName = "Image Generator",
        shortName = "Images",
        icon = Icons.Rounded.Image,
        accentHex = 0xFFFF6B8B,
        subtitle = "Art, logos & mockups"
    ),
    VIDEO(
        displayName = "Video Generator",
        shortName = "Video",
        icon = Icons.Rounded.Videocam,
        accentHex = 0xFFFF8F4C,
        subtitle = "Clips, reels & VFX"
    ),
    CODING(
        displayName = "Coding AI",
        shortName = "Coding",
        icon = Icons.Rounded.Code,
        accentHex = 0xFF00C9A7,
        subtitle = "IDEs & code review"
    ),
    WRITING(
        displayName = "Writing AI",
        shortName = "Writing",
        icon = Icons.Rounded.EditNote,
        accentHex = 0xFF8C72FF,
        subtitle = "Drafts & grammar"
    ),
    PRODUCTIVITY(
        displayName = "Productivity AI",
        shortName = "Work",
        icon = Icons.Rounded.AutoAwesome,
        accentHex = 0xFF2CB5FF,
        subtitle = "Notes, slides & search"
    ),
    EDUCATION(
        displayName = "Education AI",
        shortName = "Learn",
        icon = Icons.Rounded.School,
        accentHex = 0xFF34D399,
        subtitle = "Tutors & study guides"
    ),
    MARKETING(
        displayName = "Marketing AI",
        shortName = "Market",
        icon = Icons.Rounded.Campaign,
        accentHex = 0xFFF59E0B,
        subtitle = "Ads, SEO & brand copy"
    ),
    VOICE(
        displayName = "Voice AI",
        shortName = "Voice",
        icon = Icons.Rounded.GraphicEq,
        accentHex = 0xFF06B6D4,
        subtitle = "TTS & audio cleanup"
    ),
    MUSIC(
        displayName = "Music AI",
        shortName = "Music",
        icon = Icons.Rounded.MusicNote,
        accentHex = 0xFFEC4899,
        subtitle = "Songs & background loops"
    );

    val accentColor: Color get() = Color(accentHex)

    companion object {
        fun fromJsonValue(value: String): AiCategory {
            val normalized = value.trim()
            return entries.firstOrNull {
                it.displayName.equals(normalized, ignoreCase = true) ||
                    it.shortName.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            } ?: CHAT
        }
    }
}

enum class PricingTier(val label: String) {
    FREE("FREE"),
    FREEMIUM("FREEMIUM"),
    PAID("PAID");

    companion object {
        fun from(rawPricing: String?, isFree: Boolean): PricingTier {
            return when (rawPricing?.trim()?.uppercase()) {
                "FREE" -> FREE
                "FREEMIUM" -> FREEMIUM
                "PAID" -> PAID
                else -> if (isFree) FREE else PAID
            }
        }
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@JsonClass(generateAdapter = true)
data class AiToolDto(
    val id: String? = null,
    val name: String,
    val category: String,
    val description: String,
    val website: String,
    val free: Boolean = true,
    val pricing: String? = null,
    val logo: String = "",
    val rating: Double = 4.5,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val isNew: Boolean = false,
    val previewGroup: String = "chat",
    val features: List<String> = emptyList(),
    val tags: List<String> = emptyList()
)

data class AiTool(
    val id: String,
    val name: String,
    val category: String,
    val categoryEnum: AiCategory,
    val description: String,
    val website: String,
    val free: Boolean,
    val pricingTier: PricingTier,
    val logo: String,
    val rating: Double,
    val featured: Boolean,
    val trending: Boolean,
    val isNew: Boolean,
    val previewGroup: String,
    val features: List<String>,
    val tags: List<String>,
    val isBookmarked: Boolean = false
)
