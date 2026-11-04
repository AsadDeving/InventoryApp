package uz.ttpu.inventar.presentation.home

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.testing.FakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeViewModelTest {

    private val fakePlatform = FakePlatform

    @Test
    fun initialStateShowsAppNameAndPlatform() = runTest {
        HomeViewModel(fakePlatform).state.test {
            val state = awaitItem()
            assertEquals("Raqamli inventar", state.appName)
            assertEquals("Salom!", state.greeting)
            assertEquals("TestOS 1.0", state.platformLine)
        }
    }
}
