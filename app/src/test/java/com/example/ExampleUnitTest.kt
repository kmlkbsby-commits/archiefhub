package com.example

import com.example.data.model.Country
import com.example.data.repository.AiAssistantRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiefHubUnitTest {

    @Test
    fun testCountryDefaults() {
        val defaultCountry = Country.ALL.find { it.isDefault }
        assertNotNull(defaultCountry)
        assertEquals("NL", defaultCountry?.code)
        assertEquals("Nederland", defaultCountry?.name)
    }

    @Test
    fun testAiAssistantGroundedResponseForOais() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val response = assistantRepo.sendMessage("Wat is het OAIS model?")
        
        assertNotNull(response)
        assertFalse(response.isUser)
        assertTrue(response.text.contains("ISO 14721"))
        assertTrue(response.text.contains("Ingest"))
        assertTrue(response.text.contains("Archival Storage"))
        assertTrue(response.citations.isNotEmpty())
        assertEquals("ISO / CCSDS", response.citations.first().institution)
    }

    @Test
    fun testAiAssistantGroundedResponseForArchiefwet() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        val response = assistantRepo.sendMessage("Wat zijn de overbrengingstermijnen in de Archiefwet?")
        
        assertNotNull(response)
        assertTrue(response.text.contains("10 jaar"))
        assertTrue(response.text.contains("Archivering bij de bron"))
        assertTrue(response.citations.any { it.title.contains("Archiefwet") })
    }

    @Test
    fun testAiAssistantClearHistory() = runBlocking {
        val assistantRepo = AiAssistantRepository()
        assistantRepo.sendMessage("Test vraag")
        val messagesAfterSend = assistantRepo.messages.first()
        assertTrue(messagesAfterSend.size >= 2)

        assistantRepo.clearHistory()
        val messagesAfterClear = assistantRepo.messages.first()
        assertEquals(1, messagesAfterClear.size) // Only initial welcome
    }

    @Test
    fun testSignInResultSuccessAndFailure() {
        val successResult = com.example.data.auth.SignInResult.Success(
            email = "kmlkbsby@gmail.com",
            displayName = "Kemal"
        )
        assertEquals("kmlkbsby@gmail.com", successResult.email)
        assertEquals("Kemal", successResult.displayName)

        val errorResult = com.example.data.auth.SignInResult.Error("Sign-in cancelled")
        assertEquals("Sign-in cancelled", errorResult.message)

        val cancelledResult = com.example.data.auth.SignInResult.Cancelled
        assertTrue(cancelledResult is com.example.data.auth.SignInResult)
    }
}

