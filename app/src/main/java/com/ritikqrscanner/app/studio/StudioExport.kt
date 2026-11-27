package com.ritikqrscanner.app.studio

import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import java.io.OutputStream

internal enum class StudioExport(val extension: String, val mime: String) {
    PNG("png", "image/png"), SVG("svg", "image/svg+xml"), PDF("pdf", "application/pdf");

    fun write(image: Bitmap, output: OutputStream) {
        when (this) {
            PNG -> check(image.compress(Bitmap.CompressFormat.PNG, 100, output))
            PDF -> withPdfDocument { document ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(image.width, image.height, 1).create())
                page.canvas.drawBitmap(image, 0f, 0f, null)
                document.finishPage(page)
                document.writeTo(output)
            }
            SVG -> writeSvg(image, output)
        }
    }

    private fun writeSvg(image: Bitmap, output: OutputStream) {
        val writer = output.bufferedWriter(Charsets.UTF_8)
        writer.write("""<svg xmlns="http://www.w3.org/2000/svg" width="${image.width}" height="${image.height}" viewBox="0 0 ${image.width} ${image.height}" shape-rendering="crispEdges">""")
        val pixels = IntArray(image.width)
        for (y in 0 until image.height) {
            image.getPixels(pixels, 0, image.width, 0, y, image.width, 1)
            var start = 0
            while (start < image.width) {
                val color = pixels[start]
                var end = start + 1
                while (end < image.width && pixels[end] == color) end++
                val hex = (color and 0xffffff).toString(16).padStart(6, '0')
                writer.write("""<rect x="$start" y="$y" width="${end - start}" height="1" fill="#$hex"/>""")
                start = end
            }
        }
        writer.write("</svg>")
        writer.flush()
    }
}

internal inline fun withPdfDocument(block: (PdfDocument) -> Unit) {
    val document = PdfDocument()
    try { block(document) } finally { document.close() }
}
