package com.mananpatel.voicebridge

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val calls = mutableListOf<String>()
    private var wav = CompletableDeferred(32_000L)
    private var heard: Result<String> = Result.success("કેમ છો")
    private var translated: Result<String> = Result.success("How are you")
    private var speech = CompletableDeferred(SpeechResult.SPOKEN)

    private val recorder = object : AudioCapture {
        override fun start(outputFile: File) { calls += "record" }
        override fun stop(): Deferred<Long> { calls += "stop"; return wav }
    }
    private val stt = object : SttProvider {
        override suspend fun transcribe(audioFile: File, language: Language, apiKey: String): Result<String> {
            calls += "stt ${language.tag}"
            return heard
        }
    }
    private val translator = object : TranslationProvider {
        override suspend fun translate(text: String, direction: Direction, apiKey: String): Result<String> {
            calls += "translate ${direction.source.code}>${direction.target.code} $text"
            return translated
        }
    }
    private val tts = object : TtsProvider {
        override suspend fun speak(text: String, language: Language): SpeechResult {
            calls += "speak ${language.tag} $text"
            return speech.await()
        }
        override fun shutdown() = Unit
    }

    private fun viewModel() = MainViewModel(File("unused.wav"), "key", tts, recorder, stt, translator)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `Gujarati turn runs to spoken English after Stop`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals(
            listOf("record", "stop", "stt gu-IN", "translate gu>en કેમ છો", "speak en-US How are you"),
            calls,
        )
        val s = vm.uiState.value
        assertEquals("કેમ છો", s.transcript)
        assertEquals("How are you", s.translatedText)
        assertFalse(s.isBusy || s.isSpeaking || s.isRecording)
        assertNull(s.errorMessage)
    }

    @Test
    fun `English turn runs to spoken Gujarati`() = runTest(dispatcher) {
        heard = Result.success("I miss you")
        translated = Result.success("તું યાદ આવે છે")
        val vm = viewModel()
        vm.startRecording(Direction.ENGLISH_TO_GUJARATI)
        vm.stopRecording()
        runCurrent()
        assertEquals(
            listOf("record", "stop", "stt en-US", "translate en>gu I miss you", "speak gu-IN તું યાદ આવે છે"),
            calls,
        )
    }

    @Test
    fun `transcription waits until the WAV is ready`() = runTest(dispatcher) {
        wav = CompletableDeferred()
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals(listOf("record", "stop"), calls)
        assertTrue(vm.uiState.value.isBusy)
        wav.complete(32_000)
        runCurrent()
        assertTrue("stt gu-IN" in calls)
    }

    @Test
    fun `a recording that could not be saved shows an error and stops`() = runTest(dispatcher) {
        wav = CompletableDeferred<Long>().apply { completeExceptionally(IOException("disk full")) }
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals("disk full", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isBusy)
        assertEquals(listOf("record", "stop"), calls)
    }

    @Test
    fun `recording stops by itself before the STT length limit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        advanceTimeBy(MainViewModel.MAX_RECORDING_MS - 1)
        assertTrue(vm.uiState.value.isRecording)
        advanceTimeBy(2)
        runCurrent()
        assertEquals("How are you", vm.uiState.value.translatedText)
        assertEquals(1, calls.count { it == "stop" })
    }

    @Test
    fun `the time limit of a finished recording does not stop the next one`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        advanceTimeBy(50_000)
        vm.stopRecording()
        runCurrent()
        vm.startRecording(Direction.ENGLISH_TO_GUJARATI)
        advanceTimeBy(10_000)
        assertTrue(vm.uiState.value.isRecording)
    }

    @Test
    fun `no speech is not translated`() = runTest(dispatcher) {
        heard = Result.success("")
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals("No speech heard. Try again.", vm.uiState.value.statusMessage)
        assertFalse(calls.any { it.startsWith("translate") })
        assertFalse(vm.uiState.value.isBusy)
    }

    @Test
    fun `Try again after a network error uses the same recording`() = runTest(dispatcher) {
        heard = Result.failure(IOException("offline"))
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals("offline", vm.uiState.value.errorMessage)
        heard = Result.success("કેમ છો")
        vm.retryRecording()
        runCurrent()
        assertNull(vm.uiState.value.errorMessage)
        assertEquals("How are you", vm.uiState.value.translatedText)
        assertEquals(1, calls.count { it == "record" })
    }

    @Test
    fun `failed translation keeps the transcript and does not speak`() = runTest(dispatcher) {
        translated = Result.failure(IOException("quota"))
        val vm = viewModel()
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        vm.stopRecording()
        runCurrent()
        assertEquals("કેમ છો", vm.uiState.value.transcript)
        assertEquals("quota", vm.uiState.value.errorMessage)
        assertFalse(calls.any { it.startsWith("speak") })
    }

    @Test
    fun `a missing voice keeps the text and says which language`() = runTest(dispatcher) {
        speech = CompletableDeferred(SpeechResult.VOICE_MISSING)
        val vm = viewModel()
        vm.onTranscriptEdited("Good night")
        vm.translate()
        runCurrent()
        assertEquals(Language.GUJARATI, vm.uiState.value.missingVoice)
        assertEquals("How are you", vm.uiState.value.translatedText)
        assertFalse(vm.uiState.value.isSpeaking)
    }

    @Test
    fun `typed text picks the direction and clears the old translation`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTranscriptEdited("Good night")
        vm.translate()
        runCurrent()
        vm.onTranscriptEdited("શુભ રાત્રી")
        assertEquals("", vm.uiState.value.translatedText)
        assertEquals(Direction.GUJARATI_TO_ENGLISH, vm.uiState.value.direction)
    }

    @Test
    fun `starting to record silences the speech`() = runTest(dispatcher) {
        speech = CompletableDeferred()
        val vm = viewModel()
        vm.onTranscriptEdited("Good night")
        vm.translate()
        runCurrent()
        assertTrue(vm.uiState.value.isSpeaking)
        vm.startRecording(Direction.GUJARATI_TO_ENGLISH)
        runCurrent()
        assertFalse(vm.uiState.value.isSpeaking)
        assertTrue(vm.uiState.value.isRecording)
        speech.complete(SpeechResult.SPOKEN)
        runCurrent()
        assertEquals("Listening... tap Stop when done.", vm.uiState.value.statusMessage)
    }
}
