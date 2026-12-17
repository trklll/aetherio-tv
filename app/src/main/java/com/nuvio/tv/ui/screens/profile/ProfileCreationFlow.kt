package com.nuvio.tv.ui.screens.profile

internal enum class ProfileCreationStage {
    Name,
    Pin,
    Avatar,
    Summary,
    Welcome
}

internal fun nextProfileCreationStage(stage: ProfileCreationStage): ProfileCreationStage? =
    when (stage) {
        ProfileCreationStage.Name -> ProfileCreationStage.Pin
        ProfileCreationStage.Pin -> ProfileCreationStage.Avatar
        ProfileCreationStage.Avatar -> ProfileCreationStage.Summary
        ProfileCreationStage.Summary -> ProfileCreationStage.Welcome
        ProfileCreationStage.Welcome -> null
    }

internal fun previousProfileCreationStage(stage: ProfileCreationStage): ProfileCreationStage? =
    when (stage) {
        ProfileCreationStage.Name,
        ProfileCreationStage.Welcome -> null
        ProfileCreationStage.Pin -> ProfileCreationStage.Name
        ProfileCreationStage.Avatar -> ProfileCreationStage.Pin
        ProfileCreationStage.Summary -> ProfileCreationStage.Avatar
    }

internal fun profilePinCompletionStage(pinReturnsToSummary: Boolean): ProfileCreationStage =
    if (pinReturnsToSummary) ProfileCreationStage.Summary else ProfileCreationStage.Avatar

internal fun isProfilePinComplete(pin: String): Boolean =
    pin.length == PROFILE_PIN_LENGTH && pin.all { it.isDigit() }

internal fun isValidOptionalProfilePin(pin: String): Boolean =
    pin.isEmpty() || isProfilePinComplete(pin)

private const val PROFILE_PIN_LENGTH = 4
