package com.example.data

import androidx.annotation.DrawableRes
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.R

enum class GarmentCategory(val label: String) {
    ALL("All"),
    OUTERWEAR("Outerwear"),
    TOPS("Tops"),
    DRESSES("Dresses"),
    CUSTOM("Closet")
}

enum class FitStyle(val label: String, val promptHint: String) {
    TAILORED("Tailored", "clean tailored fit tracing natural shoulders and waist with minimal excess fabric"),
    REGULAR("Regular", "balanced classic fit with comfortable room through chest and sleeves"),
    RELAXED("Relaxed", "softly draped relaxed fit with slightly eased shoulders and natural movement"),
    OVERSIZED("Oversized", "deliberate oversized editorial drape with generous width and dropped shoulder line")
}

enum class LightingMode(val label: String, val promptHint: String) {
    MATCH_PHOTO("Match Photo", "match the exact ambient light direction, color temperature, and shadows of the person's original photo"),
    STUDIO("Studio Soft", "clean diffused daylight studio lighting with soft realistic shadows and sharp fabric weave detail"),
    NATURAL("Golden Hour", "warm natural window sunlight creating gentle highlights across folds and seams")
}

enum class ClothingSize(val code: String, val chestRangeCm: IntRange) {
    XS("XS", 76..85),
    S("S", 86..93),
    M("M", 94..101),
    L("L", 102..109),
    XL("XL", 110..118),
    XXL("XXL", 119..132);

    companion object {
        fun recommend(chestCm: Int, fitStyle: FitStyle): ClothingSize {
            val baseIndex = entries.indexOfFirst { chestCm in it.chestRangeCm }
                .takeIf { it >= 0 }
                ?: if (chestCm < 76) 0 else entries.lastIndex
            val offset = when (fitStyle) {
                FitStyle.TAILORED -> 0
                FitStyle.REGULAR -> 0
                FitStyle.RELAXED -> if (chestCm >= entries[baseIndex].chestRangeCm.last - 2) 1 else 0
                FitStyle.OVERSIZED -> 1
            }
            return entries[(baseIndex + offset).coerceIn(0, entries.lastIndex)]
        }
    }
}

data class GarmentItem(
    val id: String,
    val name: String,
    val brandOrSource: String,
    val category: GarmentCategory,
    val fabricNote: String,
    val colorName: String,
    @DrawableRes val imageResId: Int? = null,
    @DrawableRes val overlayResId: Int? = null,
    val imagePath: String? = null,
    val isUserAdded: Boolean = false
)

@Entity(tableName = "user_garments")
data class UserGarmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val fabricNote: String,
    val colorName: String,
    val imagePath: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_looks")
data class SavedLookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val garmentName: String,
    val recommendedSize: String,
    val fitStyle: String,
    val fitVerdict: String,
    val fitScore: Int,
    val notes: String,
    val resultImagePath: String,
    val beforeImagePath: String?,
    val createdAt: Long = System.currentTimeMillis()
)

data class BodyProfile(
    val heightCm: Int = 172,
    val chestCm: Int = 94,
    val waistCm: Int = 76,
    val shoulderCm: Int = 43,
    val preferredFit: FitStyle = FitStyle.REGULAR,
    val useMetric: Boolean = true
) {
    val recommendedSize: ClothingSize
        get() = ClothingSize.recommend(chestCm, preferredFit)

    fun formattedHeight(): String = if (useMetric) {
        "$heightCm cm"
    } else {
        val totalInches = (heightCm / 2.54).toInt()
        "${totalInches / 12}'${totalInches % 12}\""
    }

    fun formattedMeasure(cm: Int): String = if (useMetric) {
        "$cm cm"
    } else {
        val inches = cm / 2.54
        String.format(java.util.Locale.US, "%.1f\"", inches)
    }
}

data class FitAnalysisResult(
    val recommendedSize: String,
    val fitScore: Int,
    val fitVerdict: String,
    val shoulderNote: String,
    val torsoDrapeNote: String,
    val stylingTip: String
)

object CuratedCatalog {
    val items: List<GarmentItem> = listOf(
        GarmentItem(
            id = "curated_camel_blazer",
            name = "Double-Breasted Wool Blazer",
            brandOrSource = "Atelier Signature",
            category = GarmentCategory.OUTERWEAR,
            fabricNote = "Brushed camel virgin wool with horn buttons",
            colorName = "Warm Camel",
            imageResId = R.drawable.img_garment_blazer,
            overlayResId = R.drawable.img_overlay_blazer
        ),
        GarmentItem(
            id = "curated_charcoal_overshirt",
            name = "Structured Twill Overshirt",
            brandOrSource = "Atelier Studio",
            category = GarmentCategory.TOPS,
            fabricNote = "Matte heavy cotton-twill with tonal placket",
            colorName = "Charcoal Slate",
            imageResId = R.drawable.img_garment_jacket,
            overlayResId = R.drawable.img_overlay_jacket
        )
    )
}
