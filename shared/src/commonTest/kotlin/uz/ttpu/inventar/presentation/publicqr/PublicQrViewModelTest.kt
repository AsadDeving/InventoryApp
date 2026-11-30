package uz.ttpu.inventar.presentation.publicqr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.domain.item.PublicItem
import uz.ttpu.inventar.domain.item.PublicItemRepository
import uz.ttpu.inventar.domain.scan.QrParser
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PublicQrViewModelTest {
    private val parser = QrParser(setOf("inventar.ttpu.uz"))

    private val sample = PublicItem(
        id = "item-142",
        inventoryNumber = "TTPU-IT-000142",
        name = "Noutbuk Lenovo ThinkPad T14 Gen 4",
        category = "Kompyuter texnikasi",
        location = "B-bino · 204-xona",
        department = "Axborot texnologiyalari markazi",
    )

    private val repo = object : PublicItemRepository {
        override suspend fun lookup(id: String): Result<PublicItem> =
            if (id == sample.id) Result.success(sample) else Result.failure(AppException(AppError.NotFound))
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun validCameraQrLoadsPublicItem() = runTest {
        val vm = PublicQrViewModel(repo, parser)
        vm.onCameraCode("https://inventar.ttpu.uz/a/item-142")
        val state = vm.state.first { !it.loading && it.item != null }
        assertEquals("TTPU-IT-000142", state.item?.inventoryNumber)
        assertFalse(state.foreignCode)
        assertNull(state.error)
    }

    @Test
    fun foreignQrIsRejectedWithoutApiCall() = runTest {
        val vm = PublicQrViewModel(repo, parser)
        vm.onCameraCode("https://evil.example/a/item-142")
        assertTrue(vm.state.value.foreignCode)
        assertNull(vm.state.value.item)
    }

    @Test
    fun typedUnknownIdShowsNotFoundError() = runTest {
        val vm = PublicQrViewModel(repo, parser)
        vm.onQueryChanged("missing-99")
        vm.submitQuery()
        val state = vm.state.first { !it.loading && it.error != null }
        assertEquals(AppError.NotFound, state.error)
        assertNull(state.item)
    }
}
