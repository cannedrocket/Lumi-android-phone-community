package com.lumi.app.presentation.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClientLoginQrParserTest {
    @Test
    fun parseValidPayload() {
        val raw = """
            {
              "type": "lumi.client-login",
              "version": 1,
              "serverUrl": "http://192.0.2.10:8080/",
              "pin": "123 456"
            }
        """.trimIndent()

        val payload = ClientLoginQrParser.parse(raw).getOrThrow()

        assertEquals("http://192.0.2.10:8080", payload.serverUrl)
        assertEquals("123456", payload.pin)
    }

    @Test
    fun formatAndNormalizePin() {
        assertEquals("123 456", ClientLoginQrParser.formatPin("12 34-56 78 99"))
        assertEquals("123456", ClientLoginQrParser.normalizePin("123 456"))
    }

    @Test
    fun rejectInvalidPayloadType() {
        val raw = """
            {
              "type": "other",
              "version": 1,
              "serverUrl": "http://192.0.2.10:8080",
              "pin": "123456"
            }
        """.trimIndent()

        assertTrue(ClientLoginQrParser.parse(raw).isFailure)
    }

    @Test
    fun parseValidTvLoginPayload() {
        val raw = """
            {
              "type": "lumi.tv-login",
              "version": 1,
              "sessionId": "tv_abc",
              "secret": "abcdefghijklmnopqrstuvwxyz",
              "code": "123-456-789",
              "serverUrl": "http://192.0.2.10:8080/",
              "deviceName": "Living Room Android TV",
              "deviceType": "android_tv"
            }
        """.trimIndent()

        val payload = ClientLoginQrParser.parseTvLogin(raw).getOrThrow()

        assertEquals("tv_abc", payload.sessionId)
        assertEquals("abcdefghijklmnopqrstuvwxyz", payload.secret)
        assertEquals("http://192.0.2.10:8080", payload.serverUrl)
        assertEquals("android_tv", payload.deviceType)
    }

    @Test
    fun clientParserRejectsTvLoginPayload() {
        val raw = """
            {
              "type": "lumi.tv-login",
              "version": 1,
              "sessionId": "tv_abc",
              "secret": "abcdefghijklmnopqrstuvwxyz",
              "serverUrl": "http://192.0.2.10:8080"
            }
        """.trimIndent()

        assertTrue(ClientLoginQrParser.parse(raw).isFailure)
    }
}
