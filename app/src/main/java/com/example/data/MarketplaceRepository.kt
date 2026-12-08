package com.example.data

import com.example.model.ApparelDesign
import com.example.model.MarketplaceCategory
import com.example.model.MarketplaceTemplate
import com.example.model.SavedTemplate
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
import kotlinx.coroutines.tasks.await

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Marketplace.")
    }

    fun observePublicTemplates(): Flow<List<MarketplaceTemplate>> = flow {
        val uid = requireUserId()
        val path = "marketplace_templates"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .limit(60)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MarketplaceTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeSavedTemplates(userId: String): Flow<List<SavedTemplate>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch; refusing cross-user listener." }
        val path = "users/$uid/saved_templates"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("saved_templates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.savedAt ?: Timestamp(0, 0) }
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

    suspend fun publishTemplate(
        design: ApparelDesign,
        creatorName: String,
        description: String,
        category: MarketplaceCategory
    ): Result<String> {
        var docPath = "marketplace_templates"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("marketplace_templates").document()
            docPath = docRef.path
            val safeCreator = creatorName.trim().ifBlank { "Studio Creator" }.take(40)
            val safeTitle = design.title.trim().ifBlank { "Untitled Drop" }.take(60)
            val safeDesc = description.trim().take(180)
            val payload = mapOf(
                "creatorId" to uid,
                "creatorName" to safeCreator,
                "visibility" to "PUBLIC",
                "title" to safeTitle,
                "description" to safeDesc,
                "categoryTag" to category.name,
                "garmentType" to design.resolvedGarmentType().name,
                "fit" to design.resolvedFit().name,
                "sizeTag" to design.resolvedSizeTag().name,
                "garmentColorHex" to design.garmentColorHex,
                "garmentColorName" to design.garmentColorName.trim().ifBlank { "Custom" }.take(40),
                "layers" to design.layers.take(24).map { it.toMap() },
                "saveCount" to 0L,
                "useCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTemplate(template: MarketplaceTemplate): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        var docPath = "users/$uid/saved_templates/${template.id}"
        return try {
            val verifiedUid = requireUserId()
            require(template.id.isNotBlank()) { "Template ID must not be blank" }
            val savedRef = db.collection("users")
                .document(verifiedUid)
                .collection("saved_templates")
                .document(template.id)
            docPath = savedRef.path

            val payload = mapOf(
                "userId" to verifiedUid,
                "sourceTemplateId" to template.id,
                "creatorName" to template.creatorName.trim().ifBlank { "Studio Creator" }.take(40),
                "title" to template.title.trim().ifBlank { "Saved Template" }.take(60),
                "categoryTag" to template.resolvedCategory().name,
                "garmentType" to template.resolvedGarmentType().name,
                "fit" to template.resolvedFit().name,
                "sizeTag" to template.resolvedSizeTag().name,
                "garmentColorHex" to template.garmentColorHex,
                "garmentColorName" to template.garmentColorName.trim().ifBlank { "Custom" }.take(40),
                "layers" to template.layers.take(24).map { it.toMap() },
                "savedAt" to FieldValue.serverTimestamp()
            )
            savedRef.set(payload).await()

            // Increment community saveCount on the public template
            val tplRef = db.collection("marketplace_templates").document(template.id)
            try {
                tplRef.update(
                    mapOf(
                        "saveCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (counterErr: CancellationException) {
                throw counterErr
            } catch (counterErr: Exception) {
                handleFirestoreError(counterErr, OperationType.UPDATE, tplRef.path)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unsaveTemplate(templateId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        var docPath = "users/$uid/saved_templates/$templateId"
        return try {
            val verifiedUid = requireUserId()
            require(templateId.isNotBlank()) { "Template ID must not be blank" }
            val ref = db.collection("users")
                .document(verifiedUid)
                .collection("saved_templates")
                .document(templateId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTemplateUse(templateId: String): Result<Unit> {
        val docPath = "marketplace_templates/$templateId"
        return try {
            requireUserId()
            require(templateId.isNotBlank()) { "Template ID must not be blank" }
            db.collection("marketplace_templates")
                .document(templateId)
                .update(
                    mapOf(
                        "useCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublishedTemplate(templateId: String): Result<Unit> {
        val docPath = "marketplace_templates/$templateId"
        return try {
            requireUserId()
            require(templateId.isNotBlank()) { "Template ID must not be blank" }
            db.collection("marketplace_templates")
                .document(templateId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
