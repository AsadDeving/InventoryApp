package uz.ttpu.inventar.di

import org.koin.core.context.stopKoin
import org.koin.dsl.module
import uz.ttpu.inventar.feature.home.HomeViewModel
import uz.ttpu.inventar.platform.Platform
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Guards the DI graph: if a dependency is missing, this fails in CI instead of crashing the app at startup. */
class SharedModuleTest {

    @AfterTest
    fun tearDown() = stopKoin()

    @Test
    fun homeViewModelResolves() {
        val fakePlatform = module {
            single<Platform> {
                object : Platform {
                    override val name = "TestOS"
                    override val osVersion = "1.0"
                }
            }
        }
        // Later modules override the real platform so the test runs on any host.
        val koin = initKoin(extraModules = listOf(fakePlatform)) { allowOverride(true) }.koin
        assertEquals("Raqamli inventar", koin.get<HomeViewModel>().state.value.appName)
    }
}
