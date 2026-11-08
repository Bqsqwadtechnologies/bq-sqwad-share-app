package com.bqsqwad.share.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingPayloadTest {
    private fun sample(expires: Long = System.currentTimeMillis() + 60_000): PairingPayload {
        val key = SessionCrypto.newKey()
        return PairingPayload(
            "123456", expires, SessionCrypto.keyToString(key), SessionCrypto.fingerprint(key),
            "DIRECT-BQ-AbCd", "Passw0rdXyz1", "02:11:22:33:44:55", listOf("192.168.1.20"), 39417,
        )
    }

    @Test fun roundTrip() {
        val payload = sample()
        val result = PairingPayload.parse(payload.encode())
        assertTrue(result is PairingPayload.ParseResult.Ok)
        assertEquals(payload, (result as PairingPayload.ParseResult.Ok).payload)
    }

    @Test fun expired() {
        assertEquals(PairingPayload.ParseResult.Expired, PairingPayload.parse(sample(1L).encode()))
    }

    @Test fun rejectsForeignQr() {
        assertTrue(PairingPayload.parse("https://example.com") is PairingPayload.ParseResult.Invalid)
    }

    @Test fun rejectsLegacyQrWithUpgradeMessage() {
        val result = PairingPayload.parse("bqsqwad://share?code=123456")
        assertTrue(result is PairingPayload.ParseResult.Invalid)
        assertTrue((result as PairingPayload.ParseResult.Invalid).reason.contains("older version"))
    }

    @Test fun rejectsTamperedKey() {
        val bad = sample().encode().replace("&k=", "&k=AAAA")
        assertTrue(PairingPayload.parse(bad) is PairingPayload.ParseResult.Invalid)
    }

    @Test fun rejectsInvalidNetworkCredentials() {
        val bad = sample().encode().replace("DIRECT-BQ-AbCd", "not-a-direct-network")
        assertTrue(PairingPayload.parse(bad) is PairingPayload.ParseResult.Invalid)
    }
}
