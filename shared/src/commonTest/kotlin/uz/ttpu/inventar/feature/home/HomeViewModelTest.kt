package uz.ttpu.inventar.feature.home

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.platform.Platform
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeViewModelTest {

    private val fakePlatform = object : Platform {
        override val name = "TestOS"
        override val osVersion = "1.0"
    }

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
