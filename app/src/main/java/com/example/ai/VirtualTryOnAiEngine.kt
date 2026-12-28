package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.BodyProfile
import com.example.data.FitAnalysisResult
import com.example.data.FitStyle
import com.example.data.LightingMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VirtualTryOnAiEngine"
private const val IMAGE_GEN_TIMEOUT_MS = 90_000L
private const val PRIMARY_FIT_TIMEOUT_MS = 25_000L
private const val FALLBACK_FIT_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class VirtualTryOnAiEngine {

    // Default image-editing model ("Nano Banana 2.1") via Firebase AI Logic.
    // Omitting imageConfig keeps the baseline maximally reliable across SDK versions.
    private val tryOnImageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val fitSchema = Schema.obj(
        properties = mapOf(
            "recommendedSize" to Schema.enumeration(
                values = listOf("XS", "S", "M", "L", "XL", "XXL"),
                description = "Recommended clothing size for the person based on measurements and garment cut"
            ),
            "fitScore" to Schema.integer(
                description = "Overall estimated fit harmony score from 65 to 99"
            ),
            "fitVerdict" to Schema.string(
                description = "Short 3-5 word summary of how the garment will fit, e.g. 'Tailored Shoulder Drape'"
            ),
            "shoulderNote" to Schema.string(
                description = "Concise sentence describing shoulder seam alignment and sleeve length"
            ),
            "torsoDrapeNote" to Schema.string(
                description = "Concise sentence describing chest, waist, and fabric drape behavior"
            ),
            "stylingTip" to Schema.string(
                description = "One practical styling tip for pairing or wearing this garment"
            )
        )
    )

    private fun createFitConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fitSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createFitConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createFitConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun generateRealisticTryOn(
        personBitmap: Bitmap,
        garmentBitmap: Bitmap,
        garmentDescription: String,
        fitStyle: FitStyle,
        lightingMode: LightingMode,
        selectedSizeCode: String,
        bodyProfile: BodyProfile
    ): Bitmap {
        val promptText = buildString {
            appendLine("Create a single photorealistic virtual clothing try-on photograph.")
            appendLine("Image 1 is the person (self photo). Image 2 is the clothing garment ($garmentDescription).")
            appendLine("Dress the person from Image 1 in the exact garment from Image 2.")
            appendLine("Requirements:")
            appendLine("- Preserve the person's exact face, identity, expression, hairstyle, skin tone, hands, body proportions, posture, and lower-body clothing where unaffected.")
            appendLine("- Preserve the exact background environment from Image 1 with natural shadows.")
            appendLine("- Faithfully reproduce every detail of the garment from Image 2: color, fabric texture, weave, buttons, lapels, collar, seams, pockets, pattern, and length.")
            appendLine("- Apply a ${fitStyle.label} silhouette (${fitStyle.promptHint}) calibrated to size $selectedSizeCode for a person approximately ${bodyProfile.heightCm} cm tall with ${bodyProfile.chestCm} cm chest and ${bodyProfile.shoulderCm} cm shoulders.")
            appendLine("- Lighting instruction: ${lightingMode.promptHint}.")
            appendLine("- Render crisp realistic fabric folds, natural contact shadows around neck/arms/waist, and authentic camera depth of field. Output only the edited photograph, no text, no collage, no borders.")
        }

        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            tryOnImageModel.generateContent(
                content {
                    image(personBitmap)
                    image(garmentBitmap)
                    text(promptText)
                }
            )
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("The model did not return a synthesized try-on image. Try clearer, front-facing photos.")
    }

    suspend fun analyzeFitAndSize(
        personBitmap: Bitmap,
        garmentBitmap: Bitmap,
        garmentName: String,
        fitStyle: FitStyle,
        bodyProfile: BodyProfile
    ): FitAnalysisResult {
        val promptText = buildString {
            appendLine("You are an expert fashion tailor and virtual fitting specialist.")
            appendLine("Image 1 is the customer portrait. Image 2 is the garment ($garmentName).")
            appendLine("Customer measurements: Height ${bodyProfile.heightCm} cm, Chest ${bodyProfile.chestCm} cm, Waist ${bodyProfile.waistCm} cm, Shoulder width ${bodyProfile.shoulderCm} cm. Desired drape: ${fitStyle.label}.")
            appendLine("Estimate the best clothing size, fit score, shoulder seam alignment, torso drape, and one concise styling tip.")
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                content {
                    image(personBitmap)
                    image(garmentBitmap)
                    text(promptText)
                }
            ).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Fit analysis returned an empty response.")
        }

        val json = JSONObject(jsonText)
        return FitAnalysisResult(
            recommendedSize = json.optString("recommendedSize", bodyProfile.recommendedSize.code),
            fitScore = json.optInt("fitScore", 90).coerceIn(60, 99),
            fitVerdict = json.optString("fitVerdict", "Balanced Atelier Fit"),
            shoulderNote = json.optString("shoulderNote", "Shoulder seams align cleanly with your frame."),
            torsoDrapeNote = json.optString("torsoDrapeNote", "Expect natural drape with comfortable movement."),
            stylingTip = json.optString("stylingTip", "Pair with neutral tailored trousers for clean proportion.")
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_FIT_TIMEOUT_MS) { block(primaryFitModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary fit model timed out after ${PRIMARY_FIT_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary fit model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_FIT_TIMEOUT_MS) { block(fallbackFitModel) }
    }
}
