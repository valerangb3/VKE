package com.vgb3.vke.presentation.details

import com.vgb3.vke.domain.model.AppDetails
import com.vgb3.vke.domain.model.SimilarApp

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data object Error : DetailsUiState
    data class Content(
        val details: AppDetails,
        val similarApps: List<SimilarApp>,
        val installState: InstallState = InstallState.NotInstalled,
        val isInWishlist: Boolean = details.isInWishlist,
    ) : DetailsUiState
}
