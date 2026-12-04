package runee.`fun`.runeesync.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Dekode gambar pratinjau. Sisi terpanjang diperkecil agar memori tidak meledak pada foto besar. */
internal object ImageDecoder {
    const val MAX_BYTES = 10L * 1024 * 1024
    private const val MAX_SIDE = 2048

    fun decode(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Gambar tidak bisa dibaca." }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return checkNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)) { "Gambar tidak bisa dibaca." }
    }
}
