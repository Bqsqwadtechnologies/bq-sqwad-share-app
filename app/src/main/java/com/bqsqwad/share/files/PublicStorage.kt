package com.bqsqwad.share.files

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import com.bqsqwad.share.common.FileKind
import com.bqsqwad.share.common.folderFor
import java.io.File
import java.util.zip.ZipFile

/**
 * Received files are saved in the phone's shared storage so they appear in the
 * Files app, Gallery and music player, not hidden inside Android/data:
 *  - Photos -> Pictures/BQ Sqwad Share
 *  - Videos -> Movies/BQ Sqwad Share
 *  - Music  -> Music/BQ Sqwad Share
 *  - Apps, documents and other files -> Download/BQ Sqwad Share/<Apps|Documents|Files|...>
 */
object PublicStorage {
    const val BRAND_FOLDER = "BQ Sqwad Share"

    private fun baseDirectoryFor(kind: FileKind): String = when (kind) {
        FileKind.PHOTO -> Environment.DIRECTORY_PICTURES
        FileKind.VIDEO -> Environment.DIRECTORY_MOVIES
        FileKind.MUSIC -> Environment.DIRECTORY_MUSIC
        else -> Environment.DIRECTORY_DOWNLOADS
    }

    private fun usesSubfolder(kind: FileKind): Boolean =
        kind != FileKind.PHOTO && kind != FileKind.VIDEO && kind != FileKind.MUSIC

    /** Location shown to the user, for example "Download/BQ Sqwad Share/Apps". */
    fun displayLocation(kind: FileKind): String {
        val base = baseDirectoryFor(kind)
        return if (usesSubfolder(kind)) "$base/$BRAND_FOLDER/${folderFor(kind)}" else "$base/$BRAND_FOLDER"
    }

    fun canWritePublic(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 30 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

    /** Shared-storage folder for this kind, or null when Android does not allow writing there. */
    @Suppress("DEPRECATION")
    fun directoryFor(context: Context, kind: FileKind): File? = runCatching {
        if (!canWritePublic(context)) return@runCatching null
        if (Environment.getExternalStorageState() != Environment.MEDIA_MOUNTED) return@runCatching null
        val root = Environment.getExternalStoragePublicDirectory(baseDirectoryFor(kind))
        val brand = File(root, BRAND_FOLDER)
        val dir = if (usesSubfolder(kind)) File(brand, folderFor(kind)) else brand
        if (dir.isDirectory || dir.mkdirs()) dir else null
    }.getOrNull()

    /** True when the file sits in one of BQ Sqwad Share's shared-storage folders. */
    @Suppress("DEPRECATION")
    fun isPublicReceivedFile(file: File): Boolean = runCatching {
        val path = file.canonicalPath
        listOf(
            Environment.DIRECTORY_PICTURES,
            Environment.DIRECTORY_MOVIES,
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_DOWNLOADS,
        ).any { base ->
            val brand = File(Environment.getExternalStoragePublicDirectory(base), BRAND_FOLDER).canonicalPath
            path.startsWith(brand.trimEnd(File.separatorChar) + File.separator)
        }
    }.getOrDefault(false)

    /** Where the file is, in words the user can follow in their Files app. */
    @Suppress("DEPRECATION")
    fun describeLocation(path: String?): String {
        if (path.isNullOrBlank()) return "Not saved on this phone"
        val file = File(path)
        if (!isPublicReceivedFile(file)) return "Inside BQ Sqwad Share (open it from Transfers)"
        val root = runCatching { Environment.getExternalStorageDirectory().canonicalPath }.getOrNull()
        val relative = runCatching { file.canonicalFile.parentFile?.canonicalPath }.getOrNull()
            ?.let { parent -> if (root != null && parent.startsWith(root)) parent.removePrefix(root).trimStart(File.separatorChar) else parent }
        return "Internal storage › " + (relative ?: BRAND_FOLDER).replace(File.separator, " › ")
    }

    /** Lets Gallery, music players and Files apps see the new file straight away. */
    fun index(context: Context, file: File, mime: String) {
        runCatching {
            MediaScannerConnection.scanFile(context.applicationContext, arrayOf(file.absolutePath), arrayOf(mime), null)
        }
    }
}

/** Helpers for received apps (.apk and .apks bundles). */
object AppArchives {
    fun isAppArchive(file: File): Boolean =
        file.extension.equals("apk", ignoreCase = true) || file.extension.equals("apks", ignoreCase = true)

    /** Package name inside a received .apk or .apks, or null when it cannot be read. */
    fun packageName(context: Context, file: File): String? = runCatching {
        if (!file.isFile) return@runCatching null
        if (file.extension.equals("apk", ignoreCase = true)) {
            @Suppress("DEPRECATION")
            return@runCatching context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)?.packageName
        }
        val extracted = File(context.cacheDir, "pkg-probe-${System.nanoTime()}.apk")
        try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("base.apk")
                    ?: zip.entries().asSequence().firstOrNull { !it.isDirectory && it.name.endsWith(".apk", true) }
                    ?: return@runCatching null
                zip.getInputStream(entry).use { input -> extracted.outputStream().use { input.copyTo(it) } }
            }
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(extracted.absolutePath, 0)?.packageName
        } finally {
            extracted.delete()
        }
    }.getOrNull()

    fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
    }.isSuccess

    /** True when the received app is not on this phone yet (or its package could not be read). */
    fun needsInstall(context: Context, file: File): Boolean {
        if (!isAppArchive(file)) return false
        val name = packageName(context, file) ?: return true
        return !isInstalled(context, name)
    }
}
