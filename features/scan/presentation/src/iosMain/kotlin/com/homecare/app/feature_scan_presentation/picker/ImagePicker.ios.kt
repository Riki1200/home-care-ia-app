package com.homecare.app.feature_scan_presentation.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS photo picking (PHPicker + Apple Vision) is implemented in Milestone 4. */
@Composable
actual fun rememberImagePicker(onPicked: (ByteArray?) -> Unit): ImagePickerLauncher =
    remember { ImagePickerLauncher(isSupported = false) { onPicked(null) } }
