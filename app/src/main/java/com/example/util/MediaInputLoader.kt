package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.InputSourceKind
import com.example.data.model.NoteInputPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class PdfLoadResult(
    val pages: List<NoteInputPage>,
    val totalPdfPages: Int,
    val startPage: Int,
    val endPage: Int
)

object MediaInputLoader {
    private const val DEFAULT_MAX_DIMENSION_PX = 1600
    const val MAX_PDF_BATCH_PAGES = 15

    suspend fun loadImagePage(
        context: Context,
        uri: Uri,
        sourceKind: InputSourceKind,
        indexHint: Int,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX
    ): Result<NoteInputPage> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(context, uri, maxDimensionPx)
                ?: error("Could not decode the selected image.")
            val displayName = queryDisplayName(context, uri)
            val label = when {
                !displayName.isNullOrBlank() -> displayName.substringBeforeLast('.').take(28)
                sourceKind == InputSourceKind.CAMERA -> "Scan #$indexHint"
                else -> "Page #$indexHint"
            }
            NoteInputPage(
                label = label,
                sourceKind = sourceKind,
                bitmap = bitmap
            )
        }
    }

    suspend fun getPdfPageCount(
        context: Context,
        uri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("Could not open the selected PDF file.")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val count = renderer.pageCount
                    if (count <= 0) error("The PDF contains no renderable pages.")
                    count
                }
            }
        }
    }

    suspend fun loadPdfPages(
        context: Context,
        uri: Uri,
        startPage: Int = 1,
        endPage: Int? = null,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX
    ): Result<PdfLoadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: error("Could not open the selected PDF file.")
            val fileTitle = queryDisplayName(context, uri)
                ?.substringBeforeLast('.')
                ?.take(20)
                ?: "PDF"

            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val totalPages = renderer.pageCount
                    if (totalPages == 0) error("The PDF contains no renderable pages.")

                    val safeStart = startPage.coerceIn(1, totalPages)
                    val maxAllowedEnd = (safeStart + MAX_PDF_BATCH_PAGES - 1).coerceAtMost(totalPages)
                    val safeEnd = (endPage ?: maxAllowedEnd).coerceIn(safeStart, maxAllowedEnd)
                    val batchCount = safeEnd - safeStart + 1
                    val effectiveMaxDim = if (batchCount > 10) {
                        maxDimensionPx.coerceAtMost(1400)
                    } else {
                        maxDimensionPx
                    }

                    val pages = mutableListOf<NoteInputPage>()
                    for (pageNumber in safeStart..safeEnd) {
                        renderer.openPage(pageNumber - 1).use { page ->
                            val scale = effectiveMaxDim.toFloat() / max(page.width, page.height).coerceAtLeast(1)
                            val targetW = (page.width * scale.coerceAtMost(2.5f)).roundToInt().coerceAtLeast(1)
                            val targetH = (page.height * scale.coerceAtMost(2.5f)).roundToInt().coerceAtLeast(1)
                            // PdfRenderer strictly requires ARGB_8888 (RGB_565 throws Unsupported pixel format).
                            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pages.add(
                                NoteInputPage(
                                    label = "$fileTitle p.$pageNumber",
                                    sourceKind = InputSourceKind.PDF_PAGE,
                                    bitmap = bitmap
                                )
                            )
                        }
                    }
                    PdfLoadResult(
                        pages = pages,
                        totalPdfPages = totalPages,
                        startPage = safeStart,
                        endPage = safeEnd
                    )
                }
            }
        }
    }

    fun createCameraCaptureFile(context: Context): File {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        return File.createTempFile("papyrion_scan_", ".jpg", dir)
    }

    fun clearCameraCache(context: Context): Int {
        val dir = File(context.cacheDir, "captures")
        if (!dir.exists()) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.delete()) deleted++
        }
        return deleted
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val rotated = applyExifOrientation(context, uri, decoded)
        val longest = max(rotated.width, rotated.height)
        if (longest <= maxDimensionPx) return rotated

        val ratio = maxDimensionPx.toFloat() / longest
        val targetW = (rotated.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (rotated.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
        if (scaled != rotated) {
            rotated.recycle()
        }
        return scaled
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed != bitmap) {
            bitmap.recycle()
        }
        return transformed
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
