package com.bqsqwad.share.common

import java.net.URLDecoder
import java.net.URLEncoder

enum class LinkMode(val wire: String) {
    P2P("p2p"), AP("ap"), LAN("lan");
    companion object { fun from(wire: String?) = entries.firstOrNull { it.wire == wire } ?: P2P }
}

/** Versioned QR pairing payload. Contains the authenticated session key and direct network credentials. */
data class PairingPayload(
    val code: String,
    val expiresAt: Long,
    val key: String,
    val fingerprint: String,
    val ssid: String,
    val passphrase: String,
    val hostMac: String,
    val hostIps: List<String>,
    val port: Int,
    val mode: LinkMode = LinkMode.P2P,
) {
    fun encode(): String {
        fun e(value: String) = URLEncoder.encode(value, "UTF-8")
        return buildString {
            append("bqsqwad://pair?v=3")
            append("&c=").append(code)
            append("&e=").append(expiresAt)
            append("&k=").append(e(key))
            append("&f=").append(e(fingerprint))
            append("&md=").append(mode.wire)
            if (ssid.isNotBlank()) append("&s=").append(e(ssid))
            if (passphrase.isNotBlank()) append("&p=").append(e(passphrase))
            if (hostMac.isNotBlank()) append("&m=").append(e(hostMac))
            if (hostIps.isNotEmpty()) append("&ip=").append(e(hostIps.joinToString(",")))
            append("&port=").append(port)
        }
    }

    sealed interface ParseResult {
        data class Ok(val payload: PairingPayload) : ParseResult
        data object Expired : ParseResult
        data class Invalid(val reason: String) : ParseResult
    }

    companion object {
        private val IPV4 = Regex("^(25[0-5]|2[0-4]\\d|1?\\d?\\d)(\\.(25[0-5]|2[0-4]\\d|1?\\d?\\d)){3}$")
        private val MAC = Regex("(?i)^([0-9a-f]{2}:){5}[0-9a-f]{2}$")

        fun parse(raw: String, now: Long = System.currentTimeMillis()): ParseResult {
            val text = raw.trim()
            if (text.startsWith("bqsqwad://share?")) {
                return ParseResult.Invalid("This QR code is from an older version. Update both phones.")
            }
            if (!text.startsWith("bqsqwad://pair?")) {
                return ParseResult.Invalid("This is not a BQ Sqwad Share connection QR code.")
            }
            if (text.length > 4096) return ParseResult.Invalid("This QR code is too large to be a valid connection code.")
            val query = HashMap<String, String>()
            for (part in text.substringAfter('?').split('&')) {
                val index = part.indexOf('=')
                if (index <= 0) return ParseResult.Invalid("This QR code contains an invalid field.")
                val name = part.substring(0, index)
                if (name.isBlank() || name in query) {
                    return ParseResult.Invalid("This QR code contains a duplicated or invalid field.")
                }
                val value = runCatching { URLDecoder.decode(part.substring(index + 1), "UTF-8") }.getOrNull()
                    ?: return ParseResult.Invalid("This QR code is damaged. Ask the other phone to refresh it.")
                query[name] = value
            }
            if (query["v"] != "2" && query["v"] != "3") return ParseResult.Invalid("This QR code is from an older version. Update both phones.")
            val code = query["c"].orEmpty()
            if (code.length != 6 || !code.all(Char::isDigit)) return ParseResult.Invalid("Invalid connection code in QR.")
            val expires = query["e"]?.toLongOrNull() ?: return ParseResult.Invalid("Invalid QR expiry.")
            if (expires <= now) return ParseResult.Expired
            val keyText = query["k"].orEmpty()
            val fingerprint = query["f"].orEmpty()
            val keyValid = keyText.isNotBlank() && runCatching {
                val key = SessionCrypto.keyFromString(keyText)
                key.encoded.size == 32 && SessionCrypto.fingerprint(key) == fingerprint
            }.getOrDefault(false)
            if (!keyValid) return ParseResult.Invalid("This QR code failed the security check.")
            val mode = if (query["v"] == "2") {
                LinkMode.P2P
            } else {
                LinkMode.entries.firstOrNull { it.wire == query["md"] }
                    ?: return ParseResult.Invalid("This QR code uses an unsupported connection mode. Ask the other phone to refresh it.")
            }
            val ssid = query["s"].orEmpty()
            val passphrase = query["p"].orEmpty()
            when (mode) {
                LinkMode.P2P -> if (!ssid.startsWith("DIRECT-") || ssid.length > 32) {
                    return ParseResult.Invalid("Invalid network name in QR.")
                }
                LinkMode.AP -> if (ssid.isBlank() || ssid.length > 32) {
                    return ParseResult.Invalid("Invalid hotspot name in QR.")
                }
                LinkMode.LAN -> Unit
            }
            if (mode != LinkMode.LAN && (passphrase.length !in 8..63 || !passphrase.all { it.code in 32..126 })) {
                return ParseResult.Invalid("Invalid network password in QR.")
            }
            val mac = query["m"].orEmpty()
            if (mac.isNotBlank() && !MAC.matches(mac)) return ParseResult.Invalid("Invalid device address in QR.")
            val ips = query["ip"].orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)
            if (ips.any { !IPV4.matches(it) }) return ParseResult.Invalid("Invalid address in QR.")
            if (mode == LinkMode.LAN && ips.isEmpty()) return ParseResult.Invalid("QR has no device address.")
            val port = query["port"]?.toIntOrNull()?.takeIf { it in 1..65535 }
                ?: return ParseResult.Invalid("Invalid port in QR.")
            return ParseResult.Ok(PairingPayload(code, expires, keyText, fingerprint, ssid, passphrase, mac, ips.take(3), port, mode))
        }
    }
}
