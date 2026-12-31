package de.firstresponder.einsatzstatistik

import androidx.lifecycle.viewModelScope
import de.firstresponder.einsatzstatistik.plattform.Plattform
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/**
 * Haupt-Dispatcher für Tests mit [AppViewModel]. Nach dem Test wird erst gewartet, bis die
 * Hintergrundarbeit der ViewModels beendet ist, und dann der Dispatcher zurückgesetzt. Sonst kann
 * ein noch laufender Auftrag genau dabei auf ihn zugreifen („Dispatchers.Main is used concurrently
 * with setting it“) – das ließ auf langsamen Rechnern ab und zu einen Test scheitern.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TestHaupt {
    private val offene = mutableListOf<AppViewModel>()

    fun starten(dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()) = Dispatchers.setMain(dispatcher)

    /** Neues ViewModel, das am Ende des Tests mit beendet wird. */
    fun vm(p: Plattform): AppViewModel = AppViewModel(p).also { offene += it }

    fun beenden() {
        runBlocking {
            withTimeout(20_000) { offene.forEach { it.viewModelScope.coroutineContext[Job]?.cancelAndJoin() } }
        }
        offene.clear()
        Dispatchers.resetMain()
    }
}
