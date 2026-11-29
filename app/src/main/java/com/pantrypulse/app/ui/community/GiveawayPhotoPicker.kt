package com.pantrypulse.app.ui.community

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.pantrypulse.app.ui.components.EyebrowText
import com.pantrypulse.app.ui.components.PulseCard
import com.pantrypulse.app.ui.components.SecondaryButton
import com.pantrypulse.app.ui.theme.PulseTheme
import java.io.File

/** "Add a photo" card for the give-away form: take one with the camera or pick one from the gallery. */
@Composable
fun GiveawayPhotoPicker(photo: Uri?, onPhoto: (Uri?) -> Unit, onProblem: (String) -> Unit) {
    val c = PulseTheme.colors
    val context = LocalContext.current
    var pending by remember { mutableStateOf<Uri?>(null) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) onPhoto(uri) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) onPhoto(pending) }
    fun launchCamera() {
        runCatching {
            val file = File(File(context.cacheDir, "photos").apply { mkdirs() }, "giveaway_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            pending = uri
            camera.launch(uri)
        }.onFailure { onProblem("Couldn't open the camera. You can choose a photo from your gallery instead.") }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else onProblem("Camera permission is needed to take a photo. You can choose one from your gallery instead.")
    }

    PulseCard {
        EyebrowText("Photo of the item (optional)")
        if (photo != null) {
            AsyncImage(
                photo, contentDescription = "Photo of the item",
                modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)).testTag("giveaway_photo"),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text("A photo helps people see what they're getting. Location data in the photo is removed before it is uploaded.", style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("Take photo", { cameraPermission.launch(Manifest.permission.CAMERA) })
            SecondaryButton("Choose photo", { gallery.launch("image/*") })
            if (photo != null) SecondaryButton("Remove", { onPhoto(null) })
        }
    }
}
