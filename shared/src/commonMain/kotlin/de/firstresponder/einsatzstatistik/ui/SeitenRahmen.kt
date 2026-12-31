package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste

/** Gemeinsamer Rahmen der Seiten über den Bereichen: Zurück-Pfeil, Titel und eine kleine Zeile darunter. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeitenRahmen(
    titel: String,
    untertitel: String,
    snackbar: SnackbarHostState,
    onZurueck: () -> Unit,
    /** Aus, solange ein Dialog offen ist – dann schließt die Zurück-Taste diesen. */
    zurueckAktiv: Boolean = true,
    aktionen: @Composable RowScope.() -> Unit = {},
    knopf: @Composable () -> Unit = {},
    inhalt: @Composable (PaddingValues) -> Unit,
) {
    ZurueckTaste(aktiv = zurueckAktiv) { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text(titel, fontWeight = FontWeight.SemiBold)
                        Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = aktionen,
            )
        },
        floatingActionButton = knopf,
        snackbarHost = { SnackbarHost(snackbar) },
        content = inhalt,
    )
}
