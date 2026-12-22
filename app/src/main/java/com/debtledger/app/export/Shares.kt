package com.debtledger.app.export

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object Shares {
    fun uriFor(activity: Activity, file: File): Uri =
        FileProvider.getUriForFile(activity, activity.packageName + ".fileprovider", file)

    fun share(activity: Activity, file: File, mime: String, pkg: String? = null) {
        val uri = uriFor(activity, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (pkg != null) setPackage(pkg)
        }
        try {
            activity.startActivity(if (pkg != null) intent else Intent.createChooser(intent, null))
        } catch (e: ActivityNotFoundException) {
            if (pkg != null) share(activity, file, mime, null)
        }
    }

    fun print(activity: Activity, file: File, jobName: String) {
        val pm = activity.getSystemService(Activity.PRINT_SERVICE) as PrintManager
        pm.print(jobName, PdfPrintAdapter(file, jobName), null)
    }
}

private class PdfPrintAdapter(private val file: File, private val name: String) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?, cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback, extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
    ) {
        try {
            FileInputStream(file).use { input -> FileOutputStream(destination.fileDescriptor).use { input.copyTo(it) } }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        }
    }
}

object MessageSender {
    /** تطبيع رقم الهاتف لواتساب؛ الأرقام المحلية تُعامل كأرقام يمنية (967). */
    fun normalizePhone(raw: String?): String? {
        var d = raw.orEmpty().filter { it.isDigit() }
        if (d.isEmpty()) return null
        if (d.startsWith("00")) d = d.drop(2)
        else if (d.startsWith("0")) d = "967" + d.drop(1)
        else if (d.length == 9 && d.startsWith("7")) d = "967$d"
        return d
    }

    fun open(activity: Activity, phone: String?, text: String) {
        val n = normalizePhone(phone)
        val intent = if (n != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(text)))
        } else {
            Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }, null)
        }
        try {
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + (n ?: ""))).putExtra("sms_body", text)
            runCatching { activity.startActivity(sms) }
        }
    }
}
