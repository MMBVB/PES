package com.pes.core.memory

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * User-controlled, app-private memory store. The entire document is AES-256-GCM
 * encrypted with a non-exportable AndroidKeyStore key. No plaintext fallback exists.
 */
class EncryptedMemoryStore(
    context: Context,
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
    fileName: String = DEFAULT_FILE_NAME
) {
    private val file = AtomicFile(File(context.applicationContext.filesDir, fileName))
    private val lock = Any()

    fun list(now: Long = System.currentTimeMillis()): List<MemoryItem> = synchronized(lock) {
        val all = readAll()
        val updated = all.map { item ->
            if (item.status == MemoryStatus.CONFIRMED && isExpired(item, now)) {
                item.copy(status = MemoryStatus.EXPIRED, updatedAtEpochMs = now)
            } else item
        }
        if (updated != all) writeAll(updated)
        updated
    }

    fun pendingCandidates(): List<MemoryItem> =
        list().filter { it.status == MemoryStatus.CANDIDATE }.sortedByDescending { it.createdAtEpochMs }

    fun confirmedMemories(now: Long = System.currentTimeMillis()): List<MemoryItem> =
        list(now).filter { it.status == MemoryStatus.CONFIRMED }.sortedByDescending { it.updatedAtEpochMs }

    fun expireDue(now: Long = System.currentTimeMillis()): Int = synchronized(lock) {
        val all = readAll()
        var count = 0
        val updated = all.map { item ->
            if (item.status == MemoryStatus.CONFIRMED && isExpired(item, now)) {
                count++
                item.copy(status = MemoryStatus.EXPIRED, updatedAtEpochMs = now)
            } else item
        }
        if (count > 0) writeAll(updated)
        count
    }

    fun markDisputed(id: String, now: Long = System.currentTimeMillis()): MemoryItem = synchronized(lock) {
        val all = readAll()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "Memory not found." }
        require(all[index].status == MemoryStatus.CONFIRMED) { "Only confirmed memories can be disputed." }
        val value = all[index].copy(status = MemoryStatus.DISPUTED, updatedAtEpochMs = now)
        writeAll(all.toMutableList().also { it[index] = value })
        value
    }

    fun resolveDispute(id: String, confirmed: Boolean, now: Long = System.currentTimeMillis()): MemoryItem = synchronized(lock) {
        val all = readAll()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "Memory not found." }
        require(all[index].status == MemoryStatus.DISPUTED) { "Memory is not disputed." }
        val value = all[index].copy(
            status = if (confirmed) MemoryStatus.CONFIRMED else MemoryStatus.EXPIRED,
            lastConfirmedAtEpochMs = if (confirmed) now else all[index].lastConfirmedAtEpochMs,
            updatedAtEpochMs = now
        )
        writeAll(all.toMutableList().also { it[index] = value })
        value
    }

    fun addCandidate(item: MemoryItem): Boolean = synchronized(lock) {
        require(item.status == MemoryStatus.CANDIDATE)
        val all = readAll()
        require(all.none { it.id == item.id }) { "Memory ID already exists." }
        val normalized = normalizeContent(item.content)
        if (all.any { it.category == item.category && it.status != MemoryStatus.EXPIRED && normalizeContent(it.content) == normalized }) {
            return@synchronized false
        }
        writeAll(all + item)
        true
    }

    fun approve(id: String, now: Long = System.currentTimeMillis()): MemoryItem = synchronized(lock) {
        val all = readAll()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "Memory not found." }
        val approved = all[index].approve(now)
        writeAll(all.toMutableList().also { it[index] = approved })
        approved
    }

    fun edit(id: String, content: String, now: Long = System.currentTimeMillis()): MemoryItem = synchronized(lock) {
        val all = readAll()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "Memory not found." }
        val revised = all[index].revise(content, now)
        writeAll(all.toMutableList().also { it[index] = revised })
        revised
    }

    fun reject(id: String) = delete(id)

    fun delete(id: String) = synchronized(lock) {
        val all = readAll()
        writeAll(all.filterNot { it.id == id })
    }

    /** Small bounded keyword retrieval; candidates and sensitive content are never returned. */
    fun search(query: String, limit: Int = 5, maxChars: Int = 2_000): List<MemoryItem> {
        require(limit in 1..10 && maxChars in 1..4_000)
        val terms = query.trim().lowercase().split(Regex("\\s+")).filter(String::isNotBlank).toSet()
        if (terms.isEmpty()) return emptyList()
        val ranked = confirmedMemories().filter { it.usageScope != MemoryUsageScope.SEARCH_ONLY }.map { item ->
            item to terms.count { term -> item.content.lowercase().contains(term) }
        }.filter { it.second > 0 }.sortedWith(compareByDescending<Pair<MemoryItem, Int>> { it.second }
            .thenByDescending { it.first.lastConfirmedAtEpochMs ?: 0L })
        val result = mutableListOf<MemoryItem>()
        var chars = 0
        for ((item, _) in ranked) {
            if (result.size >= limit || chars + item.content.length > maxChars) continue
            result += item
            chars += item.content.length
        }
        return result
    }

    private fun isExpired(item: MemoryItem, now: Long): Boolean {
        val anchor = item.lastConfirmedAtEpochMs ?: item.createdAtEpochMs
        val retentionMs = when (item.retention) {
            MemoryRetention.UNTIL_DELETED -> return false
            MemoryRetention.SIX_MONTHS -> SIX_MONTHS_MS
            MemoryRetention.ONE_YEAR -> ONE_YEAR_MS
        }
        return now >= anchor && now - anchor >= retentionMs
    }

    private fun normalizeContent(value: String): String =
        value.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun readAll(): List<MemoryItem> {
        if (!file.baseFile.exists()) return emptyList()
        val encrypted = file.openRead().use { it.readBytes() }
        require(encrypted.size > NONCE_BYTES + TAG_BYTES) { "Encrypted memory file is truncated." }
        val nonce = encrypted.copyOfRange(0, NONCE_BYTES)
        val ciphertext = encrypted.copyOfRange(NONCE_BYTES, encrypted.size)
        val plaintext = Cipher.getInstance(TRANSFORMATION).run {
            // Never recreate a missing key while an encrypted file exists. Doing so would
            // permanently replace the only key capable of decrypting the existing data.
            init(Cipher.DECRYPT_MODE, getExistingKey(), GCMParameterSpec(TAG_BITS, nonce))
            doFinal(ciphertext)
        }
        val root = JSONObject(String(plaintext, Charsets.UTF_8))
        val schemaVersion = root.optInt("schema_version", -1)
        require(schemaVersion == SCHEMA_VERSION) { "Unsupported memory schema version: $schemaVersion" }
        val array = root.optJSONArray("items")
            ?: throw IllegalStateException("Encrypted memory document has no items array.")
        val decoded = (0 until array.length()).map { index -> decode(array.getJSONObject(index)) }
        require(decoded.map { it.id }.distinct().size == decoded.size) {
            "Encrypted memory document contains duplicate IDs."
        }
        return decoded
    }

    /**
     * Explicit user-initiated export. Only confirmed, non-sensitive memories are included;
     * internal identifiers and source message IDs are intentionally omitted.
     */
    fun exportConfirmedJson(): String = synchronized(lock) {
        val memories = JSONArray()
        // Apply retention transitions at export time too; an expired record must
        // never leak into an export merely because the screen was left open.
        list().filter {
            it.status == MemoryStatus.CONFIRMED && it.sensitivity == MemorySensitivity.NON_SENSITIVE
        }.forEach { item ->
            memories.put(JSONObject()
                .put("category", item.category.name)
                .put("content", item.content)
                .put("confirmed_at_epoch_ms", item.lastConfirmedAtEpochMs ?: JSONObject.NULL)
                .put("usage_scope", item.usageScope.name)
                .put("retention", item.retention.name))
        }
        JSONObject()
            .put("format", "pes-memory-export")
            .put("version", SCHEMA_VERSION)
            .put("exported_at_epoch_ms", System.currentTimeMillis())
            .put("memories", memories)
            .toString(2)
    }
    private fun writeAll(items: List<MemoryItem>) {
        val root = JSONObject().put("schema_version", SCHEMA_VERSION).put("items", JSONArray().apply {
            items.forEach { put(encode(it)) }
        })
        val plaintext = root.toString().toByteArray(Charsets.UTF_8)
        // AndroidKeyStore generates the randomized GCM IV; caller-provided IVs
        // are rejected by modern Android Keystore implementations.
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val nonce = requireNotNull(cipher.iv) { "AndroidKeyStore did not provide a GCM IV." }
        require(nonce.size == NONCE_BYTES) { "Unexpected AES-GCM IV length." }
        val ciphertext = cipher.doFinal(plaintext)
        val output = file.startWrite()
        try {
            output.write(nonce)
            output.write(ciphertext)
            file.finishWrite(output)
        } catch (failure: Throwable) {
            file.failWrite(output)
            throw failure
        }
    }

    private fun getExistingKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        return store.getKey(keyAlias, null) as? SecretKey
            ?: throw IllegalStateException("Memory encryption key is unavailable; encrypted data was preserved.")
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private fun encode(item: MemoryItem) = JSONObject().apply {
        put("id", item.id); put("category", item.category.name); put("content", item.content)
        put("status", item.status.name); put("created_at", item.createdAtEpochMs)
        put("last_confirmed_at", item.lastConfirmedAtEpochMs ?: JSONObject.NULL)
        put("source_conversation_id", item.sourceConversationId)
        put("source_message_ids", JSONArray(item.sourceMessageIds))
        put("confidence", item.confidence); put("sensitivity", item.sensitivity.name)
        put("usage_scope", item.usageScope.name); put("retention", item.retention.name)
        put("updated_at", item.updatedAtEpochMs)
    }

    private fun decode(json: JSONObject) = MemoryItem(
        id = json.getString("id"),
        category = MemoryCategory.valueOf(json.getString("category")),
        content = json.getString("content"),
        status = MemoryStatus.valueOf(json.getString("status")),
        createdAtEpochMs = json.getLong("created_at"),
        lastConfirmedAtEpochMs = if (json.isNull("last_confirmed_at")) null else json.getLong("last_confirmed_at"),
        sourceConversationId = json.getString("source_conversation_id"),
        sourceMessageIds = json.getJSONArray("source_message_ids").let { a -> (0 until a.length()).map(a::getString) },
        confidence = json.getDouble("confidence"),
        sensitivity = MemorySensitivity.valueOf(json.getString("sensitivity")),
        usageScope = MemoryUsageScope.valueOf(json.getString("usage_scope")),
        retention = MemoryRetention.valueOf(json.getString("retention")),
        updatedAtEpochMs = json.getLong("updated_at")
    )

    companion object {
        private const val DEFAULT_KEY_ALIAS = "pes.memory.v1.aes"
        private const val DEFAULT_FILE_NAME = "pes_memory_v1.enc"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val NONCE_BYTES = 12
        private const val TAG_BITS = 128
        private const val TAG_BYTES = 16
        private const val SCHEMA_VERSION = 1
        private const val SIX_MONTHS_MS = 183L * 24 * 60 * 60 * 1000
        private const val ONE_YEAR_MS = 365L * 24 * 60 * 60 * 1000
    }
}
