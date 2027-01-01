package com.bqsqwad.share.courier

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Courier Pack (.bqpack): files sealed into one encrypted bundle that can travel by any route the
 * user chooses — memory card, USB-OTG drive, Bluetooth, e-mail, a messenger, a cloud folder or
 * hand-to-hand — and that only the passcode holder can open.
 *
 * Format v1: "BQPK" | u8 version | u32 PBKDF2 iterations | 16-byte salt | 8-byte nonce prefix |
 * repeated [u32 length | AES-256-GCM ciphertext+tag] chunks of a ZIP stream (manifest.json + files).
 * Each chunk nonce = prefix || u32 index; AAD = header || index || final-flag, so chunks cannot be
 * reordered, dropped or truncated without detection.
 */
object CourierPack {
    const val EXTENSION = "bqpack"
    const val MIME = "application/octet-stream"
    private val MAGIC = byteArrayOf('B'.code.toByte(), 'Q'.code.toByte(), 'P'.code.toByte(), 'K'.code.toByte())
    private const val VERSION: Byte = 1
    private const val ITERATIONS = 210_000
    private const val CHUNK = 1 shl 20
    private const val TAG_BITS = 128
    const val MIN_PASSCODE = 6

    /** A pack another app asked us to open (tapped in WhatsApp, Files, Gmail…). Consumed by the Courier screen. */
    val incoming = kotlinx.coroutines.flow.MutableStateFlow<Uri?>(null)

    class WrongPasscode : IOException("Wrong passcode, or this pack was damaged in transit.")

    data class Item(val name: String, val bytes: Long)
    data class Sealed(val file: File, val items: List<Item>, val bytes: Long)
    data class Opened(val folder: File, val files: List<File>, val note: String, val sender: String)

    /** Readable passcode: 3 groups of 4 from an unambiguous alphabet (~62 bits). */
    fun suggestPasscode(): String {
        val alphabet = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        return (0 until 3).joinToString("-") { (0 until 4).map { alphabet[r.nextInt(alphabet.length)] }.joinToString("") }
    }

    private fun key(passcode: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passcode.trim().toCharArray(), salt, iterations, 256)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(raw, "AES")
    }

    fun displayName(context: Context, uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"

    private fun safe(name: String) = name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").trim().ifBlank { "file" }.take(120)

    suspend fun seal(
        context: Context,
        uris: List<Uri>,
        files: List<File>,
        passcode: String,
        note: String,
        sender: String,
        onProgress: (Float) -> Unit = {},
    ): Sealed = withContext(Dispatchers.IO) {
        require(passcode.trim().length >= MIN_PASSCODE) { "Use a passcode of at least $MIN_PASSCODE characters." }
        val sources = uris.map { uri -> Triple(displayName(context, uri), { context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot read a selected file.") }, runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L }.getOrDefault(-1L)) } +
            files.map { f -> Triple(f.name, { f.inputStream() as InputStream }, f.length()) }
        require(sources.isNotEmpty()) { "Choose at least one file." }
        val total = sources.sumOf { it.third.coerceAtLeast(0L) }.coerceAtLeast(1L)
        val dir = File(context.cacheDir, "courier").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())
        val out = File(dir, "BQ-Courier-$stamp.$EXTENSION")
        val used = HashSet<String>()
        val items = ArrayList<Item>()
        var done = 0L
        ChunkedSealer(out.outputStream().buffered(), passcode).use { sealer ->
            ZipOutputStream(sealer).use { zip ->
                zip.setLevel(1)
                val manifest = JSONObject().put("app", "BQ Sqwad Share").put("v", 1).put("note", note.take(500)).put("sender", sender.take(60))
                    .put("created", System.currentTimeMillis())
                val list = JSONArray()
                sources.forEach { (rawName, open, _) ->
                    var name = safe(rawName); var n = 1
                    while (!used.add(name.lowercase())) { name = safe(rawName).let { b -> b.substringBeforeLast('.', b) + " ($n)" + (if ('.' in b) "." + b.substringAfterLast('.') else "") }; n++ }
                    zip.putNextEntry(ZipEntry("files/$name"))
                    var size = 0L
                    open().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val r = input.read(buf); if (r < 0) break
                            zip.write(buf, 0, r); size += r; done += r
                            onProgress((done.toFloat() / total).coerceIn(0f, 0.99f))
                        }
                    }
                    zip.closeEntry()
                    items += Item(name, size)
                    list.put(JSONObject().put("name", name).put("bytes", size))
                }
                manifest.put("files", list)
                zip.putNextEntry(ZipEntry("manifest.json")); zip.write(manifest.toString().toByteArray()); zip.closeEntry()
            }
        }
        onProgress(1f)
        Sealed(out, items, out.length())
    }

    suspend fun open(context: Context, pack: Uri, passcode: String, onProgress: (Float) -> Unit = {}): Opened = withContext(Dispatchers.IO) {
        val root = context.getExternalFilesDir("Courier") ?: File(context.filesDir, "Courier")
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH.mm.ss", java.util.Locale.US).format(java.util.Date())
        val folder = File(root, "Pack $stamp").apply { mkdirs() }
        val packSize = runCatching { context.contentResolver.openAssetFileDescriptor(pack, "r")?.use { it.length } ?: -1L }.getOrDefault(-1L)
        val files = ArrayList<File>()
        var note = ""; var sender = ""
        try {
            val raw = context.contentResolver.openInputStream(pack) ?: throw IOException("Cannot read this pack.")
            val counting = CountingInput(raw.buffered()) { read -> if (packSize > 0) onProgress((read.toFloat() / packSize).coerceIn(0f, 0.99f)) }
            ChunkedOpener(counting, passcode).use { opener ->
                ZipInputStream(opener).use { zip ->
                    val base = folder.canonicalPath + File.separator
                    var e = zip.nextEntry
                    while (e != null) {
                        if (e.name == "manifest.json") {
                            val m = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                            note = m.optString("note"); sender = m.optString("sender")
                        } else if (!e.isDirectory && e.name.startsWith("files/")) {
                            val target = File(folder, safe(e.name.removePrefix("files/")))
                            require(target.canonicalPath.startsWith(base)) { "Unsafe path in pack." }
                            target.outputStream().use { zip.copyTo(it) }
                            files += target
                        }
                        zip.closeEntry(); e = zip.nextEntry
                    }
                }
            }
        } catch (t: Throwable) {
            folder.deleteRecursively()
            throw if (t is WrongPasscode || t.cause is AEADBadTagException || t is AEADBadTagException) WrongPasscode() else t
        }
        onProgress(1f)
        Opened(folder, files, note, sender)
    }

    private class CountingInput(private val inner: InputStream, private val cb: (Long) -> Unit) : InputStream() {
        private var n = 0L
        override fun read(): Int = inner.read().also { if (it >= 0) { n++; if (n % 65536 == 0L) cb(n) } }
        override fun read(b: ByteArray, off: Int, len: Int): Int = inner.read(b, off, len).also { if (it > 0) { n += it; cb(n) } }
        override fun close() = inner.close()
    }

    private fun aad(header: ByteArray, index: Int, final: Boolean) =
        ByteBuffer.allocate(header.size + 5).put(header).putInt(index).put(if (final) 1 else 0).array()

    private fun nonce(prefix: ByteArray, index: Int) = ByteBuffer.allocate(12).put(prefix).putInt(index).array()

    internal class ChunkedSealer(private val out: OutputStream, passcode: String) : OutputStream() {
        private val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        private val prefix = ByteArray(8).also { SecureRandom().nextBytes(it) }
        private val header: ByteArray
        private val k: SecretKeySpec
        private val buf = ByteArray(CHUNK)
        private var len = 0
        private var index = 0
        private val data = DataOutputStream(out)
        init {
            header = ByteBuffer.allocate(4 + 1 + 4 + 16 + 8).put(MAGIC).put(VERSION).putInt(ITERATIONS).put(salt).put(prefix).array()
            k = key(passcode, salt, ITERATIONS)
            data.write(header)
        }
        override fun write(b: Int) { if (len == CHUNK) flushChunk(false); buf[len++] = b.toByte() }
        override fun write(b: ByteArray, off: Int, l: Int) {
            var o = off; var r = l
            while (r > 0) {
                if (len == CHUNK) flushChunk(false)
                val n = minOf(r, CHUNK - len); System.arraycopy(b, o, buf, len, n); len += n; o += n; r -= n
            }
        }
        private fun flushChunk(final: Boolean) {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, k, GCMParameterSpec(TAG_BITS, nonce(prefix, index)))
            c.updateAAD(aad(header, index, final))
            val ct = c.doFinal(buf, 0, len)
            data.writeInt(ct.size); data.write(ct)
            index++; len = 0
        }
        private var closed = false
        /** Idempotent: ZipOutputStream closes this stream and the caller's use{} closes it again. */
        override fun close() {
            if (closed) return
            closed = true
            flushChunk(true); data.flush(); out.close()
        }
    }

    internal class ChunkedOpener(input: InputStream, passcode: String) : InputStream() {
        private val data = DataInputStream(input)
        private val header: ByteArray
        private val prefix: ByteArray
        private val k: SecretKeySpec
        private var plain = ByteArray(0)
        private var pos = 0
        private var index = 0
        private var finished = false
        private var pendingLen: Int
        init {
            val magic = ByteArray(4); data.readFully(magic)
            if (!magic.contentEquals(MAGIC)) throw IOException("This is not a BQ Sqwad Courier Pack.")
            val version = data.readByte()
            if (version != VERSION) throw IOException("This pack was made by a newer version. Update BQ Sqwad Share.")
            val iterations = data.readInt()
            if (iterations !in 100_000..5_000_000) throw IOException("Damaged pack header.")
            val salt = ByteArray(16); data.readFully(salt)
            prefix = ByteArray(8); data.readFully(prefix)
            header = ByteBuffer.allocate(33).put(MAGIC).put(version).putInt(iterations).put(salt).put(prefix).array()
            k = key(passcode, salt, iterations)
            pendingLen = data.readInt()
        }
        private fun next(): Boolean {
            if (finished) return false
            if (pendingLen !in 16..(CHUNK + 16)) throw IOException("Damaged pack.")
            val ct = ByteArray(pendingLen); data.readFully(ct)
            val following = try { data.readInt() } catch (_: EOFException) { -1 }
            val final = following < 0
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(TAG_BITS, nonce(prefix, index)))
            c.updateAAD(aad(header, index, final))
            plain = try { c.doFinal(ct) } catch (e: AEADBadTagException) { throw if (index == 0) WrongPasscode() else IOException("This pack was damaged or tampered with.", e) }
            pos = 0; index++; pendingLen = following
            if (final) finished = true
            return true
        }
        override fun read(): Int {
            while (pos >= plain.size) if (!next()) return -1
            return plain[pos++].toInt() and 0xFF
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            while (pos >= plain.size) if (!next()) return -1
            val n = minOf(len, plain.size - pos); System.arraycopy(plain, pos, b, off, n); pos += n; return n
        }
        override fun close() = data.close()
    }
}
