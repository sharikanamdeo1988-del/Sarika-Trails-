package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.example.core.ImageUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class AtelierRepository(private val context: Context) {
    private val db = AtelierDatabase.getInstance(context)
    private val garmentDao = db.garmentDao()
    private val savedLookDao = db.savedLookDao()
    private val profileStore = BodyProfileStore(context)

    val bodyProfile: Flow<BodyProfile> = profileStore.profileFlow

    val savedLooks: Flow<List<SavedLookEntity>> = savedLookDao.getAllLooks()

    val userGarments: Flow<List<GarmentItem>> = garmentDao.getAllGarments().map { entities ->
        entities.map { entity ->
            GarmentItem(
                id = entity.id,
                name = entity.name,
                brandOrSource = "Your Closet",
                category = GarmentCategory.entries.firstOrNull { it.name == entity.category }
                    ?: GarmentCategory.CUSTOM,
                fabricNote = entity.fabricNote,
                colorName = entity.colorName,
                imagePath = entity.imagePath,
                isUserAdded = true
            )
        }
    }

    val allGarments: Flow<List<GarmentItem>> = userGarments.map { custom ->
        custom + CuratedCatalog.items
    }

    suspend fun saveBodyProfile(profile: BodyProfile) {
        profileStore.updateProfile(profile)
    }

    suspend fun addUserGarmentFromUri(
        uri: Uri,
        name: String,
        category: GarmentCategory,
        fabricNote: String = "Personal wardrobe piece",
        colorName: String = "Custom"
    ): GarmentItem? {
        val savedPath = ImageUtils.copyUriToInternalDir(
            context = context,
            uri = uri,
            subdirectory = "garments",
            prefix = "closet"
        ) ?: return null

        val entity = UserGarmentEntity(
            id = "user_${UUID.randomUUID()}",
            name = name.trim().ifBlank { "Custom Outfit" },
            category = category.name,
            fabricNote = fabricNote,
            colorName = colorName,
            imagePath = savedPath
        )
        garmentDao.insertGarment(entity)
        return GarmentItem(
            id = entity.id,
            name = entity.name,
            brandOrSource = "Your Closet",
            category = category,
            fabricNote = entity.fabricNote,
            colorName = entity.colorName,
            imagePath = savedPath,
            isUserAdded = true
        )
    }

    suspend fun deleteUserGarment(item: GarmentItem) {
        if (!item.isUserAdded) return
        garmentDao.deleteGarmentById(item.id)
        ImageUtils.deleteFileQuietly(item.imagePath)
    }

    suspend fun saveTryOnLook(
        resultBitmap: Bitmap,
        beforeBitmap: Bitmap?,
        title: String,
        garmentName: String,
        recommendedSize: String,
        fitStyle: FitStyle,
        fitAnalysis: FitAnalysisResult?
    ): SavedLookEntity? {
        val resultPath = ImageUtils.saveBitmapToInternalDir(
            context = context,
            bitmap = resultBitmap,
            subdirectory = "tryon_results",
            prefix = "look"
        ) ?: return null

        val beforePath = beforeBitmap?.let {
            ImageUtils.saveBitmapToInternalDir(
                context = context,
                bitmap = it,
                subdirectory = "tryon_results",
                prefix = "before"
            )
        }

        val entity = SavedLookEntity(
            id = "look_${UUID.randomUUID()}",
            title = title.ifBlank { garmentName },
            garmentName = garmentName,
            recommendedSize = recommendedSize,
            fitStyle = fitStyle.label,
            fitVerdict = fitAnalysis?.fitVerdict ?: "${fitStyle.label} virtual fit",
            fitScore = fitAnalysis?.fitScore ?: 92,
            notes = fitAnalysis?.stylingTip ?: "Rendered with photorealistic drape matching.",
            resultImagePath = resultPath,
            beforeImagePath = beforePath
        )
        savedLookDao.insertLook(entity)
        return entity
    }

    suspend fun deleteSavedLook(look: SavedLookEntity) {
        savedLookDao.deleteLookById(look.id)
        ImageUtils.deleteFileQuietly(look.resultImagePath)
        ImageUtils.deleteFileQuietly(look.beforeImagePath)
    }
}
