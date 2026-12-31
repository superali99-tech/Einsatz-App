package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.gleichWie

/** Farbe und Symbol einer Einsatzart für die bunten Karten. */
class EinsatzartStil(val icon: ImageVector, val farbe: Color)

/**
 * Feste Farbe je Einsatzart (dieselben, für Farbfehlsichtigkeit geprüften Farben wie in den
 * Diagrammen) – dazu immer ein eigenes Symbol, damit die Farbe nie allein steht. Im
 * Nachtdienst-Modus bleibt nur das Symbol, alles andere würde blenden.
 */
@Composable
fun einsatzartStil(art: String): EinsatzartStil {
    val reihen = LocalDiagrammFarben.current.reihen
    val nacht = LocalNacht.current
    val ruhig = MaterialTheme.colorScheme.onSurfaceVariant
    fun stil(icon: ImageVector, farbe: Color) = EinsatzartStil(icon, if (nacht) ruhig else farbe)
    return when {
        art.gleichWie("Internistisch") -> stil(Icons.Filled.Favorite, reihen[0])
        art.gleichWie("Traumatologisch") -> stil(Icons.Filled.Healing, reihen[1])
        art.gleichWie("Reanimation") -> stil(Icons.Filled.MonitorHeart, reihen[2])
        art.gleichWie("Neurologisch") -> stil(Icons.Filled.Psychology, reihen[3])
        else -> stil(Icons.Filled.MedicalServices, MaterialTheme.colorScheme.outline)
    }
}

/** Rundes Symbol der Einsatzart. Die Art selbst steht als Text auf der Karte, deshalb ohne Beschreibung. */
@Composable
fun EinsatzartSymbol(stil: EinsatzartStil, modifier: Modifier = Modifier, groesse: Dp = 40.dp) {
    Box(
        modifier
            .size(groesse)
            .background(stil.farbe.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(stil.icon, contentDescription = null, tint = stil.farbe, modifier = Modifier.size(groesse * 0.55f))
    }
}
