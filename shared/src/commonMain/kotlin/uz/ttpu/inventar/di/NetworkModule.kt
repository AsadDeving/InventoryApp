package uz.ttpu.inventar.di

import org.koin.dsl.module
import uz.ttpu.inventar.data.repository.WriteOffRepositoryImpl
import uz.ttpu.inventar.domain.writeoff.WriteOffRepository
import uz.ttpu.inventar.data.repository.SigningRepositoryImpl
import uz.ttpu.inventar.domain.signing.SigningRepository
import uz.ttpu.inventar.data.repository.ConflictRepositoryImpl
import uz.ttpu.inventar.data.repository.SyncRepositoryImpl
import uz.ttpu.inventar.domain.sync.ConflictRepository
import uz.ttpu.inventar.domain.sync.SyncRepository
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.repository.CountingRepositoryImpl
import uz.ttpu.inventar.domain.counting.CountingRepository
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.data.repository.PushRepositoryImpl
import uz.ttpu.inventar.domain.push.PushRepository
import uz.ttpu.inventar.data.remote.GateApi
import uz.ttpu.inventar.data.repository.GateRepositoryImpl
import uz.ttpu.inventar.domain.gate.GateRepository
import uz.ttpu.inventar.data.remote.PropertyApi
import uz.ttpu.inventar.data.repository.ApprovalRepositoryImpl
import uz.ttpu.inventar.data.repository.BackendPropertyRepository
import uz.ttpu.inventar.data.repository.PropertyRepositoryImpl
import uz.ttpu.inventar.domain.approval.ApprovalRepository
import uz.ttpu.inventar.domain.property.PropertyRepository
import uz.ttpu.inventar.data.remote.FaultApi
import uz.ttpu.inventar.data.repository.FaultRepositoryImpl
import uz.ttpu.inventar.domain.fault.FaultRepository
import uz.ttpu.inventar.data.repository.InitialLabelingRepositoryImpl
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.data.repository.PublicItemRepositoryImpl
import uz.ttpu.inventar.data.repository.LabelRepositoryImpl
import uz.ttpu.inventar.data.repository.MovementRepositoryImpl
import uz.ttpu.inventar.domain.item.ItemRepository
import uz.ttpu.inventar.domain.item.PublicItemRepository
import uz.ttpu.inventar.domain.label.LabelRepository
import uz.ttpu.inventar.domain.labeling.InitialLabelingRepository
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.data.remote.AuthApi
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.LabelApi
import uz.ttpu.inventar.data.remote.InitialLabelingApi
import uz.ttpu.inventar.data.remote.MovementApi
import uz.ttpu.inventar.data.remote.SessionEvents
import uz.ttpu.inventar.data.remote.createHttpClient
import uz.ttpu.inventar.data.remote.platformHttpEngine

/**
 * Needs from the app: an [uz.ttpu.inventar.data.remote.ApiConfig] and a [uz.ttpu.inventar.data.remote.TokenStore].
 * The engine is a separate definition so tests can swap in Ktor's MockEngine.
 */
val networkModule = module {
    single { SessionEvents() }
    single { platformHttpEngine(get()) }
    single {
        val events: SessionEvents = get()
        createHttpClient(
            engine = get(),
            config = get(),
            tokenStore = get(),
            onSessionExpired = { events.notifyExpired() },
        )
    }
    single { AuthApi(get()) }
    single { ItemApi(get(), useBackendApi = get<ApiConfig>().useBackendApi) }
    single { LabelApi(get()) }
    single { InitialLabelingApi(get()) }
    single { MovementApi(get()) }

    // Data layer: repository implementations bound to the domain interfaces.
    single<ItemRepository> { ItemRepositoryImpl(get()) }
    single<PublicItemRepository> { PublicItemRepositoryImpl(get()) }
    single<LabelRepository> { LabelRepositoryImpl(get()) }
    single<InitialLabelingRepository> { InitialLabelingRepositoryImpl(get()) }
    single<MovementRepository> { MovementRepositoryImpl(get()) }
    single { FaultApi(get()) }
    single<FaultRepository> { FaultRepositoryImpl(get()) }
    single { PropertyApi(get()) }
    single<PropertyRepository> {
        if (get<ApiConfig>().useBackendApi) BackendPropertyRepository(get(), get())
        else PropertyRepositoryImpl(get())
    }
    single<ApprovalRepository> { ApprovalRepositoryImpl(get()) }
    single { GateApi(get()) }
    single<GateRepository> { GateRepositoryImpl(get()) }
    single<PushRepository> { PushRepositoryImpl(get(), get()) }

    // K4.1 offline database (the platform module supplies the SqlDriver).
    single { LocalDatabase(get()) }
    single { OutboxRepositoryImpl(get()) }
    single<OutboxRepository> { get<OutboxRepositoryImpl>() }
    single { CountingApi(get()) }
    single<CountingRepository> { CountingRepositoryImpl(get(), get(), get()) }
    single<SyncRepository> { SyncRepositoryImpl(get(), get()) }
    single<SigningRepository> { SigningRepositoryImpl(get()) }
    single<WriteOffRepository> { WriteOffRepositoryImpl(get()) }
    single<ConflictRepository> { ConflictRepositoryImpl(get()) }
}
