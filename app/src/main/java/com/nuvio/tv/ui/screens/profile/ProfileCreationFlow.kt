package com.nuvio.tv.ui.screens.profile

internal enum class ProfileCreationStage {
    Name,
    Pin,
    Avatar,
    Summary,
    Welcome
}

internal enum class ProfileNameKeyboardMode {
    Lowercase,
    Uppercase,
    Numeric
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

internal fun profileNameKeyboardRows(mode: ProfileNameKeyboardMode): List<List<String>> =
    when (mode) {
        ProfileNameKeyboardMode.Lowercase -> listOf(
            listOf("a", "b", "c", "d", "e", "f"),
            listOf("g", "h", "i", "j", "k", "l"),
            listOf("m", "n", "ñ", "o", "p", "q"),
            listOf("r", "s", "t", "u", "v", "w"),
            listOf("x", "y", "z")
        )
        ProfileNameKeyboardMode.Uppercase -> listOf(
            listOf("A", "B", "C", "D", "E", "F"),
            listOf("G", "H", "I", "J", "K", "L"),
            listOf("M", "N", "Ñ", "O", "P", "Q"),
            listOf("R", "S", "T", "U", "V", "W"),
            listOf("X", "Y", "Z")
        )
        ProfileNameKeyboardMode.Numeric -> listOf(
            listOf("1", "2", "3", "4", "5", "6"),
            listOf("7", "8", "9", "0", ".", "-"),
            listOf("@", "#", "&", "_", "/", ":")
        )
    }

private const val PROFILE_PIN_LENGTH = 4
