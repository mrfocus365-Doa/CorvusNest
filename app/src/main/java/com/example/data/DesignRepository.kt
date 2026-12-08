package com.example.data

import com.example.model.ApparelDesign
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DesignRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeDesigns(userId: String): Flow<List<ApparelDesign>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch; refusing cross-user listener." }
        val path = "users/$uid/designs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("designs")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ApparelDesign::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createDesign(design: ApparelDesign): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/designs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("designs").document()
            docPath = docRef.path
            val payload = design.toCreateMap(uid)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDesign(design: ApparelDesign): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/designs/${design.id}"
        return try {
            val uid = requireUserId()
            require(design.id.isNotBlank()) { "Design ID must not be blank for update." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("designs")
                .document(design.id)
            docPath = docRef.path
            docRef.update(design.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDesign(designId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/designs/$designId"
        return try {
            val uid = requireUserId()
            require(designId.isNotBlank()) { "Design ID must not be blank for delete." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("designs")
                .document(designId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
