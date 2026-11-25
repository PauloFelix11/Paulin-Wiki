package com.paulinwiki.data.images

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copia imagens para dentro do app (filesDir/images), reduzidas e em pé,
 * para que nenhuma foto dependa da galeria do celular continuar igual.
 */
class ImageStore(
    private val filesDir: File,
    private val resolver: ContentResolver,
) : ImageDeleter {

    suspend fun importUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Não foi possível abrir a imagem")
        process(bytes)
    }

    suspend fun importBytes(bytes: ByteArray): String = withContext(Dispatchers.IO) { process(bytes) }

    fun file(path: String): File = File(filesDir, path)

    /** A foto reduzida (lado maior ≤ 1024 px, JPEG) para mandar à IA: menos dados e menos custo. */
    suspend fun jpegForAi(path: String, maxSide: Int = AI_SIDE): ByteArray = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeFile(file(path).path) ?: throw IllegalArgumentException("Não foi possível abrir a foto")
        val longest = maxOf(bitmap.width, bitmap.height)
        val scaled = if (longest <= maxSide) bitmap else {
            val r = maxSide.toFloat() / longest
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * r).toInt().coerceAtLeast(1), (bitmap.height * r).toInt().coerceAtLeast(1), true)
        }
        java.io.ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    }

    /** Só apaga arquivos que estejam dentro de filesDir/images. */
    override fun delete(path: String) {
        val target = file(path).canonicalFile
        val dir = File(filesDir, DIR).canonicalFile
        if (target.parentFile == dir) target.delete()
    }

    private fun process(bytes: ByteArray): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("Formato de imagem não suportado")
        }

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IllegalArgumentException("Formato de imagem não suportado")

        val oriented = orient(scaleToFit(decoded), exifOrientation(bytes))

        val dir = File(filesDir, DIR).apply { mkdirs() }
        val name = "${UUID.randomUUID()}.jpg"
        File(dir, name).outputStream().use { oriented.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        return "$DIR/$name"
    }

    private fun scaleToFit(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= MAX_SIDE) return bitmap
        val ratio = MAX_SIDE.toFloat() / longest
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun exifOrientation(bytes: ByteArray): Int = try {
        ExifInterface(ByteArrayInputStream(bytes))
            .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun orient(bitmap: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
    }

    companion object {
        const val AI_SIDE = 1024
        const val MAX_SIDE = 1600
        const val QUALITY = 85
        const val DIR = "images"
    }
}
