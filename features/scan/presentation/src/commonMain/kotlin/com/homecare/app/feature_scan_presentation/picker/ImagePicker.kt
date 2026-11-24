package com.homecare.app.feature_scan_presentation.picker

import androidx.compose.runtime.Composable

class ImagePickerLauncher(
    val isSupported: Boolean,
    val launch: () -> Unit,
)

/** Picks a photo from the gallery and returns its JPEG/PNG bytes (null if cancelled). */
@Composable
expect fun rememberImagePicker(onPicked: (ByteArray?) -> Unit): ImagePickerLauncher
