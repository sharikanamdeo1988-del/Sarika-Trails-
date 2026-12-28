package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.VirtualTryOnAiEngine
import com.example.core.ImageUtils
import com.example.data.AtelierRepository
import com.example.data.BodyProfile
import com.example.data.CuratedCatalog
import com.example.data.FitAnalysisResult
import com.example.data.FitStyle
import com.example.data.GarmentCategory
import com.example.data.GarmentItem
import com.example.data.LightingMode
import com.example.data.SavedLookEntity
import com.example.data.UserProfileCloudRepository
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DrapeArViewModel"

sealed interface TryOnUiState {
    data object Idle : TryOnUiState
    data class Loading(val stageText: String) : TryOnUiState
    data class Success(
        val resultBitmap: Bitmap,
        val beforeBitmap: Bitmap,
        val garmentName: String,
        val recommendedSize: String,
        val fitStyle: FitStyle,
        val isSaved: Boolean = false
    ) : TryOnUiState
    data class Error(val message: String) : TryOnUiState
}

sealed interface FitAnalysisUiState {
    data object Idle : FitAnalysisUiState
    data object Loading : FitAnalysisUiState
    data class Success(val result: FitAnalysisResult) : FitAnalysisUiState
    data class Error(val message: String) : FitAnalysisUiState
}

data class StudioSelectionState(
    val personBitmap: Bitmap? = null,
    val personSourceLabel: String = "Add your photo",
    val garmentBitmap: Bitmap? = null,
    val selectedGarment: GarmentItem? = CuratedCatalog.items.firstOrNull(),
    val garmentSourceLabel: String = CuratedCatalog.items.firstOrNull()?.name ?: "Choose outfit photo",
    val fitStyle: FitStyle = FitStyle.REGULAR,
    val lightingMode: LightingMode = LightingMode.MATCH_PHOTO,
    val selectedSizeCode: String = "M"
)

class DrapeArViewModel(
    application: Application,
    private val currentUserId: String
) : AndroidViewModel(application) {
    private val repository = AtelierRepository(application)
    private val cloudProfileRepo = UserProfileCloudRepository(application)
    private val aiEngine = VirtualTryOnAiEngine()

    val bodyProfile: StateFlow<BodyProfile> = repository.bodyProfile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BodyProfile()
    )

    val allGarments: StateFlow<List<GarmentItem>> = repository.allGarments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CuratedCatalog.items
    )

    val userGarments: StateFlow<List<GarmentItem>> = repository.userGarments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val savedLooks: StateFlow<List<SavedLookEntity>> = repository.savedLooks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _mirrorGarment = MutableStateFlow<GarmentItem?>(CuratedCatalog.items.firstOrNull())
    val mirrorGarment: StateFlow<GarmentItem?> = _mirrorGarment.asStateFlow()

    private val _studioSelection = MutableStateFlow(StudioSelectionState())
    val studioSelection: StateFlow<StudioSelectionState> = _studioSelection.asStateFlow()

    private val _tryOnState = MutableStateFlow<TryOnUiState>(TryOnUiState.Idle)
    val tryOnState: StateFlow<TryOnUiState> = _tryOnState.asStateFlow()

    private val _fitAnalysisState = MutableStateFlow<FitAnalysisUiState>(FitAnalysisUiState.Idle)
    val fitAnalysisState: StateFlow<FitAnalysisUiState> = _fitAnalysisState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        CuratedCatalog.items.firstOrNull()?.let { preloadGarmentIntoStudio(it, announce = false) }
        viewModelScope.launch {
            bodyProfile.collect { profile ->
                _studioSelection.update { current ->
                    current.copy(selectedSizeCode = profile.recommendedSize.code)
                }
            }
        }
        // Sync signed-in user's body sizing profile from Firestore
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                var initializedDefault = false
                cloudProfileRepo.observeProfile(currentUserId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Cloud sizing sync unavailable: ${(firestoreError ?: error).message}")
                    }
                    .collect { cloudProfile ->
                        if (cloudProfile != null) {
                            initializedDefault = true
                            repository.saveBodyProfile(cloudProfile)
                        } else if (!initializedDefault) {
                            initializedDefault = true
                            val initialProfile = repository.bodyProfile.first()
                            cloudProfileRepo.saveProfile(initialProfile)
                        }
                    }
            }
        }
    }

    fun clearToastMessage() {
        _toastMessage.value = null
    }

    fun selectMirrorGarment(garment: GarmentItem) {
        _mirrorGarment.value = garment
    }

    fun preloadGarmentIntoStudio(garment: GarmentItem, announce: Boolean = true) {
        _studioSelection.update {
            it.copy(
                selectedGarment = garment,
                garmentSourceLabel = garment.name
            )
        }
        viewModelScope.launch {
            val bitmap = when {
                garment.imageResId != null ->
                    ImageUtils.decodeScaledBitmapFromResource(getApplication(), garment.imageResId)
                !garment.imagePath.isNullOrBlank() ->
                    ImageUtils.decodeScaledBitmapFromPath(garment.imagePath)
                else -> null
            }
            if (bitmap != null) {
                _studioSelection.update {
                    it.copy(
                        garmentBitmap = bitmap,
                        selectedGarment = garment,
                        garmentSourceLabel = garment.name
                    )
                }
                _tryOnState.value = TryOnUiState.Idle
                _fitAnalysisState.value = FitAnalysisUiState.Idle
                if (announce) _toastMessage.value = "${garment.name} loaded into Try-On"
            }
        }
    }

    fun loadSampleModelPhoto() {
        viewModelScope.launch {
            val bitmap = ImageUtils.decodeScaledBitmapFromResource(
                context = getApplication(),
                resId = R.drawable.img_sample_model
            )
            if (bitmap != null) {
                _studioSelection.update {
                    it.copy(
                        personBitmap = bitmap,
                        personSourceLabel = "Studio Sample Model"
                    )
                }
                _tryOnState.value = TryOnUiState.Idle
                _fitAnalysisState.value = FitAnalysisUiState.Idle
            }
        }
    }

    fun setPersonPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = ImageUtils.decodeScaledBitmapFromUri(getApplication(), uri)
            if (bitmap != null) {
                _studioSelection.update {
                    it.copy(
                        personBitmap = bitmap,
                        personSourceLabel = "Your Gallery Photo"
                    )
                }
                _tryOnState.value = TryOnUiState.Idle
                _fitAnalysisState.value = FitAnalysisUiState.Idle
            } else {
                _toastMessage.value = "Could not load selected photo."
            }
        }
    }

    fun setPersonPhotoFromCamera(bitmap: Bitmap, label: String = "AR Mirror Capture") {
        _studioSelection.update {
            it.copy(
                personBitmap = bitmap,
                personSourceLabel = label
            )
        }
        _tryOnState.value = TryOnUiState.Idle
        _fitAnalysisState.value = FitAnalysisUiState.Idle
    }

    fun setGarmentPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = ImageUtils.decodeScaledBitmapFromUri(getApplication(), uri)
            if (bitmap != null) {
                _studioSelection.update {
                    it.copy(
                        garmentBitmap = bitmap,
                        selectedGarment = null,
                        garmentSourceLabel = "Uploaded Garment"
                    )
                }
                _tryOnState.value = TryOnUiState.Idle
                _fitAnalysisState.value = FitAnalysisUiState.Idle
            } else {
                _toastMessage.value = "Could not load clothing photo."
            }
        }
    }

    fun setFitStyle(fitStyle: FitStyle) {
        _studioSelection.update { it.copy(fitStyle = fitStyle) }
    }

    fun setLightingMode(mode: LightingMode) {
        _studioSelection.update { it.copy(lightingMode = mode) }
    }

    fun setSelectedSizeCode(code: String) {
        _studioSelection.update { it.copy(selectedSizeCode = code) }
    }

    fun generateRealisticTryOn() {
        val selection = _studioSelection.value
        val person = selection.personBitmap
        val garment = selection.garmentBitmap

        if (person == null) {
            _toastMessage.value = "Add your photo or tap Sample Model first."
            return
        }
        if (garment == null) {
            _toastMessage.value = "Select or upload a clothing photo first."
            return
        }

        val garmentName = selection.garmentSourceLabel
        val garmentDesc = selection.selectedGarment?.let {
            "${it.name}, ${it.fabricNote}, color ${it.colorName}"
        } ?: garmentName
        val profile = bodyProfile.value

        viewModelScope.launch {
            _tryOnState.value = TryOnUiState.Loading("Draping garment & matching lighting…")
            try {
                val resultBitmap = aiEngine.generateRealisticTryOn(
                    personBitmap = person,
                    garmentBitmap = garment,
                    garmentDescription = garmentDesc,
                    fitStyle = selection.fitStyle,
                    lightingMode = selection.lightingMode,
                    selectedSizeCode = selection.selectedSizeCode,
                    bodyProfile = profile
                )
                _tryOnState.value = TryOnUiState.Success(
                    resultBitmap = resultBitmap,
                    beforeBitmap = person,
                    garmentName = garmentName,
                    recommendedSize = selection.selectedSizeCode,
                    fitStyle = selection.fitStyle,
                    isSaved = false
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Try-on image generation timed out", e)
                _tryOnState.value = TryOnUiState.Error(
                    "Rendering timed out after 90 seconds. Check your connection and retry."
                )
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Quota exceeded during try-on generation", e)
                _tryOnState.value = TryOnUiState.Error(
                    "AI image quota exceeded. Please try again shortly or verify Firebase Blaze billing."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Try-on image generation failed", e)
                _tryOnState.value = TryOnUiState.Error(
                    e.localizedMessage ?: "Virtual try-on failed. Please retry."
                )
            }
        }
    }

    fun analyzeFitAndSizing() {
        val selection = _studioSelection.value
        val person = selection.personBitmap
        val garment = selection.garmentBitmap

        if (person == null || garment == null) {
            _toastMessage.value = "Pair both your photo and an outfit photo to analyze fit."
            return
        }

        viewModelScope.launch {
            _fitAnalysisState.value = FitAnalysisUiState.Loading
            try {
                val analysis = aiEngine.analyzeFitAndSize(
                    personBitmap = person,
                    garmentBitmap = garment,
                    garmentName = selection.garmentSourceLabel,
                    fitStyle = selection.fitStyle,
                    bodyProfile = bodyProfile.value
                )
                _fitAnalysisState.value = FitAnalysisUiState.Success(analysis)
                _studioSelection.update { it.copy(selectedSizeCode = analysis.recommendedSize) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Fit analysis timed out", e)
                _fitAnalysisState.value = FitAnalysisUiState.Error(
                    "Fit analysis timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fit analysis failed", e)
                _fitAnalysisState.value = FitAnalysisUiState.Error(
                    e.localizedMessage ?: "Could not analyze fit."
                )
            }
        }
    }

    fun saveCurrentTryOnLook() {
        val current = _tryOnState.value as? TryOnUiState.Success ?: return
        if (current.isSaved) {
            _toastMessage.value = "Already saved in your Wardrobe"
            return
        }
        val fitResult = (_fitAnalysisState.value as? FitAnalysisUiState.Success)?.result
        viewModelScope.launch {
            val saved = repository.saveTryOnLook(
                resultBitmap = current.resultBitmap,
                beforeBitmap = current.beforeBitmap,
                title = current.garmentName,
                garmentName = current.garmentName,
                recommendedSize = current.recommendedSize,
                fitStyle = current.fitStyle,
                fitAnalysis = fitResult
            )
            if (saved != null) {
                _tryOnState.value = current.copy(isSaved = true)
                if (currentUserId.isNotBlank()) {
                    cloudProfileRepo.syncSavedLookMetadata(saved)
                }
                _toastMessage.value = "Saved to your Wardrobe"
            } else {
                _toastMessage.value = "Failed to save try-on photo."
            }
        }
    }

    fun addUserGarment(uri: Uri, name: String, category: GarmentCategory, fabricNote: String) {
        viewModelScope.launch {
            val item = repository.addUserGarmentFromUri(
                uri = uri,
                name = name,
                category = category,
                fabricNote = fabricNote
            )
            if (item != null) {
                _mirrorGarment.value = item
                if (currentUserId.isNotBlank()) {
                    cloudProfileRepo.syncGarmentMetadata(item)
                }
                _toastMessage.value = "Added \"${item.name}\" to closet"
            } else {
                _toastMessage.value = "Could not save garment photo."
            }
        }
    }

    fun deleteUserGarment(item: GarmentItem) {
        viewModelScope.launch {
            repository.deleteUserGarment(item)
            if (currentUserId.isNotBlank() && item.isUserAdded) {
                cloudProfileRepo.deleteGarmentMetadata(item.id)
            }
            _toastMessage.value = "Removed from closet"
        }
    }

    fun deleteSavedLook(look: SavedLookEntity) {
        viewModelScope.launch {
            repository.deleteSavedLook(look)
            if (currentUserId.isNotBlank()) {
                cloudProfileRepo.deleteSavedLookMetadata(look.id)
            }
            _toastMessage.value = "Look deleted"
        }
    }

    fun updateBodyProfile(profile: BodyProfile) {
        viewModelScope.launch {
            repository.saveBodyProfile(profile)
            if (currentUserId.isNotBlank()) {
                val cloudResult = cloudProfileRepo.saveProfile(profile)
                if (cloudResult.isSuccess) {
                    _toastMessage.value = "Synced measurements · Size ${profile.recommendedSize.code}"
                } else {
                    _toastMessage.value = "Saved locally (cloud sync pending)"
                }
            } else {
                _toastMessage.value = "Measurements updated · Size ${profile.recommendedSize.code}"
            }
        }
    }

    fun shareCurrentResult() {
        val current = _tryOnState.value as? TryOnUiState.Success ?: return
        viewModelScope.launch {
            ImageUtils.shareBitmap(
                context = getApplication(),
                bitmap = current.resultBitmap,
                caption = "Drape AR Virtual Try-On — ${current.garmentName} (Size ${current.recommendedSize}, ${current.fitStyle.label} Fit)"
            )
        }
    }

    fun shareSavedLook(look: SavedLookEntity) {
        ImageUtils.shareImage(
            context = getApplication(),
            filePath = look.resultImagePath,
            caption = "Drape AR Virtual Try-On — ${look.garmentName} (Size ${look.recommendedSize}, ${look.fitStyle} Fit)"
        )
    }

    companion object {
        fun provideFactory(application: Application, userId: String): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    DrapeArViewModel(application = application, currentUserId = userId)
                }
            }
    }
}
