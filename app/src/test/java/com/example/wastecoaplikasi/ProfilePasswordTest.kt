package com.example.wastecoaplikasi

import com.example.wastecoaplikasi.data.passwordChangeError
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProfilePasswordTest {
    @Test
    fun incompleteShortAndUnchangedPasswordsAreRejected() {
        assertNotNull(passwordChangeError("", "new123"))
        assertNotNull(passwordChangeError("old123", ""))
        assertNotNull(passwordChangeError("old123", "short"))
        assertNotNull(passwordChangeError("old123", "old123"))
    }

    @Test
    fun distinctPasswordOfMinimumLengthIsAccepted() {
        assertNull(passwordChangeError("old123", "new123"))
    }
}
