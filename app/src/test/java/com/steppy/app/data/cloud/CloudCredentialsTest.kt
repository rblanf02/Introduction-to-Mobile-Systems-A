package com.steppy.app.data.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudCredentialsTest {

    private val validEmail = "user@example.com"
    private val emailMessage = "Enter a valid email address."
    private val passwordMessage = "Password must be at least 6 characters."
    private val okPassword = "a".repeat(CloudCredentials.MIN_PASSWORD_LENGTH)

    @Test
    fun minPasswordLength_isSix() {
        assertEquals(6, CloudCredentials.MIN_PASSWORD_LENGTH)
    }

    @Test
    fun validate_validEmailAndPassword_returnsNull() {
        assertNull(CloudCredentials.validate(validEmail, okPassword))
    }

    @Test
    fun validate_passwordOneBelowMinimum_returnsPasswordMessage() {
        val result = CloudCredentials.validate(validEmail, "a".repeat(5))

        assertEquals(passwordMessage, result)
    }

    @Test
    fun validate_passwordAtMinimum_returnsNull() {
        assertNull(CloudCredentials.validate(validEmail, "a".repeat(6)))
    }

    @Test
    fun validate_passwordAboveMinimum_returnsNull() {
        assertNull(CloudCredentials.validate(validEmail, "a".repeat(7)))
    }

    @Test
    fun validate_emptyPassword_returnsPasswordMessage() {
        assertEquals(passwordMessage, CloudCredentials.validate(validEmail, ""))
    }

    @Test
    fun validate_emailWithoutAt_returnsEmailMessage() {
        assertEquals(emailMessage, CloudCredentials.validate("userexample.com", okPassword))
    }

    @Test
    fun validate_blankEmail_returnsEmailMessage() {
        val results = listOf("", "   ").map { CloudCredentials.validate(it, okPassword) }

        assertEquals(listOf(emailMessage, emailMessage), results)
    }

    @Test
    fun validate_badEmailAndShortPassword_reportsEmailFirst() {
        assertEquals(emailMessage, CloudCredentials.validate("", ""))
    }

    @Test
    fun canSubmit_validFields_isTrue() {
        assertTrue(CloudCredentials.canSubmit(validEmail, okPassword))
    }

    @Test
    fun canSubmit_spacesAroundEmail_areIgnored() {
        assertTrue(CloudCredentials.canSubmit("  $validEmail  ", okPassword))
    }

    @Test
    fun canSubmit_emailOfOnlySpaces_isFalse() {
        assertFalse(CloudCredentials.canSubmit("   ", okPassword))
    }

    @Test
    fun canSubmit_emailWithoutAt_isFalse() {
        assertFalse(CloudCredentials.canSubmit("user.example.com", okPassword))
    }

    @Test
    fun canSubmit_passwordBelowMinimum_isFalse() {
        assertFalse(CloudCredentials.canSubmit(validEmail, "a".repeat(5)))
    }

    @Test
    fun canSubmit_passwordAtMinimum_isTrue() {
        assertTrue(CloudCredentials.canSubmit(validEmail, "a".repeat(6)))
    }

    @Test
    fun canSubmit_passwordWithOnlySpacesAtMinimum_isTrue() {
        assertTrue(CloudCredentials.canSubmit(validEmail, " ".repeat(6)))
    }

    @Test
    fun canSubmit_emptyFields_isFalse() {
        assertFalse(CloudCredentials.canSubmit("", ""))
    }
}
