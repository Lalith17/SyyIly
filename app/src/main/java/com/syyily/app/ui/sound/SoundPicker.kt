package com.syyily.app.ui.sound

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable

/** Opens the system audio picker. Permission is taken by the view model that receives the URI. */
@Composable
fun rememberSoundFilePicker(onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) onPicked(uri)
    }
    return { launcher.launch(arrayOf("audio/*")) }
}
