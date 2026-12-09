package cz.stokaret.app

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

object BarcodeUtils {
    fun toZxingFormat(name: String): BarcodeFormat = when (name) {
        "EAN_13" -> BarcodeFormat.EAN_13
        "EAN_8" -> BarcodeFormat.EAN_8
        "CODE_39" -> BarcodeFormat.CODE_39
        "UPC_A" -> BarcodeFormat.UPC_A
        "UPC_E" -> BarcodeFormat.UPC_E
        "ITF" -> BarcodeFormat.ITF
        "QR_CODE" -> BarcodeFormat.QR_CODE
        else -> BarcodeFormat.CODE_128
    }

    fun generate(value: String, formatName: String, width: Int = 1200, height: Int = 420): Bitmap {
        val format = toZxingFormat(formatName)
        val w = if (format == BarcodeFormat.QR_CODE) 900 else width
        val h = if (format == BarcodeFormat.QR_CODE) 900 else height
        val matrix: BitMatrix = MultiFormatWriter().encode(value, format, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (x in 0 until w) for (y in 0 until h) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
        return bitmap
    }
}
