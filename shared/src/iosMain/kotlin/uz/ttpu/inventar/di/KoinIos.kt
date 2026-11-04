package uz.ttpu.inventar.di

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import uz.ttpu.inventar.feature.home.HomeViewModel

/** Swift has no default arguments or reified generics, so iOS gets plain functions. */
fun initKoinIos() {
    initKoin()
}

object IosViewModels : KoinComponent {
    fun home(): HomeViewModel = get()
}
