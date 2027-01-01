package com.pes.core.memory

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@RunWith(AndroidJUnit4::class)
class EncryptedMemoryStoreTest {
    private fun store(alias: String) = EncryptedMemoryStore(
        ApplicationProvider.getApplicationContext<Context>(), alias, "test-$alias.enc"
    )

    private fun candidate(id: String = "m-1") = MemoryItem(
        id = id,
        category = MemoryCategory.GOAL,
        content = "Learn software engineering",
        sourceConversationId = "conversation-1",
        sourceMessageIds = listOf("message-1"),
        confidence = 0.92
    )

    @Test fun candidateRequiresApprovalAndOnlyConfirmedItemsAreSearchable() {
        val repo = store("pes.test.memory.approval")
        repo.addCandidate(candidate())
        assertEquals(1, repo.pendingCandidates().size)
        assertTrue(repo.search("software").isEmpty())
        repo.approve("m-1", now = 1234L)
        assertEquals(1, repo.search("software").size)
    }

    @Test fun editAndDeletePersistAcrossStoreInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = store("pes.test.memory.crud")
        first.addCandidate(candidate("m-2"))
        first.approve("m-2", now = 1234L)
        first.edit("m-2", "Become a strong software engineer", now = 2345L)
        val second = EncryptedMemoryStore(context, "pes.test.memory.crud", "test-pes.test.memory.crud.enc")
        assertEquals("Become a strong software engineer", second.confirmedMemories().single().content)
        second.delete("m-2")
        assertTrue(first.list().isEmpty())
    }

    @Test fun encryptedFileDoesNotContainPlaintextMemoryContent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = store("pes.test.memory.cipher")
        repo.addCandidate(candidate("m-3"))
        val file = context.getFileStreamPath("test-pes.test.memory.cipher.enc")
        val bytes = file.readBytes()
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("Learn software engineering"))
    }

    @Test fun sensitiveMemoryIsRejectedByDefault() {
        assertThrows(IllegalArgumentException::class.java) {
            candidate("m-4").copy(sensitivity = MemorySensitivity.SENSITIVE)
        }
    }

    @Test fun exportContainsOnlyConfirmedMemoriesAndOmitsSourceIdentifiers() {
        val repo = store("pes.test.memory.export")
        repo.addCandidate(candidate("m-pending"))
        repo.addCandidate(candidate("m-confirmed").copy(content = "Build a sustainable career"))
        repo.approve("m-confirmed", now = 4321L)

        val exported = repo.exportConfirmedJson()
        assertTrue(exported.contains("Build a sustainable career"))
        assertFalse(exported.contains("Learn software engineering"))
        assertFalse(exported.contains("m-pending"))
        assertFalse(exported.contains("message-1"))
        assertEquals(1, org.json.JSONObject(exported).getJSONArray("memories").length())
    }

    @Test fun duplicateCandidateContentIsNotStoredTwice() {
        val repo = store("pes.test.memory.dedupe")
        assertTrue(repo.addCandidate(candidate("m-dedupe-1")))
        assertFalse(repo.addCandidate(candidate("m-dedupe-2").copy(content = "  learn   SOFTWARE engineering ")))
        assertEquals(1, repo.pendingCandidates().size)
    }

    @Test fun retentionExpiresConfirmedMemoryAndSearchStopsReturningIt() {
        val repo = store("pes.test.memory.retention")
        val created = 1_000L
        repo.addCandidate(candidate("m-expire").copy(createdAtEpochMs = created, retention = MemoryRetention.SIX_MONTHS))
        repo.approve("m-expire", now = created)
        val expiryTime = created + 183L * 24 * 60 * 60 * 1000
        assertEquals(1, repo.expireDue(expiryTime))
        assertTrue(repo.search("software", limit = 5).isEmpty())
        assertEquals(MemoryStatus.EXPIRED, repo.list().single().status)
    }

    @Test fun exportAppliesRetentionAndExcludesExpiredMemory() {
        val repo = store("pes.test.memory.export-retention")
        repo.addCandidate(candidate("m-export-expired").copy(
            createdAtEpochMs = 1_000L,
            retention = MemoryRetention.SIX_MONTHS
        ))
        repo.approve("m-export-expired", now = 1_000L)

        val exported = repo.exportConfirmedJson()
        assertEquals(0, org.json.JSONObject(exported).getJSONArray("memories").length())
        assertEquals(MemoryStatus.EXPIRED, repo.list().single().status)
    }

    @Test fun disputedMemoryMustBeExplicitlyResolved() {
        val repo = store("pes.test.memory.disputed")
        repo.addCandidate(candidate("m-disputed"))
        repo.approve("m-disputed", now = 100L)
        repo.markDisputed("m-disputed", now = 200L)
        assertTrue(repo.search("software").isEmpty())
        repo.resolveDispute("m-disputed", confirmed = true, now = 300L)
        assertEquals(1, repo.search("software").size)
    }

    @Test fun editingPreservesProvenanceAndUpdatesTimestamp() {
        val repo = store("pes.test.memory.provenance")
        repo.addCandidate(candidate("m-provenance"))
        repo.approve("m-provenance", now = 100L)
        val edited = repo.edit("m-provenance", "A corrected goal", now = 200L)
        assertEquals("conversation-1", edited.sourceConversationId)
        assertEquals(listOf("message-1"), edited.sourceMessageIds)
        assertEquals(100L, edited.lastConfirmedAtEpochMs)
        assertEquals(200L, edited.updatedAtEpochMs)
    }

    @Test fun unknownSchemaVersionFailsClosedWithoutPlaintextFallback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alias = "pes.test.memory.schema"
        val fileName = "test-$alias.enc"
        val repo = EncryptedMemoryStore(context, alias, fileName)
        repo.addCandidate(candidate("m-schema"))

        val file = context.getFileStreamPath(fileName)
        val encrypted = file.readBytes()
        val nonce = encrypted.copyOfRange(0, 12)
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey(alias, null) as SecretKey
        val plaintext = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
            doFinal(encrypted.copyOfRange(12, encrypted.size))
        }
        val document = org.json.JSONObject(String(plaintext, Charsets.UTF_8))
            .put("schema_version", 999)
        val encryptor = Cipher.getInstance("AES/GCM/NoPadding")
        encryptor.init(Cipher.ENCRYPT_MODE, key)
        val nextNonce = encryptor.iv
        val nextCiphertext = encryptor.doFinal(document.toString().toByteArray(Charsets.UTF_8))
        file.writeBytes(nextNonce + nextCiphertext)

        assertThrows(IllegalArgumentException::class.java) { repo.list() }
        assertArrayEquals(nextNonce + nextCiphertext, file.readBytes())
    }

    @Test fun missingKeystoreKeyFailsClosedWithoutRecreatingKeyOrChangingCiphertext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alias = "pes.test.memory.key-loss"
        val fileName = "test-$alias.enc"
        val repo = EncryptedMemoryStore(context, alias, fileName)
        repo.addCandidate(candidate("m-key-loss"))
        val file = context.getFileStreamPath(fileName)
        val originalCiphertext = file.readBytes()

        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertTrue(keyStore.containsAlias(alias))
        keyStore.deleteEntry(alias)

        assertThrows(IllegalStateException::class.java) { repo.list() }
        assertFalse(keyStore.containsAlias(alias))
        assertArrayEquals(originalCiphertext, file.readBytes())
    }

    @Test fun modifiedCiphertextIsRejected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = store("pes.test.memory.tamper")
        repo.addCandidate(candidate("m-tamper"))
        val file = context.getFileStreamPath("test-pes.test.memory.tamper.enc")
        val bytes = file.readBytes()
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 0x01).toByte()
        file.writeBytes(bytes)

        assertThrows(Exception::class.java) { repo.list() }
    }

    @Test fun searchExcludesSearchOnlyScopeAndHonorsCharacterBudget() {
        val repo = store("pes.test.memory.scope")
        repo.addCandidate(candidate("m-chat").copy(
            content = "A short useful preference",
            usageScope = MemoryUsageScope.CHAT_CONTEXT
        ))
        repo.addCandidate(candidate("m-search-only").copy(
            content = "A searchable but private archive entry",
            usageScope = MemoryUsageScope.SEARCH_ONLY
        ))
        repo.approve("m-chat", now = 100L)
        repo.approve("m-search-only", now = 100L)

        val results = repo.search("useful searchable archive", limit = 5, maxChars = 12)
        assertTrue(results.isEmpty())
        assertEquals(
            listOf("m-chat"),
            repo.search("preference", limit = 5, maxChars = 100).map { it.id }
        )
        assertTrue(repo.search("archive", limit = 5, maxChars = 100).isEmpty())
    }

    @Test fun accountSpecificStoresCannotReadEachOthersMemories() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val accountA = EncryptedMemoryStore(context, "pes.test.account.a", "test-account-a.enc")
        val accountB = EncryptedMemoryStore(context, "pes.test.account.b", "test-account-b.enc")

        accountA.addCandidate(candidate("account-a-memory"))
        accountA.approve("account-a-memory", now = 100L)
        accountB.addCandidate(candidate("account-b-memory").copy(content = "A separate account goal"))
        accountB.approve("account-b-memory", now = 100L)

        assertEquals(listOf("account-a-memory"), accountA.confirmedMemories().map { it.id })
        assertEquals(listOf("account-b-memory"), accountB.confirmedMemories().map { it.id })
        assertTrue(accountA.search("separate account").isEmpty())
        assertTrue(accountB.search("software").isEmpty())
    }
}
