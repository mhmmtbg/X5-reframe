package com.mhmmtbg.x5reframe.pick

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract
import androidx.documentfile.provider.DocumentFile
import com.mhmmtbg.x5reframe.ui.Device
import java.io.File

/** Ne seçilecek: medya (video + fotoğraf + .insv), görsel, müzik, LUT ya da klasör. */
enum class PickKind(val title: String, val mimes: Array<String>, val exts: Set<String>) {
    MEDIA("Video ve fotoğraf seç", arrayOf("video/*", "image/*", "application/octet-stream", "*/*"),
        setOf("insv", "insp", "lrv", "mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi", "ts", "jpg", "jpeg", "png", "webp", "heic")),
    IMAGE("Görsel seç", arrayOf("image/*"), setOf("jpg", "jpeg", "png", "webp", "heic", "gif", "bmp")),
    AUDIO("Müzik seç", arrayOf("audio/*"), setOf("mp3", "m4a", "aac", "wav", "ogg", "opus", "flac")),
    LUT("LUT seç (.cube)", arrayOf("*/*"), setOf("cube")),
    FOLDER("Klasör seç", emptyArray(), setOf("insv", "insp")),
}

class PickRequest(val kind: PickKind, val multiple: Boolean = false)

/**
 * Dosya / klasör seçimi. Telefonda ve tablette sistem seçicisi açılır; sistem seçicisi olmayan cihazlarda
 * (Android TV) uygulamanın kendi dosya gezgini ([FileBrowserActivity]) kullanılır. Sonuç her durumda aynı: adres listesi.
 */
class PickFiles : ActivityResultContract<PickRequest, List<Uri>>() {
    override fun createIntent(context: Context, input: PickRequest): Intent {
        val system = if (input.kind == PickKind.FOLDER) Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        else Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(input.kind.mimes.singleOrNull() ?: "*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, input.kind.mimes).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, input.multiple)
        // TV'lerde bu istekleri karşılayan ama hiçbir şey yapmayan bir "boş" sistem paketi bulunur; ona güvenilmez.
        val own = Device.isTv(context) || system.resolveActivity(context.packageManager) == null
        return if (own) Intent(context, FileBrowserActivity::class.java)
            .putExtra(FileBrowserActivity.EXTRA_KIND, input.kind.name).putExtra(FileBrowserActivity.EXTRA_MULTI, input.multiple)
        else system
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        intent.getStringArrayExtra(FileBrowserActivity.RESULT_URIS)?.let { a -> return a.map(Uri::parse) }
        val out = LinkedHashSet<Uri>()
        intent.data?.let { out += it }
        intent.clipData?.let { c -> for (i in 0 until c.itemCount) c.getItemAt(i).uri?.let { out += it } }
        return out.toList()
    }
}

/** Belge ağacı (SAF) ve doğrudan dosya yolu (TV, USB) adreslerini tek biçimde ele alır. */
object Docs {
    fun tree(context: Context, uri: Uri): DocumentFile? =
        if (uri.scheme == "file") uri.path?.let { DocumentFile.fromFile(File(it)) }
        else runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()

    fun canDelete(context: Context, uri: Uri): Boolean =
        if (uri.scheme == "file") uri.path?.let { File(it).canWrite() } == true else DocumentsContract.isDocumentUri(context, uri)

    fun delete(context: Context, uri: Uri): Boolean = runCatching {
        if (uri.scheme == "file") File(uri.path!!).delete() else DocumentsContract.deleteDocument(context.contentResolver, uri)
    }.getOrDefault(false)
}
