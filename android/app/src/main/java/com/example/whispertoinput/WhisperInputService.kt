/*
 * This file is part of Whisper To Input, see <https://github.com/j3soon/whisper-to-input>.
 *
 * Copyright (c) 2023-2025 Yan-Bin Diau, Johnson Sun
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.whispertoinput

import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.View
import android.content.Intent
import android.os.IBinder
import android.text.TextUtils
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.datastore.preferences.core.Preferences
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.DictionaryEntry
import com.example.whispertoinput.keyboard.WhisperKeyboard
import com.example.whispertoinput.recorder.RecorderManager
import com.example.whispertoinput.textops.TextOpsClient
import com.github.liuyueyi.quick.transfer.ChineseUtils
import com.github.liuyueyi.quick.transfer.constants.TransType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val RECORDED_AUDIO_FILENAME_M4A = "recorded.m4a"
private const val RECORDED_AUDIO_FILENAME_OGG = "recorded.ogg"
private const val AUDIO_MEDIA_TYPE_M4A = "audio/mp4"
private const val AUDIO_MEDIA_TYPE_OGG = "audio/ogg"
private const val IME_SWITCH_OPTION_AVAILABILITY_API_LEVEL = 28

class WhisperInputService : InputMethodService() {
    private val whisperKeyboard: WhisperKeyboard = WhisperKeyboard()
    private val whisperTranscriber: WhisperTranscriber = WhisperTranscriber()
    private val textOpsClient: TextOpsClient = TextOpsClient()
    private var recorderManager: RecorderManager? = null
    private var recordedAudioFilename: String = ""
    private var audioMediaType: String = AUDIO_MEDIA_TYPE_M4A
    private var useOggFormat: Boolean = false
    private var isFirstTime: Boolean = true

    // Last chunk tracking for edit mode
    private var lastCommittedText: String = ""
    private var lastCommittedLength: Int = 0

    // Edit mode state
    private var editTargetText: String = ""
    private var isEditingSelection: Boolean = false
    private var editTranscriptionJob: Job? = null

    private fun transcriptionCallback(text: String?) {
        if (!text.isNullOrEmpty()) {
            currentInputConnection?.commitText(text, 1)
            lastCommittedText = text
            lastCommittedLength = text.length
            CoroutineScope(Dispatchers.Main).launch {
                val autoSwitchBack = dataStore.data.map { preferences: Preferences ->
                    preferences[AUTO_SWITCH_BACK] ?: false
                }.first()
                if (autoSwitchBack) onSwitchIme()
            }
        }
        whisperKeyboard.reset()
    }

    private fun transcriptionExceptionCallback(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        whisperKeyboard.reset()
    }

    // Called when edit mode transcription finishes: send command + target to TextOps
    private fun editTranscriptionCallback(commandText: String?) {
        if (commandText.isNullOrEmpty()) {
            whisperKeyboard.reset()
            return
        }

        if (editTargetText.isEmpty()) {
            Toast.makeText(this, getString(R.string.edit_no_target), Toast.LENGTH_LONG).show()
            whisperKeyboard.reset()
            return
        }

        editTranscriptionJob = CoroutineScope(Dispatchers.Main).launch {
            val db = AppDatabase.getDatabase(this@WhisperInputService)
            val profile = db.textOpsProfileDao().getDefault()
            if (profile == null) {
                Toast.makeText(this@WhisperInputService, getString(R.string.edit_no_textops_profile), Toast.LENGTH_LONG).show()
                whisperKeyboard.reset()
                return@launch
            }

            var editedText: String? = null
            var editError: String? = null
            withContext(Dispatchers.IO) {
                try {
                    editedText = textOpsClient.editText(profile, editTargetText, commandText)
                } catch (e: Exception) {
                    editError = e.message
                }
            }

            if (editError != null) {
                Toast.makeText(this@WhisperInputService, editError, Toast.LENGTH_LONG).show()
                whisperKeyboard.reset()
                return@launch
            }

            editedText?.let { replaceEditTarget(it) }
            whisperKeyboard.reset()
        }
    }

    private fun replaceEditTarget(newText: String) {
        val inputConnection = currentInputConnection ?: return

        if (isEditingSelection) {
            // Replace current selection
            inputConnection.commitText(newText, 1)
        } else {
            // Replace last committed chunk
            if (lastCommittedLength > 0) {
                // Delete the last chunk
                inputConnection.deleteSurroundingText(lastCommittedLength, 0)
                inputConnection.commitText(newText, 1)
                lastCommittedText = newText
                lastCommittedLength = newText.length
            } else {
                Toast.makeText(this, getString(R.string.edit_no_target), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private suspend fun updateAudioFormat() {
        val backend = dataStore.data.map { preferences: Preferences ->
            preferences[SPEECH_TO_TEXT_BACKEND] ?: getString(R.string.settings_option_openai_api)
        }.first()

        useOggFormat = backend == getString(R.string.settings_option_nvidia_nim)
        if (useOggFormat) {
            recordedAudioFilename = "${externalCacheDir?.absolutePath}/${RECORDED_AUDIO_FILENAME_OGG}"
            audioMediaType = AUDIO_MEDIA_TYPE_OGG
        } else {
            recordedAudioFilename = "${externalCacheDir?.absolutePath}/${RECORDED_AUDIO_FILENAME_M4A}"
            audioMediaType = AUDIO_MEDIA_TYPE_M4A
        }
    }

    override fun onCreateInputView(): View {
        recorderManager = RecorderManager(this)

        ChineseUtils.preLoad(true, TransType.SIMPLE_TO_TAIWAN)
        ChineseUtils.preLoad(true, TransType.TAIWAN_TO_SIMPLE)

        CoroutineScope(Dispatchers.Main).launch { updateAudioFormat() }

        val shouldOfferImeSwitch: Boolean =
            if (Build.VERSION.SDK_INT >= IME_SWITCH_OPTION_AVAILABILITY_API_LEVEL) {
                shouldOfferSwitchingToNextInputMethod()
            } else {
                val inputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                val token: IBinder? = window?.window?.attributes?.token
                inputMethodManager.shouldOfferSwitchingToNextInputMethod(token)
            }

        recorderManager!!.setOnUpdateMicrophoneAmplitude { amplitude ->
            onUpdateMicrophoneAmplitude(amplitude)
        }

        return whisperKeyboard.setup(
            layoutInflater,
            shouldOfferImeSwitch,
            onStartRecording = { onStartRecording() },
            onCancelRecording = { onCancelRecording() },
            onStartTranscribing = { attachToEnd -> onStartTranscription(attachToEnd) },
            onCancelTranscribing = { onCancelTranscription() },
            onButtonBackspace = { onDeleteText() },
            onEnter = { onEnter() },
            onSpaceBar = { onSpaceBar() },
            onTab = { onTab() },
            onPunctuation = { char -> onPunctuation(char) },
            onSwitchIme = { onSwitchIme() },
            onOpenSettings = { onOpenSettings() },
            onStartEditMode = { onStartEditMode() },
            onStartEditRecording = { onStartEditRecording() },
            onStartEditTranscribing = { onStartEditTranscribing() },
            onCancelEdit = { onCancelEdit() },
            shouldShowRetry = { shouldShowRetry() }
        )
    }

    private fun onStartRecording() {
        if (!recorderManager!!.allPermissionsGranted(this)) {
            launchMainActivity()
            whisperKeyboard.reset()
            return
        }
        recorderManager!!.start(this, recordedAudioFilename, useOggFormat)
    }

    private fun onUpdateMicrophoneAmplitude(amplitude: Int) {
        whisperKeyboard.updateMicrophoneAmplitude(amplitude)
    }

    private fun onCancelRecording() {
        recorderManager!!.stop()
    }

    private fun onStartTranscription(attachToEnd: String) {
        recorderManager!!.stop()
        whisperTranscriber.startAsync(this,
            recordedAudioFilename,
            audioMediaType,
            attachToEnd,
            { text -> onTranscriptionResult(text) },
            { msg -> transcriptionExceptionCallback(msg) })
    }

    private fun onTranscriptionResult(text: String?) {
        if (text.isNullOrEmpty()) {
            whisperKeyboard.reset()
            return
        }
        // Apply dictionary post-processing
        CoroutineScope(Dispatchers.Main).launch {
            val processed = applyDictionary(text)
            transcriptionCallback(processed)
        }
    }

    private suspend fun applyDictionary(text: String): String {
        val db = AppDatabase.getDatabase(this)
        val entries = db.dictionaryEntryDao().getAllOnce()
        var result = text

        for (entry in entries) {
            when (entry.type) {
                DictionaryEntry.TYPE_REPLACE -> {
                    result = result.replace(entry.term, entry.replacement, ignoreCase = true)
                }
                DictionaryEntry.TYPE_KEEP -> {
                    // Keep entries ensure the term isn't altered — skip modification
                }
                DictionaryEntry.TYPE_PREFERRED -> {
                    // Prefer a specific spelling / casing - replace case-insensitively with exact term
                    result = result.replace(Regex("(?i)${Regex.escape(entry.term)}"), entry.term)
                }
            }
        }
        return result
    }

    private fun onCancelTranscription() {
        whisperTranscriber.stop()
    }

    private fun onDeleteText() {
        val inputConnection = currentInputConnection ?: return
        val selectedText = inputConnection.getSelectedText(0)
        if (TextUtils.isEmpty(selectedText)) {
            inputConnection.deleteSurroundingText(1, 0)
        } else {
            inputConnection.commitText("", 1)
        }
    }

    private fun onSwitchIme() {
        if (Build.VERSION.SDK_INT >= IME_SWITCH_OPTION_AVAILABILITY_API_LEVEL) {
            switchToPreviousInputMethod()
        } else {
            val inputMethodManager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            val token: IBinder? = window?.window?.attributes?.token
            inputMethodManager.switchToLastInputMethod(token)
        }
    }

    private fun onOpenSettings() {
        launchMainActivity()
    }

    private fun onEnter() {
        val inputConnection = currentInputConnection ?: return
        inputConnection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
    }

    private fun onSpaceBar() {
        val inputConnection = currentInputConnection ?: return
        inputConnection.commitText(" ", 1)
    }

    private fun onTab() {
        val inputConnection = currentInputConnection ?: return
        inputConnection.commitText("\t", 1)
    }

    private fun onPunctuation(char: String) {
        val inputConnection = currentInputConnection ?: return
        inputConnection.commitText(char, 1)
    }

    private fun onStartEditMode() {
        val inputConnection = currentInputConnection

        // Try to get selected text first
        val selectedText = inputConnection?.getSelectedText(0)?.toString()

        if (!selectedText.isNullOrEmpty()) {
            editTargetText = selectedText
            isEditingSelection = true
            whisperKeyboard.enterEditIdle(getString(R.string.edit_target_selection))
        } else if (lastCommittedLength > 0) {
            editTargetText = lastCommittedText
            isEditingSelection = false
            val preview = if (lastCommittedText.length > 20)
                lastCommittedText.take(20) + "…"
            else
                lastCommittedText
            whisperKeyboard.enterEditIdle(getString(R.string.edit_target_last_chunk, preview))
        } else {
            Toast.makeText(this, getString(R.string.edit_no_target), Toast.LENGTH_SHORT).show()
        }
    }

    private fun onStartEditRecording() {
        if (!recorderManager!!.allPermissionsGranted(this)) {
            launchMainActivity()
            whisperKeyboard.reset()
            return
        }
        recorderManager!!.start(this, recordedAudioFilename, useOggFormat)
    }

    private fun onStartEditTranscribing() {
        recorderManager!!.stop()
        // Use WhisperTranscriber to get command voice → then route to TextOps
        whisperTranscriber.startAsync(this,
            recordedAudioFilename,
            audioMediaType,
            "",
            { commandText -> editTranscriptionCallback(commandText) },
            { msg -> transcriptionExceptionCallback(msg) })
    }

    private fun onCancelEdit() {
        recorderManager!!.stop()
        whisperTranscriber.stop()
        editTranscriptionJob?.cancel()
        editTargetText = ""
        isEditingSelection = false
    }

    private fun shouldShowRetry(): Boolean {
        return File(recordedAudioFilename).exists()
    }

    private fun launchMainActivity() {
        val dialogIntent = Intent(this, MainActivity::class.java)
        dialogIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(dialogIntent)
    }

    override fun onWindowShown() {
        super.onWindowShown()
        whisperTranscriber.stop()
        whisperKeyboard.reset()
        recorderManager!!.stop()

        CoroutineScope(Dispatchers.Main).launch {
            updateAudioFormat()
            if (!isFirstTime) return@launch
            isFirstTime = false
            val isAutoStartRecording = dataStore.data.map { preferences: Preferences ->
                preferences[AUTO_RECORDING_START] ?: true
            }.first()
            if (isAutoStartRecording) {
                whisperKeyboard.tryStartRecording()
            }
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        whisperTranscriber.stop()
        whisperKeyboard.reset()
        recorderManager!!.stop()
        editTranscriptionJob?.cancel()
    }

    override fun onDestroy() {
        super.onDestroy()
        whisperTranscriber.stop()
        whisperKeyboard.reset()
        recorderManager!!.stop()
        editTranscriptionJob?.cancel()
    }
}
