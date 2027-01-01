package com.bqsqwad.share.courier

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CourierPackTest {
    private fun seal(data: ByteArray, pass: String): ByteArray {
        val out = ByteArrayOutputStream()
        CourierPack.ChunkedSealer(out, pass).use { it.write(data) }
        return out.toByteArray()
    }
    private fun open(pack: ByteArray, pass: String) = CourierPack.ChunkedOpener(ByteArrayInputStream(pack), pass).use { it.readBytes() }
    private fun bytes(n: Int) = ByteArray(n).also { Random(7).nextBytes(it) }

    @Test fun roundTripEmptySmallAndMultiChunk() {
        for (n in listOf(0, 1, 1000, (1 shl 20), (1 shl 20) + 1, 3 * (1 shl 20) + 77)) {
            val d = bytes(n)
            assertArrayEquals("size $n", d, open(seal(d, "ABCD-EFGH-JKLM"), "ABCD-EFGH-JKLM"))
        }
    }

    @Test fun wrongPasscodeIsRejected() {
        val p = seal(bytes(5000), "right-pass")
        assertThrows(CourierPack.WrongPasscode::class.java) { open(p, "wrong-pass") }
    }

    @Test fun truncationAtChunkBoundaryIsDetected() {
        val d = bytes(2 * (1 shl 20) + 10)
        val p = seal(d, "pass1234")
        val oneChunk = 33 + 4 + (1 shl 20) + 16
        val cut = p.copyOf(oneChunk)
        assertThrows(IOException::class.java) { open(cut, "pass1234") }
    }

    @Test fun truncationMidChunkIsDetected() {
        val p = seal(bytes(4000), "pass1234")
        assertThrows(IOException::class.java) { open(p.copyOf(p.size - 5), "pass1234") }
    }

    @Test fun tamperingIsDetected() {
        val p = seal(bytes(3 * (1 shl 20)), "pass1234")
        val bad = p.copyOf().also { it[it.size - 100] = (it[it.size - 100].toInt() xor 1).toByte() }
        assertThrows(IOException::class.java) { open(bad, "pass1234") }
    }

    @Test fun notAPackIsRejected() {
        assertThrows(IOException::class.java) { open(ByteArray(64), "x") }
    }

    @Test fun suggestedPasscodesAreStrongAndUnique() {
        val a = CourierPack.suggestPasscode(); val b = CourierPack.suggestPasscode()
        assertEquals(14, a.length); assertTrue(a != b)
        assertTrue(a.replace("-", "").length >= CourierPack.MIN_PASSCODE)
    }

    /** Same nesting as CourierPack.seal(): the ZIP closes the sealer, then the sealer's own use{} closes it again. */
    @Test fun zipInsideSealerLikeTheAppOpens() {
        for (n in listOf(10, 5000, (1 shl 20) + 3)) {
            val d = bytes(n)
            val out = ByteArrayOutputStream()
            CourierPack.ChunkedSealer(out, "ABCD-EFGH-JKLM").use { sealer ->
                java.util.zip.ZipOutputStream(sealer).use { zip ->
                    zip.putNextEntry(java.util.zip.ZipEntry("files/a.bin")); zip.write(d); zip.closeEntry()
                    zip.putNextEntry(java.util.zip.ZipEntry("manifest.json")); zip.write("{}".toByteArray()); zip.closeEntry()
                }
            }
            val got = CourierPack.ChunkedOpener(ByteArrayInputStream(out.toByteArray()), "ABCD-EFGH-JKLM").use { opener ->
                java.util.zip.ZipInputStream(opener).use { zip ->
                    var e = zip.nextEntry; var file: ByteArray? = null
                    while (e != null) { val b = zip.readBytes(); if (e.name == "files/a.bin") file = b; e = zip.nextEntry }
                    file
                }
            }
            assertArrayEquals("size $n", d, got)
        }
    }
}
