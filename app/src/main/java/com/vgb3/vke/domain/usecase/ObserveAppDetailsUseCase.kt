package com.vgb3.vke.domain.usecase

import com.vgb3.vke.domain.model.AppDetails
import com.vgb3.vke.domain.repository.AppRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveAppDetailsUseCase @Inject constructor(private val repository: AppRepository) {
    operator fun invoke(id: String): Flow<AppDetails> = repository.observeAppDetails(id)
}
