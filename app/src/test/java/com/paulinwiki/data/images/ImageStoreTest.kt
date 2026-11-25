package com.paulinwiki.data.images

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var store: ImageStore
    private lateinit var filesDir: File

    @Before fun setUp() {
        filesDir = tmp.newFolder("files")
        store = ImageStore(filesDir, ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver)
    }

    private fun bitmapBytes(w: Int, h: Int, format: Bitmap.CompressFormat = Bitmap.CompressFormat.PNG): ByteArray {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        return ByteArrayOutputStream().also { bmp.compress(format, 90, it) }.toByteArray()
    }

    private fun sizeOf(path: String): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(store.file(path).absolutePath, o)
        return o.outWidth to o.outHeight
    }

    @Test fun importBytes_downscalesTo1600() = runTest {
        val path = store.importBytes(bitmapBytes(4000, 3000))
        assertEquals(1600 to 1200, sizeOf(path))
    }

    @Test fun importBytes_keepsSmallImageSize() = runTest {
        val path = store.importBytes(bitmapBytes(800, 600))
        assertEquals(800 to 600, sizeOf(path))
    }

    @Test fun importBytes_savesJpeg() = runTest {
        val path = store.importBytes(bitmapBytes(100, 100))
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(store.file(path).absolutePath, o)
        assertEquals("image/jpeg", o.outMimeType)
    }

    @Test fun importBytes_appliesExifRotation() = runTest {
        val f = tmp.newFile("rot.jpg").apply { writeBytes(bitmapBytes(400, 200, Bitmap.CompressFormat.JPEG)) }
        ExifInterface(f).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        val path = store.importBytes(f.readBytes())
        assertEquals(200 to 400, sizeOf(path))
    }

    @Test fun import_returnsRelativePath() = runTest {
        val path = store.importBytes(bitmapBytes(10, 10))
        assertTrue(path, Regex("^images/[0-9a-f-]{36}\\.jpg$").matches(path))
        assertTrue(File(filesDir, path).exists())
    }

    @Test fun importUri_readsThroughContentResolver() = runTest {
        val f = tmp.newFile("in.png").apply { writeBytes(bitmapBytes(300, 200)) }
        val path = store.importUri(Uri.fromFile(f))
        assertEquals(300 to 200, sizeOf(path))
    }

    @Test fun delete_removesFile_andIgnoresMissing() = runTest {
        val path = store.importBytes(bitmapBytes(10, 10))
        store.delete(path)
        assertFalse(store.file(path).exists())
        store.delete(path)
        store.delete("images/nao-existe.jpg")
    }

    @Test fun delete_refusesPathsOutsideImages() = runTest {
        val secret = File(filesDir, "secret.txt").apply { writeText("x") }
        store.delete("secret.txt")
        store.delete("images/../secret.txt")
        store.delete("../files/secret.txt")
        assertTrue(secret.exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun importBytes_rejectsNonImage() = runTest {
        store.importBytes(Random(1).nextBytes(512))
    }

    @Test fun jpegForAi_isSmallerJpeg() = runTest {
        val path = store.importBytes(bitmapBytes(4000, 3000))
        val bytes = store.jpegForAi(path)
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        assertEquals(1024 to 768, o.outWidth to o.outHeight)
        assertEquals("image/jpeg", o.outMimeType)
    }
}
