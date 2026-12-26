package com.auth.thekami.icons

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.RectF
import android.util.Xml
import com.caverock.androidsvg.SVG
import org.xmlpull.v1.XmlPullParser
import java.io.OutputStream

internal object IconRasterizer {
    const val ThumbnailSize = 160
    const val MaxGallery = 12 * 1024 * 1024
    private const val SvgNamespace = "http://www.w3.org/2000/svg"
    private const val XlinkNamespace = "http://www.w3.org/1999/xlink"
    private val elements = setOf("svg", "g", "defs", "title", "desc", "path", "rect", "circle", "ellipse", "line",
        "polyline", "polygon", "linearGradient", "radialGradient", "stop")
    private val fragment = Regex("#[A-Za-z0-9_.:-]{1,100}")
    private val localUrl = Regex("url\\(\\s*['\"]?#[A-Za-z0-9_.:-]{1,100}['\"]?\\s*\\)", RegexOption.IGNORE_CASE)

    fun render(extension: String?, bytes: ByteArray, output: OutputStream) {
        val bitmap = try {
            if (extension == "svg") svg(bytes) else raster(extension, bytes)
        } catch (e: IconImportError) {
            throw e
        } catch (_: Exception) {
            throw IconImportError("Invalid icon image")
        }
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw IconImportError("Couldn't save icon")
        } finally { bitmap.recycle() }
    }

    private fun raster(extension: String?, bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        checkLimit(width in 1..8192 && height in 1..8192 && width.toLong() * height <= 32_000_000L)
        val mime = bounds.outMimeType
        if (when (extension) {
                null -> mime !in setOf("image/png", "image/jpeg", "image/webp", "image/heif", "image/avif")
                "png" -> mime != "image/png"
                "jpg", "jpeg" -> mime != "image/jpeg"
                else -> true
            }) throw IconImportError("Unsupported icon image")
        val options = BitmapFactory.Options().apply {
            while (maxOf(width, height) / inSampleSize.coerceAtLeast(1) > ThumbnailSize * 2) {
                inSampleSize = inSampleSize.coerceAtLeast(1) * 2
            }
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: throw IconImportError("Invalid icon image")
        val scale = minOf(1f, ThumbnailSize / maxOf(decoded.width, decoded.height).toFloat())
        return try {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1), true).also { if (it !== decoded) decoded.recycle() }
        } catch (e: Exception) { decoded.recycle(); throw e }
    }

    private fun svg(bytes: ByteArray): Bitmap {
        validateSvg(bytes)
        val svg = SVG.getFromString(bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF"))
        if (svg.documentViewBox == null) {
            val width = svg.documentWidth
            val height = svg.documentHeight
            if (!width.isFinite() || !height.isFinite() || width !in .01f..8192f || height !in .01f..8192f) unsafeSvg()
            svg.setDocumentViewBox(0f, 0f, width, height)
        }
        val box = svg.documentViewBox ?: unsafeSvg()
        if (box.isEmpty || !box.width().isFinite() || !box.height().isFinite()) unsafeSvg()
        val bitmap = Bitmap.createBitmap(ThumbnailSize, ThumbnailSize, Bitmap.Config.ARGB_8888)
        return try {
            svg.renderToCanvas(Canvas(bitmap), RectF(0f, 0f, ThumbnailSize.toFloat(), ThumbnailSize.toFloat()))
            val pixels = IntArray(ThumbnailSize * ThumbnailSize)
            bitmap.getPixels(pixels, 0, ThumbnailSize, 0, 0, ThumbnailSize, ThumbnailSize)
            if (pixels.none { it ushr 24 != 0 }) unsafeSvg()
            bitmap
        } catch (e: Exception) { bitmap.recycle(); throw e }
    }

    /** Static local geometry only. No expanding entities, external resources, scripts, CSS sheets or reuse trees. */
    internal fun validateSvg(bytes: ByteArray) {
        checkLimit(bytes.size in 1..256 * 1024)
        val text = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        if (text.contains("<!DOCTYPE", true) || text.contains("<!ENTITY", true)) unsafeSvg()
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            setInput(text.reader())
        }
        var nodes = 0
        var attributeChars = 0
        var root = false
        while (true) when (parser.nextToken()) {
            XmlPullParser.START_TAG -> {
                if (!root) {
                    if (parser.name != "svg") unsafeSvg()
                    root = true
                }
                checkLimit(++nodes <= 1500 && parser.depth <= 32 && parser.attributeCount <= 40)
                if (parser.name !in elements || parser.namespace !in setOf("", SvgNamespace)) unsafeSvg()
                for (i in 0 until parser.attributeCount) {
                    val name = parser.getAttributeName(i)
                    val namespace = parser.getAttributeNamespace(i)
                    val value = parser.getAttributeValue(i).trim()
                    attributeChars += value.length
                    checkLimit(attributeChars <= 128 * 1024)
                    if (namespace !in setOf("", XlinkNamespace) || name.startsWith("on", true)) unsafeSvg()
                    // Don't accept reference chains (including local gradient href inheritance).
                    if (name.equals("href", true) || name.equals("src", true) || value.any { it == '\\' || it == '@' }) unsafeSvg()
                    if (value.contains("url", true) && localUrl.replace(value, "").contains("url", true)) unsafeSvg()
                    if (name in setOf("clip-path", "mask", "filter")) unsafeSvg()
                    if (name == "style" && listOf("mask", "clip-path", "filter").any { value.contains(it, true) }) unsafeSvg()
                    if (name == "id" && !fragment.matches("#$value")) unsafeSvg()
                }
            }
            XmlPullParser.DOCDECL, XmlPullParser.PROCESSING_INSTRUCTION, XmlPullParser.ENTITY_REF -> unsafeSvg()
            XmlPullParser.END_DOCUMENT -> break
        }
        if (!root) unsafeSvg()
    }

    private fun unsafeSvg(): Nothing = throw IconImportError("Unsupported SVG content")
}
