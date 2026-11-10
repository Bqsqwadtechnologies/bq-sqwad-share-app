package com.bqsqwad.share.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingPayloadTest {
    private fun sample(
        expires: Long = System.currentTimeMillis() + 60_000,
        mode: LinkMode = LinkMode.P2P,
    ): PairingPayload {
        val key = SessionCrypto.newKey()
        return PairingPayload(
            "123456", expires, SessionCrypto.keyToString(key), SessionCrypto.fingerprint(key),
            if (mode == LinkMode.P2P) "DIRECT-BQ-AbCd" else if (mode == LinkMode.AP) "BQ Sqwad Hotspot" else "",
            if (mode == LinkMode.LAN) "" else "Passw0rdXyz1",
            if (mode == LinkMode.P2P) "02:11:22:33:44:55" else "",
            listOf("192.168.1.20"), 39417, mode,
        )
    }

    @Test fun v3RoundTripForEveryMode() {
        LinkMode.entries.forEach { mode ->
            val payload = sample(mode = mode)
            val result = PairingPayload.parse(payload.encode())
            assertTrue(result is PairingPayload.ParseResult.Ok)
            assertEquals(payload.copy(fingerprint = payload.fingerprint.replace(" ", "")), (result as PairingPayload.ParseResult.Ok).payload)
        }
    }

    @Test fun qrEncodingCompactsFingerprintAndOmitsNonP2pMac() {
        LinkMode.entries.filter { it != LinkMode.P2P }.forEach { mode ->
            val encoded = sample(mode = mode).copy(hostMac = "02:11:22:33:44:55").encode()
            assertTrue(!encoded.substringAfter("&f=").substringBefore("&").contains("%20"))
            assertTrue(!encoded.contains("&m="))
        }
    }

    @Test fun v2PayloadStillParsesAsP2p() {
        val v2 = sample().encode().replace("v=3", "v=2").replace("&md=p2p", "")
        val result = PairingPayload.parse(v2)
        assertTrue(result is PairingPayload.ParseResult.Ok)
        assertEquals(LinkMode.P2P, (result as PairingPayload.ParseResult.Ok).payload.mode)
    }

    @Test fun lanDoesNotNeedSsidOrPassword() {
        assertTrue(PairingPayload.parse(sample(mode = LinkMode.LAN).encode()) is PairingPayload.ParseResult.Ok)
    }

    @Test fun apAcceptsNonDirectSsid() {
        assertTrue(PairingPayload.parse(sample(mode = LinkMode.AP).encode()) is PairingPayload.ParseResult.Ok)
    }

    @Test fun p2pRejectsNonDirectSsid() {
        val bad = sample().encode().replace("DIRECT-BQ-AbCd", "ordinary-wifi")
        assertTrue(PairingPayload.parse(bad) is PairingPayload.ParseResult.Invalid)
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
