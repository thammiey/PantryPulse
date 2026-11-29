package com.pantrypulse.app.ui.scan

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.pantrypulse.app.domain.NameTextParser
import com.pantrypulse.app.ui.components.ChipRow
import com.pantrypulse.app.ui.components.PillChip
import com.pantrypulse.app.ui.components.PrimaryButton
import com.pantrypulse.app.ui.components.PulseCard
import com.pantrypulse.app.ui.components.RoundButton
import com.pantrypulse.app.ui.components.SecondaryButton
import com.pantrypulse.app.ui.theme.PulseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Reads the product name printed on a pack. Text is read live; the biggest print is offered as chips, and
 * tapping several chips joins them in the order tapped (for names split over lines, like "Dove" + "Body Wash").
 */
@Composable
fun NameScanScreen(onResult: (String) -> Unit, onClose: () -> Unit) {
    val c = PulseTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val found = remember { mutableStateListOf<NameTextParser.Candidate>() }
    val chosen = remember { mutableStateListOf<String>() }
    var autoPicked by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Point at the product name on the pack") }
    val recognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    fun accept(candidates: List<NameTextParser.Candidate>) {
        candidates.forEach { cand ->
            val i = found.indexOfFirst { it.text.equals(cand.text, ignoreCase = true) }
            if (i == -1) found.add(cand) else if (cand.size > found[i].size) found[i] = cand
        }
        found.sortWith(compareByDescending<NameTextParser.Candidate> { it.size }.thenBy { it.top })
        while (found.size > 12) found.removeAt(found.lastIndex)
        if (!autoPicked && found.isNotEmpty()) { chosen.add(found.first().text); autoPicked = true }
        if (found.isNotEmpty()) status = "Tap the words that make up the name."
    }

    val analyzer = remember {
        var last = 0L
        ImageAnalysis.Analyzer { proxy ->
            val now = System.currentTimeMillis()
            @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
            val media = proxy.image
            if (media == null || now - last < 450) { proxy.close(); return@Analyzer }
            last = now
            recognizer.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                .addOnSuccessListener { text -> NameTextParser.candidates(text.toOcrLines()).takeIf { it.isNotEmpty() }?.let(::accept) }
                .addOnCompleteListener { proxy.close() }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch(Dispatchers.Main) {
            status = "Reading photo…"
            try {
                val names = NameTextParser.candidates(recognizeText(InputImage.fromFilePath(context, uri)).toOcrLines())
                if (names.isEmpty()) status = "No product name found in that photo. Try a closer, sharper shot." else accept(names)
            } catch (e: Exception) {
                status = "Couldn't read that photo."
            }
        }
    }

    val name = chosen.joinToString(" ")
    CameraPermissionGate("PantryPulse reads the product name from your photo, on your phone. Nothing is uploaded.") {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            CameraPreview(Modifier.fillMaxSize(), analyzer = analyzer)
            Box(
                Modifier.align(Alignment.Center).padding(bottom = 120.dp).fillMaxWidth(0.85f).height(160.dp)
                    .border(3.dp, c.accent, RoundedCornerShape(24.dp)),
            )
            Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClose)
                Spacer(Modifier.weight(1f))
                RoundButton(Icons.Outlined.PhotoLibrary, "Pick a photo", {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                })
            }
            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)) {
                PulseCard(padding = 16.dp) {
                    Text("Scan the name", style = MaterialTheme.typography.titleMedium)
                    Text(status, style = MaterialTheme.typography.bodySmall, color = c.muted)
                    if (found.isNotEmpty()) {
                        ChipRow {
                            found.take(8).forEach { cand ->
                                PillChip(cand.text, cand.text in chosen, { if (cand.text in chosen) chosen.remove(cand.text) else chosen.add(cand.text) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (found.isNotEmpty()) SecondaryButton("Reset", { found.clear(); chosen.clear(); autoPicked = false }, Modifier.weight(1f))
                        PrimaryButton(
                            if (name.isBlank()) "Waiting for the name…" else "Use · $name",
                            { if (name.isNotBlank()) onResult(name) }, Modifier.weight(2f), accent = true, enabled = name.isNotBlank(),
                        )
                    }
                }
            }
        }
    }
}
