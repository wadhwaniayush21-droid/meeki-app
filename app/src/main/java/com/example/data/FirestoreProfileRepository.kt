package com.example.data

import android.content.Context
import com.example.R
import com.example.core.BleProtocol
import com.example.core.KeychainSettings
import com.example.core.UserProfileFirestore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class FirestoreProfileRepository(private val db: FirebaseFirestore) {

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

    fun observeProfile(expectedUid: String): Flow<UserProfileFirestore?> = flow {
        if (expectedUid.isBlank() || auth.currentUser?.uid != expectedUid) {
            emit(null)
            return@flow
        }
        val path = "users/$expectedUid"
        emitAll(
            db.collection("users").document(expectedUid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfileFirestore::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun upsertProfile(settings: KeychainSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().awaitResult()
            val sanitizedPackages = settings.enabledPackages
                .filter { it.isNotBlank() && it.length <= 100 }
                .take(30)
            val safeDate = settings.petCountDate.ifBlank { BleProtocol.todayIsoDate() }.take(16)
            val displayName = (user?.displayName ?: "").take(80)
            val email = (user?.email ?: "").take(120)

            if (!snapshot.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "emergencyPhone" to settings.emergencyPhone.take(32),
                    "weatherCity" to settings.weatherCity.take(64),
                    "quietHoursEnabled" to settings.quietHoursEnabled,
                    "quietStartMinutes" to settings.quietStartMinutes.coerceIn(0, 1439),
                    "quietEndMinutes" to settings.quietEndMinutes.coerceIn(0, 1439),
                    "enabledPackages" to sanitizedPackages,
                    "petCountToday" to settings.petCountToday.coerceIn(0, 100000),
                    "petCountDate" to safeDate,
                    "focusSessions" to settings.focusSessions.coerceIn(0, 100000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).awaitResult()
            } else {
                val updatePayload = mapOf(
                    "displayName" to displayName,
                    "email" to email,
                    "emergencyPhone" to settings.emergencyPhone.take(32),
                    "weatherCity" to settings.weatherCity.take(64),
                    "quietHoursEnabled" to settings.quietHoursEnabled,
                    "quietStartMinutes" to settings.quietStartMinutes.coerceIn(0, 1439),
                    "quietEndMinutes" to settings.quietEndMinutes.coerceIn(0, 1439),
                    "enabledPackages" to sanitizedPackages,
                    "petCountToday" to settings.petCountToday.coerceIn(0, 100000),
                    "petCountDate" to safeDate,
                    "focusSessions" to settings.focusSessions.coerceIn(0, 100000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).awaitResult()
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
