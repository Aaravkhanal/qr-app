package com.ritikqrscanner.app.studio

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil

internal data class Label(val content: String, val caption: String)

internal object LabelSheet {
    fun zip(labels: List<Label>, output: OutputStream, render: (Label) -> Bitmap) {
        ZipOutputStream(output).use { archive ->
            labels.forEachIndexed { index, label ->
                val bitmap = render(label)
                try {
                    archive.putNextEntry(ZipEntry("qr-${index + 1}.png"))
                    StudioExport.PNG.write(bitmap, archive)
                    archive.closeEntry()
                } finally { bitmap.recycle() }
            }
        }
    }

    fun pdf(labels: List<Label>, millimeters: Float, quantity: Int, output: OutputStream, render: (Label) -> Bitmap) {
        require(millimeters in 15f..150f)
        val size = millimeters * 72f / 25.4f
        val margin = 24f
        val pitch = size + 12
        val height = size + 26
        val columns = ((595 - 2 * margin + 12) / pitch).toInt()
        val rows = ((842 - 2 * margin) / height).toInt()
        require(quantity in 1..columns * rows) { "At this size, up to ${columns * rows} labels fit per page." }
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        withPdfDocument { document ->
            val pageCount = ceil(labels.size.toDouble() / quantity).toInt()
            for (pageIndex in 0 until pageCount) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageIndex + 1).create())
                try {
                    val end = minOf(labels.size, (pageIndex + 1) * quantity)
                    for (index in pageIndex * quantity until end) {
                        val item = labels[index]
                        val slot = index % quantity
                        val x = margin + (slot % columns) * pitch
                        val y = margin + (slot / columns) * height
                        val image = render(item)
                        try {
                            page.canvas.drawBitmap(image, null, RectF(x, y, x + size, y + size), null)
                        } finally { image.recycle() }
                        val caption = TextUtils.ellipsize(item.caption, text, size, TextUtils.TruncateAt.END)
                        page.canvas.drawText(caption.toString(), x + size / 2, y + size + 12, text)
                    }
                } finally { document.finishPage(page) }
            }
            document.writeTo(output)
        }
    }
}
