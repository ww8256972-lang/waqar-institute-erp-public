package com.waqar.institute.data.sync

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.waqar.institute.ui.state.EnterprisePortalIntent
import com.waqar.institute.ui.state.ReactiveUdfStateFlowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

data class IdempotentMutationOperation(
    val idempotencyKey: String,
    val collectionPath: String,
    val documentId: String,
    val payload: Map<String, Any?>,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    /** UID that enqueued the mutation; prevents replay under a different account. */
    val actorUid: String = ""
)

/**
 * Idempotent Offline Mutation Queue & Conflict-Resolution Engine (`IdempotentSyncManager.kt`).
 *
 * Guarantees that any fee payment, attendance mark, or exam submission queued during a network
 * drop is assigned a deterministic SHA-256 idempotency token over canonical sorted payload keys,
 * deduplicated with last-write-wins timestamp conflict resolution, and committed to Cloud Firestore
 * in chunked batches (<= 450 operations per batch) with `SetOptions.merge()`.
 */
object IdempotentSyncManager {

    private const val MAX_FIRESTORE_BATCH_OPS = 450
    private const val PENDING_MUTATIONS_KEY = "idempotent_sync_pending_mutations_v1"
    private const val JSON_TYPE_KEY = "__wci_sync_type"
    private val queueLock = Any()
    private val flushMutex = Mutex()

    fun generateIdempotencyToken(
        collection: String,
        entityId: String,
        logicalTimestampOrSlot: String
    ): String {
        val raw = "$collection|$entityId|$logicalTimestampOrSlot"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(14).joinToString("") { "%02x".format(it) }
    }

    /**
     * Computes a deterministic SHA-256 hex digest over sorted key=value pairs of the payload,
     * avoiding JVM `Map.hashCode()` collisions across processes/devices.
     */
    fun canonicalPayloadDigest(payload: Map<String, Any?>): String {
        val canonical = payload.entries
            .filter { it.key != "idempotencyToken" && it.key != "updatedAt" }
            .sortedBy { it.key }
            .joinToString("|") { (k, v) -> "$k=${v?.toString().orEmpty()}" }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }

    fun enqueueIdempotentMutation(
        context: Context,
        collectionPath: String,
        documentId: String,
        payload: Map<String, Any?>,
        mutationTimestampMs: Long = System.currentTimeMillis()
    ): String {
        val cleanPayload = payload.filterKeys { it != "idempotencyToken" && it != "updatedAt" }
        val payloadHash = canonicalPayloadDigest(cleanPayload)
        val token = generateIdempotencyToken(collectionPath, documentId, payloadHash)
        val actorUid = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("")
        val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext)

        synchronized(queueLock) {
            val queued = loadQueue(prefs)
            val existing = queued.firstOrNull {
                it.collectionPath == collectionPath && it.documentId == documentId
            }
            if (existing != null && mutationTimestampMs < existing.createdAtEpochMs) {
                return existing.idempotencyKey
            }
            val updatedQueue = queued.filterNot {
                it.collectionPath == collectionPath && it.documentId == documentId
            } + IdempotentMutationOperation(
                idempotencyKey = token,
                collectionPath = collectionPath,
                documentId = documentId,
                payload = cleanPayload,
                createdAtEpochMs = mutationTimestampMs,
                actorUid = actorUid
            )
            persistQueue(prefs, updatedQueue)
            ReactiveUdfStateFlowManager.dispatch(
                EnterprisePortalIntent.UpdatePendingMutations(updatedQueue.size)
            )
        }
        return token
    }

    suspend fun flushPendingMutations(
        context: Context,
        firestore: FirebaseFirestore =
            com.example.data.firestore.InstituteRepository.getConfiguredFirestore(context.applicationContext)
    ): Int = withContext(Dispatchers.IO) {
        flushMutex.withLock {
            val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext)
            try {
                val currentUid = runCatching {
                    com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                }.getOrDefault("")
                // Only replay mutations owned by the active account (legacy entries without
                // an actor stay eligible for backward compatibility).
                val snapshot = synchronized(queueLock) {
                    loadQueue(prefs).filter {
                        it.actorUid.isBlank() || (currentUid.isNotBlank() && it.actorUid == currentUid)
                    }
                }
                var committed = 0
                for (chunk in snapshot.chunked(MAX_FIRESTORE_BATCH_OPS)) {
                    val batch = firestore.batch()
                    chunk.forEach { op ->
                        val ref = firestore.collection(op.collectionPath).document(op.documentId)
                        batch.set(
                            ref,
                            op.payload + ("idempotencyToken" to op.idempotencyKey),
                            SetOptions.merge()
                        )
                    }
                    batch.commit().await()
                    committed += chunk.size
                    synchronized(queueLock) {
                        val committedKeys = chunk.mapTo(hashSetOf()) { it.idempotencyKey }
                        val remaining = loadQueue(prefs).filterNot { it.idempotencyKey in committedKeys }
                        persistQueue(prefs, remaining)
                    }
                }
                if (committed > 0) {
                    ReactiveUdfStateFlowManager.dispatch(
                        EnterprisePortalIntent.MarkBackgroundSyncCompleted(System.currentTimeMillis())
                    )
                }
                committed
            } finally {
                synchronized(queueLock) {
                    ReactiveUdfStateFlowManager.dispatch(
                        EnterprisePortalIntent.UpdatePendingMutations(loadQueue(prefs).size)
                    )
                }
            }
        }
    }

    private fun loadQueue(prefs: android.content.SharedPreferences): List<IdempotentMutationOperation> {
        val raw = prefs.getString(PENDING_MUTATIONS_KEY, "[]") ?: "[]"
        return try {
            val json = JSONArray(raw)
            List(json.length()) { index ->
                val operation = json.getJSONObject(index)
                val payload = decodeValue(operation.getJSONObject("payload")) as? Map<String, Any?>
                    ?: throw IllegalStateException("Persisted sync mutation payload is not an object.")
                IdempotentMutationOperation(
                    idempotencyKey = operation.getString("idempotencyKey"),
                    collectionPath = operation.getString("collectionPath"),
                    documentId = operation.getString("documentId"),
                    payload = payload,
                    createdAtEpochMs = operation.getLong("createdAtEpochMs"),
                    actorUid = operation.optString("actorUid", "")
                )
            }
        } catch (error: Exception) {
            throw IllegalStateException("Unable to read encrypted pending sync mutations.", error)
        }
    }

    private fun persistQueue(
        prefs: android.content.SharedPreferences,
        queue: List<IdempotentMutationOperation>
    ) {
        val json = JSONArray().apply {
            queue.forEach { operation ->
                put(
                    JSONObject()
                        .put("idempotencyKey", operation.idempotencyKey)
                        .put("collectionPath", operation.collectionPath)
                        .put("documentId", operation.documentId)
                        .put("payload", encodeValue(operation.payload))
                        .put("createdAtEpochMs", operation.createdAtEpochMs)
                        .put("actorUid", operation.actorUid)
                )
            }
        }
        if (!prefs.edit().putString(PENDING_MUTATIONS_KEY, json.toString()).commit()) {
            throw IllegalStateException("Unable to persist encrypted pending sync mutations.")
        }
    }

    private fun encodeValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is Timestamp -> JSONObject()
            .put(JSON_TYPE_KEY, "timestamp")
            .put("seconds", value.seconds)
            .put("nanoseconds", value.nanoseconds)
        is Map<*, *> -> {
            val entries = JSONObject()
            value.forEach { (key, entryValue) ->
                require(key is String) { "Sync payload map keys must be strings." }
                entries.put(key, encodeValue(entryValue))
            }
            JSONObject().put(JSON_TYPE_KEY, "map").put("entries", entries)
        }
        is Iterable<*> -> JSONObject().put(
            JSON_TYPE_KEY,
            "list"
        ).put("values", JSONArray().apply { value.forEach { put(encodeValue(it)) } })
        is Array<*> -> JSONObject().put(
            JSON_TYPE_KEY,
            "list"
        ).put("values", JSONArray().apply { value.forEach { put(encodeValue(it)) } })
        is String, is Number, is Boolean -> value
        else -> throw IllegalArgumentException("Unsupported encrypted sync payload value: ${value::class.java.name}")
    }

    private fun decodeValue(value: Any?): Any? = when (value) {
        JSONObject.NULL -> null
        is JSONObject -> when (value.getString(JSON_TYPE_KEY)) {
            "timestamp" -> Timestamp(value.getLong("seconds"), value.getInt("nanoseconds"))
            "map" -> {
                val entries = value.getJSONObject("entries")
                buildMap {
                    val keys = entries.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        put(key, decodeValue(entries.get(key)))
                    }
                }
            }
            "list" -> {
                val values = value.getJSONArray("values")
                List(values.length()) { decodeValue(values.get(it)) }
            }
            else -> throw IllegalStateException("Unknown persisted sync payload value type.")
        }
        else -> value
    }

    internal fun pendingMutationCountForTests(context: Context): Int {
        val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext)
        return synchronized(queueLock) { loadQueue(prefs).size }
    }

    internal fun clearPendingMutationsForTests(context: Context) {
        val prefs = com.example.security.HardwareKeystoreVault.openEncryptedPreferences(context.applicationContext)
        synchronized(queueLock) { persistQueue(prefs, emptyList()) }
    }
}
