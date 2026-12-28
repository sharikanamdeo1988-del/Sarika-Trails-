package com.example.data

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val displayName: String? = null,
    val heightCm: Long = 172L,
    val chestCm: Long = 94L,
    val waistCm: Long = 76L,
    val shoulderCm: Long = 43L,
    val preferredFit: String = FitStyle.REGULAR.name,
    val useMetric: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toBodyProfile(): BodyProfile = BodyProfile(
        heightCm = heightCm.toInt().coerceIn(135, 220),
        chestCm = chestCm.toInt().coerceIn(70, 145),
        waistCm = waistCm.toInt().coerceIn(55, 135),
        shoulderCm = shoulderCm.toInt().coerceIn(32, 60),
        preferredFit = FitStyle.entries.firstOrNull { it.name == preferredFit } ?: FitStyle.REGULAR,
        useMetric = useMetric
    )
}

class UserProfileCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(expectedUid: String): Flow<BodyProfile?> = flow {
        if (expectedUid.isBlank() || auth.currentUser?.uid != expectedUid) {
            emit(null)
            return@flow
        }
        val path = "users/$expectedUid"
        emitAll(
            db.collection("users").document(expectedUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) return@map null
                    snapshot.toObject(
                        UserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toBodyProfile()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProfile(profile: BodyProfile): Result<Unit> {
        val currentUser = auth.currentUser
        val uid = currentUser?.uid
        val docPath = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val height = profile.heightCm.coerceIn(135, 220).toLong()
            val chest = profile.chestCm.coerceIn(70, 145).toLong()
            val waist = profile.waistCm.coerceIn(55, 135).toLong()
            val shoulder = profile.shoulderCm.coerceIn(32, 60).toLong()
            val displayName = currentUser?.displayName?.take(80)?.takeIf { it.isNotBlank() }

            val docRef = db.collection("users").document(activeUid)
            val existing = docRef.get().await()

            if (!existing.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to activeUid,
                    "heightCm" to height,
                    "chestCm" to chest,
                    "waistCm" to waist,
                    "shoulderCm" to shoulder,
                    "preferredFit" to profile.preferredFit.name,
                    "useMetric" to profile.useMetric,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (displayName != null) {
                    createPayload["displayName"] = displayName
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "heightCm" to height,
                    "chestCm" to chest,
                    "waistCm" to waist,
                    "shoulderCm" to shoulder,
                    "preferredFit" to profile.preferredFit.name,
                    "useMetric" to profile.useMetric,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (displayName != null) {
                    updatePayload["displayName"] = displayName
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
