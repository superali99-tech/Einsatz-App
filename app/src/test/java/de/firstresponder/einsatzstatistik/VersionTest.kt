package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.NEUIGKEITEN
import org.junit.Assert.assertEquals
import org.junit.Test

class VersionTest {
    /** "Was ist neu" muss zur Versionsnummer der App passen. */
    @Test
    fun wasIstNeuPasstZurVersion() {
        assertEquals(BuildConfig.VERSION_NAME.substringBefore('-'), NEUIGKEITEN.first().version)
    }
}
