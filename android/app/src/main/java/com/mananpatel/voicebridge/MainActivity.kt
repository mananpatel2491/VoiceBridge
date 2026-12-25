package com.mananpatel.voicebridge

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidClientHeaders.init(this)
        val appContext = applicationContext
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    VoiceBridgeScreen(
                        viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    MainViewModel(
                                        recordingFile = File(appContext.filesDir, "recording.wav"),
                                        apiKey = BuildConfig.GCP_STT_API_KEY,
                                        tts = AndroidTts(appContext),
                                    )
                                }
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceBridgeScreen(vm: MainViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var permissionGranted by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        permissionDenied = !granted
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val idle = !state.isBusy && !state.isRecording

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("VoiceBridge", style = MaterialTheme.typography.headlineMedium)

        if (permissionDenied) {
            ErrorCard(
                "Microphone permission denied.\n" +
                    "Go to Settings > Apps > VoiceBridge > Permissions to enable it."
            )
        }

        // -- One button per speaker: tap, speak, tap again. The rest runs by itself. --
        TalkButton("ગુજરાતી બોલો", "Gujarati → English", Direction.GUJARATI_TO_ENGLISH, state, permissionGranted, vm)
        TalkButton("Speak English", "English → ગુજરાતી", Direction.ENGLISH_TO_GUJARATI, state, permissionGranted, vm)

        if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            text = state.statusMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        state.errorMessage?.let { ErrorCard("Error: $it") }

        if (state.translatedText.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Translation (${state.direction.target.displayName})",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(state.translatedText, style = MaterialTheme.typography.headlineSmall)
                    if (state.isSpeaking) {
                        OutlinedButton(onClick = vm::stopSpeaking) { Text("Stop speaking") }
                    } else {
                        Button(onClick = vm::speakTranslation, enabled = idle) { Text("Speak again") }
                    }
                }
            }
        }

        state.missingVoice?.let { language ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This phone has no ${language.displayName} voice yet, so the translation " +
                            "is text only. Install the voice, then tap Speak again."
                    )
                    OutlinedButton(onClick = { openVoiceInstaller(context) }) { Text("Get voices") }
                }
            }
        }

        HorizontalDivider()

        // -- What was heard. Correct it, or type here without recording. --
        OutlinedTextField(
            value = state.transcript,
            onValueChange = vm::onTranscriptEdited,
            label = { Text("What was said (${state.direction.source.displayName})") },
            placeholder = { Text("Speak, or type Gujarati or English here") },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "transcript-field" },
            minLines = 2,
            enabled = idle,
        )
        Button(onClick = vm::translate, enabled = idle && state.transcript.isNotBlank()) {
            Text("Translate to ${state.direction.target.displayName}")
        }
        if (state.hasRecording) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = vm::playRecording, enabled = idle) { Text("Play recording") }
                OutlinedButton(onClick = vm::retryRecording, enabled = idle) { Text("Try again") }
            }
        }
    }
}

@Composable
private fun TalkButton(
    label: String,
    caption: String,
    direction: Direction,
    state: UiState,
    permissionGranted: Boolean,
    vm: MainViewModel,
) {
    val recordingThis = state.isRecording && state.direction == direction
    Button(
        onClick = { if (recordingThis) vm.stopRecording() else vm.startRecording(direction) },
        enabled = recordingThis || (permissionGranted && !state.isBusy && !state.isRecording),
        colors = if (recordingThis) {
            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        } else {
            ButtonDefaults.buttonColors()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (recordingThis) "■ Stop" else label,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(caption, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

/** Opens the text-to-speech engine's voice download screen, or its settings if there is none. */
private fun openVoiceInstaller(context: Context) {
    for (action in listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, "com.android.settings.TTS_SETTINGS")) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // try the next one
        }
    }
}
