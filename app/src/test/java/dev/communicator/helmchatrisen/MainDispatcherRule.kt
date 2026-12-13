package dev.communicator.helmchatrisen

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Replaces the Android main dispatcher with a test dispatcher for the duration of a test.
 *
 * ViewModels launch work in `viewModelScope`, which is bound to `Dispatchers.Main`. Local JVM
 * tests have no main looper, so the dispatcher must be swapped before a ViewModel is created.
 * Use [dispatcher]`.scheduler` to run the queued work explicitly.
 *
 * @param dispatcher the dispatcher exposed as `Dispatchers.Main`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
