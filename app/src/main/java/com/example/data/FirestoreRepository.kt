package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AuditItem
import com.example.model.BrandWorkspace
import com.example.model.ChatMessage
import com.example.model.CreatorProfile
import com.example.model.ScheduledPost
import com.example.model.SocialAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
import java.util.UUID

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your studio.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    // ---------------- Observations ----------------

    fun observeProfile(userId: String): Flow<CreatorProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    snap.toObject(CreatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId); throw error }
        )
    }

    fun observeWorkspaces(userId: String): Flow<List<BrandWorkspace>> = flow {
        val path = "users/$userId/workspaces"
        emitAll(
            userDoc(userId).collection("workspaces")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BrandWorkspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeAccounts(userId: String): Flow<List<SocialAccount>> = flow {
        val path = "users/$userId/accounts"
        emitAll(
            userDoc(userId).collection("accounts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SocialAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observePosts(userId: String): Flow<List<ScheduledPost>> = flow {
        val path = "users/$userId/posts"
        emitAll(
            userDoc(userId).collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ScheduledPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { if (it.scheduledAtEpochMs > 0) it.scheduledAtEpochMs else Long.MAX_VALUE }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeAudits(userId: String): Flow<List<AuditItem>> = flow {
        val path = "users/$userId/audits"
        emitAll(
            userDoc(userId).collection("audits")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/messages"
        emitAll(
            userDoc(userId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // ---------------- Initial Studio Bootstrap ----------------

    suspend fun ensureStudioInitialized(displayName: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profileRef = userDoc(uid)
        return try {
            val existing = profileRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }
            val safeName = displayName?.takeIf { it.isNotBlank() }?.take(60) ?: "Creator Studio"
            val defaultWsId = "ws_main"

            profileRef.set(
                mapOf(
                    "userId" to uid,
                    "channelName" to "$safeName Studio",
                    "niche" to "Tech & Content Growth",
                    "activeWorkspaceId" to defaultWsId,
                    "language" to "HINGLISH",
                    "autonomyMode" to "ASK_FIRST",
                    "monitorEnabled" to true,
                    "watchHours" to 0L,
                    "shortsViews90d" to 0L,
                    "streakDays" to 0L,
                    "growthTips" to listOf("Hook viewers inside the first 2.5 seconds."),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            profileRef.collection("workspaces").document(defaultWsId).set(
                mapOf(
                    "userId" to uid,
                    "name" to "Main Channel",
                    "niche" to "Tech & Content Growth",
                    "brandVoice" to "Respectful, sharp broadcast manager speaking Roman Urdu & English.",
                    "primaryPlatform" to "YOUTUBE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val platforms = listOf(
                Triple("acc_youtube_main", "YOUTUBE", "8:00 PM - 10:00 PM"),
                Triple("acc_tiktok_main", "TIKTOK", "7:00 PM - 9:30 PM"),
                Triple("acc_instagram_main", "INSTAGRAM", "9:00 PM - 11:00 PM")
            )
            platforms.forEach { (accId, platform, window) ->
                profileRef.collection("accounts").document(accId).set(
                    mapOf(
                        "userId" to uid,
                        "workspaceId" to defaultWsId,
                        "platform" to platform,
                        "handle" to "",
                        "displayName" to "",
                        "bioNote" to "",
                        "bestWindow" to window,
                        "autoPostEnabled" to false,
                        "syncMode" to "PLANNING_SHARESHEET",
                        "subscribers" to 0L,
                        "totalViews" to 0L,
                        "videoCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Welcome message from AI Manager
            profileRef.collection("messages").document(newId("msg")).set(
                mapOf(
                    "userId" to uid,
                    "workspaceId" to defaultWsId,
                    "role" to "ASSISTANT",
                    "content" to "Assalam-o-Alaikum Sir! Main aapka CreatorPilot AI Studio Manager hoon. 24/7 monitor active hai — jab bhi YouTube, TikTok ya Instagram mein koi gap, missing handle, ya weak SEO milega main aapko foran alert kar doonga. Aap seedha apna video attach karke bhej sakte hain ya bol kar command de sakte hain!",
                    "attachedVideoUri" to "",
                    "attachedVideoName" to "",
                    "attachedVideoDurationMs" to 0L,
                    "actionType" to "",
                    "actionSummary" to "",
                    "actionPayload" to "",
                    "actionStatus" to "NONE",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    // ---------------- Profile Updates ----------------

    suspend fun updateProfile(updates: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safeUpdates = updates.toMutableMap().apply {
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- Workspaces ----------------

    suspend fun createWorkspace(name: String, niche: String, brandVoice: String, primaryPlatform: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = newId("ws")
        val path = "users/$uid/workspaces/$id"
        return try {
            userDoc(uid).collection("workspaces").document(id).set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(80).ifBlank { "New Channel" },
                    "niche" to niche.trim().take(80).ifBlank { "General" },
                    "brandVoice" to brandVoice.trim().take(500),
                    "primaryPlatform" to (primaryPlatform.uppercase().takeIf { it in listOf("YOUTUBE", "TIKTOK", "INSTAGRAM") } ?: "YOUTUBE"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---------------- Accounts ----------------

    suspend fun upsertAccount(account: SocialAccount): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = account.id.ifBlank { newId("acc") }
        val path = "users/$uid/accounts/$id"
        return try {
            val ref = userDoc(uid).collection("accounts").document(id)
            val exists = ref.get().await().exists()
            if (exists) {
                ref.update(
                    mapOf(
                        "workspaceId" to account.workspaceId.take(64).ifBlank { "ws_main" },
                        "platform" to account.platform,
                        "handle" to account.handle.trim().take(80),
                        "displayName" to account.displayName.trim().take(100),
                        "bioNote" to account.bioNote.trim().take(500),
                        "bestWindow" to account.bestWindow.trim().take(80),
                        "autoPostEnabled" to account.autoPostEnabled,
                        "syncMode" to account.syncMode,
                        "subscribers" to account.subscribers.coerceAtLeast(0L),
                        "totalViews" to account.totalViews.coerceAtLeast(0L),
                        "videoCount" to account.videoCount.coerceAtLeast(0L),
                        "lastSyncedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "workspaceId" to account.workspaceId.take(64).ifBlank { "ws_main" },
                        "platform" to account.platform,
                        "handle" to account.handle.trim().take(80),
                        "displayName" to account.displayName.trim().take(100),
                        "bioNote" to account.bioNote.trim().take(500),
                        "bestWindow" to account.bestWindow.trim().take(80),
                        "autoPostEnabled" to account.autoPostEnabled,
                        "syncMode" to account.syncMode,
                        "subscribers" to account.subscribers.coerceAtLeast(0L),
                        "totalViews" to account.totalViews.coerceAtLeast(0L),
                        "videoCount" to account.videoCount.coerceAtLeast(0L),
                        "lastSyncedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ---------------- Posts ----------------

    suspend fun savePost(post: ScheduledPost): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = post.id.ifBlank { newId("post") }
        val path = "users/$uid/posts/$id"
        return try {
            val ref = userDoc(uid).collection("posts").document(id)
            val safeTags = post.tags.map { it.trim() }.filter { it.isNotBlank() }.take(40)
            val exists = ref.get().await().exists()
            val common = mapOf(
                "workspaceId" to post.workspaceId.take(64).ifBlank { "ws_main" },
                "platform" to (post.platform.uppercase().takeIf { it in listOf("YOUTUBE", "TIKTOK", "INSTAGRAM", "ALL") } ?: "YOUTUBE"),
                "title" to post.title.trim().take(200).ifBlank { "Untitled Video" },
                "description" to post.description.take(5000),
                "tags" to safeTags,
                "tiktokCaption" to post.tiktokCaption.take(2200),
                "instagramCaption" to post.instagramCaption.take(2200),
                "thumbnailPrompt" to post.thumbnailPrompt.take(1000),
                "status" to (post.status.uppercase().takeIf { it in listOf("DRAFT", "SCHEDULED", "PUBLISHED") } ?: "DRAFT"),
                "scheduledAtEpochMs" to post.scheduledAtEpochMs.coerceIn(0L, 4102444800000L),
                "scheduledLabel" to post.scheduledLabel.take(80),
                "reminderEnabled" to post.reminderEnabled,
                "videoUri" to post.videoUri.take(1000),
                "videoDurationMs" to post.videoDurationMs.coerceIn(0L, 86400000L),
                "checklistScore" to post.checklistScore.coerceIn(0L, 100L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                ref.update(common).await()
            } else {
                val createPayload = common.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                ref.set(createPayload).await()
            }
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/posts/$postId"
        return try {
            require(postId.isNotBlank())
            userDoc(uid).collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---------------- Audits & Proactive Monitor Alerts ----------------

    suspend fun createAudit(audit: AuditItem): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = audit.id.ifBlank { newId("aud") }
        val path = "users/$uid/audits/$id"
        return try {
            userDoc(uid).collection("audits").document(id).set(
                mapOf(
                    "userId" to uid,
                    "workspaceId" to audit.workspaceId.take(64).ifBlank { "ws_main" },
                    "platform" to (audit.platform.uppercase().takeIf { it in listOf("YOUTUBE", "TIKTOK", "INSTAGRAM", "ALL") } ?: "ALL"),
                    "title" to audit.title.trim().take(200).ifBlank { "Channel Alert" },
                    "issueMessage" to audit.issueMessage.trim().take(1000).ifBlank { "Review recommended." },
                    "fixSuggestion" to audit.fixSuggestion.trim().take(1000).ifBlank { "Open Studio to optimize." },
                    "severity" to (audit.severity.uppercase().takeIf { it in listOf("HIGH_IMPACT", "RECOMMENDED", "TIP") } ?: "RECOMMENDED"),
                    "impactLabel" to audit.impactLabel.take(80),
                    "status" to (audit.status.uppercase().takeIf { it in listOf("PENDING", "APPLIED", "DISMISSED") } ?: "PENDING"),
                    "source" to (audit.source.uppercase().takeIf { it in listOf("AI_AUDIT", "LIVE_MONITOR") } ?: "AI_AUDIT"),
                    "actionTarget" to audit.actionTarget.take(80),
                    "actionValue" to audit.actionValue.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAuditStatus(auditId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/audits/$auditId"
        return try {
            userDoc(uid).collection("audits").document(auditId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------------- Chat Messages ----------------

    suspend fun addMessage(message: ChatMessage): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val id = message.id.ifBlank { newId("msg") }
        val path = "users/$uid/messages/$id"
        return try {
            userDoc(uid).collection("messages").document(id).set(
                mapOf(
                    "userId" to uid,
                    "workspaceId" to message.workspaceId.take(64).ifBlank { "ws_main" },
                    "role" to (message.role.uppercase().takeIf { it in listOf("USER", "ASSISTANT", "SYSTEM_ALERT") } ?: "USER"),
                    "content" to message.content.take(8000).ifBlank { " " },
                    "attachedVideoUri" to message.attachedVideoUri.take(1000),
                    "attachedVideoName" to message.attachedVideoName.take(300),
                    "attachedVideoDurationMs" to message.attachedVideoDurationMs.coerceIn(0L, 86400000L),
                    "actionType" to message.actionType.take(80),
                    "actionSummary" to message.actionSummary.take(1000),
                    "actionPayload" to message.actionPayload.take(6000),
                    "actionStatus" to (message.actionStatus.uppercase().takeIf { it in listOf("NONE", "PENDING", "EXECUTED", "CANCELLED") } ?: "NONE"),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageActionStatus(messageId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/messages/$messageId"
        return try {
            userDoc(uid).collection("messages").document(messageId).update(
                mapOf("actionStatus" to status)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChat(userId: String): Result<Unit> {
        val path = "users/$userId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val docs = userDoc(uid).collection("messages").get().await()
            docs.documents.forEach { it.reference.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
