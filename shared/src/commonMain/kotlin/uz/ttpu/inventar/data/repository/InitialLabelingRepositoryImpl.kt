package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.ExtraObjectDto
import uz.ttpu.inventar.data.remote.InitialLabelingApi
import uz.ttpu.inventar.data.remote.InitialLabelingResultDto
import uz.ttpu.inventar.data.remote.LabelLinkDto
import uz.ttpu.inventar.domain.labeling.InitialLabelingRepository
import uz.ttpu.inventar.domain.labeling.InitialLabelingSubmission
import uz.ttpu.inventar.domain.labeling.LabelingReceipt
import uz.ttpu.inventar.domain.labeling.RoomExpected

class InitialLabelingRepositoryImpl(private val api: InitialLabelingApi) : InitialLabelingRepository {
    override suspend fun expected(roomId: String): Result<RoomExpected> =
        api.expected(roomId).map { RoomExpected(it.room, it.items) }

    override suspend fun submit(roomId: String, submission: InitialLabelingSubmission): Result<LabelingReceipt> =
        api.submit(
            roomId,
            InitialLabelingResultDto(
                clientId = submission.clientId,
                links = submission.links.map { LabelLinkDto(it.labelId, it.item.id) },
                extras = submission.extras.map { ExtraObjectDto(it.labelId, it.description) },
                missingItemIds = submission.missingItemIds,
            ),
        ).map { LabelingReceipt(it.linked, it.extras, it.missing) }
}
