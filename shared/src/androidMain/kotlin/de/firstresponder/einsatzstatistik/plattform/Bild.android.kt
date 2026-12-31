package de.firstresponder.einsatzstatistik.plattform

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

actual fun ImageBitmap.alsPng(): ByteArray {
    val bild = asAndroidBitmap()
    // Bilder aus der Grafikkarte zuerst in den normalen Speicher holen.
    val lesbar = if (bild.config == Bitmap.Config.HARDWARE) bild.copy(Bitmap.Config.ARGB_8888, false) else bild
    val aus = ByteArrayOutputStream()
    check(lesbar.compress(Bitmap.CompressFormat.PNG, 100, aus)) { "Bild konnte nicht gespeichert werden" }
    return aus.toByteArray()
}
