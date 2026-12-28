package com.quillnotes.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SignInResultTest {
    @Test
    fun statusCodesMapToWhatTheUserCanActOn() {
        assertEquals(SignInResult.AppNotRegistered, SignInResult.fromStatusCode(10))
        assertEquals(SignInResult.Cancelled, SignInResult.fromStatusCode(12501))
        assertEquals(SignInResult.Offline, SignInResult.fromStatusCode(7))
        assertEquals(SignInResult.Failed("12500"), SignInResult.fromStatusCode(12500))
    }
}
