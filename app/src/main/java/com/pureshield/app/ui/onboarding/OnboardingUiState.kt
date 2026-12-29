package com.pureshield.app.ui.onboarding

import com.pureshield.core.common.model.PermissionChecklist

data class OnboardingUiState(
    val permissions: PermissionChecklist = PermissionChecklist(),
    val statusMessage: String? = null
)
