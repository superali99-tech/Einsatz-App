package de.firstresponder.einsatzstatistik.plattform

import androidx.compose.ui.graphics.ImageBitmap

/** Das Bild als PNG-Datei (zum Teilen). */
expect fun ImageBitmap.alsPng(): ByteArray
