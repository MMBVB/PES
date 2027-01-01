package com.pes.app.auth

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class MemoryNamespaceTest {
    private fun token(subject: String): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"none"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"sub":"$subject"}""".toByteArray())
        return "$header.$payload.signature"
    }

    @Test fun sameAccountGetsStableNamespace() {
        val value = memoryNamespace(token("account-a"), "https://identity.example/realms/pes")
        assertNotNull(value)
        assertEquals(value, memoryNamespace(token("account-a"), "https://identity.example/realms/pes"))
    }

    @Test fun differentAccountsAndIssuersAreIsolated() {
        val first = memoryNamespace(token("account-a"), "https://identity.example/realms/pes")
        val second = memoryNamespace(token("account-b"), "https://identity.example/realms/pes")
        val otherIssuer = memoryNamespace(token("account-a"), "https://other.example/realms/pes")
        assertNotEquals(first, second)
        assertNotEquals(first, otherIssuer)
    }

    @Test fun malformedTokensDoNotCreateNamespace() {
        assertEquals(null, memoryNamespace("not-a-jwt", "https://identity.example/realms/pes"))
        assertEquals(null, memoryNamespace(token(""), "https://identity.example/realms/pes"))
    }
}
