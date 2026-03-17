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

package com.example.whispertoinput.keyboard

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.math.MathUtils
import com.example.whispertoinput.R
import kotlin.math.log10
import kotlin.math.pow

private const val AMPLITUDE_CLAMP_MIN: Int = 10
private const val AMPLITUDE_CLAMP_MAX: Int = 25000
private const val LOG_10_10: Float = 1.0F
private const val LOG_10_25000: Float = 4.398F
private const val AMPLITUDE_ANIMATION_DURATION: Long = 500
private val amplitudePowers: Array<Float> = arrayOf(0.5f, 1.0f, 2f, 3f)

private val PUNCTUATION_CHARS = listOf(".", ",", "?", "!", ";", ":", "\"", "'", "(", ")", "[", "]", "-", "_", "/", "@", "#", "&", "%")

class WhisperKeyboard {
    enum class KeyboardStatus {
        Idle,           // Ready to start recording
        Recording,      // Currently recording dictation
        Transcribing,   // Waiting for STT transcription
        EditIdle,       // Edit mode: waiting to record command
        EditRecording,  // Edit mode: recording command
        EditTranscribing // Edit mode: calling TextOps API
    }

    // Keyboard event listeners
    private var onStartRecording: () -> Unit = { }
    private var onCancelRecording: () -> Unit = { }
    private var onStartTranscribing: (attachToEnd: String) -> Unit = { }
    private var onCancelTranscribing: () -> Unit = { }
    private var onButtonBackspace: () -> Unit = { }
    private var onSwitchIme: () -> Unit = { }
    private var onOpenSettings: () -> Unit = { }
    private var onEnter: () -> Unit = { }
    private var onSpaceBar: () -> Unit = { }
    private var onTab: () -> Unit = { }
    private var onPunctuation: (String) -> Unit = { }
    private var onStartEditMode: () -> Unit = { }
    private var onStartEditRecording: () -> Unit = { }
    private var onStartEditTranscribing: () -> Unit = { }
    private var onCancelEdit: () -> Unit = { }
    private var shouldShowRetry: () -> Boolean = { false }

    var keyboardStatus: KeyboardStatus = KeyboardStatus.Idle
        private set

    // Edit mode target description
    private var editTargetLabel: String = ""

    // Views
    private var keyboardView: ConstraintLayout? = null
    private var buttonMic: ImageButton? = null
    private var buttonEnter: ImageButton? = null
    private var buttonCancel: ImageButton? = null
    private var buttonRetry: ImageButton? = null
    private var labelStatus: TextView? = null
    private var buttonSpaceBar: ImageButton? = null
    private var buttonTab: Button? = null
    private var buttonEdit: ImageButton? = null
    private var waitingIcon: ProgressBar? = null
    private var buttonBackspace: BackspaceButton? = null
    private var buttonPreviousIme: ImageButton? = null
    private var buttonSettings: ImageButton? = null
    private var micRippleContainer: ConstraintLayout? = null
    private var micRipples: Array<ImageView> = emptyArray()
    private var punctuationRow: LinearLayout? = null

    fun setup(
        layoutInflater: LayoutInflater,
        shouldOfferImeSwitch: Boolean,
        onStartRecording: () -> Unit,
        onCancelRecording: () -> Unit,
        onStartTranscribing: (attachToEnd: String) -> Unit,
        onCancelTranscribing: () -> Unit,
        onButtonBackspace: () -> Unit,
        onEnter: () -> Unit,
        onSpaceBar: () -> Unit,
        onTab: () -> Unit,
        onPunctuation: (String) -> Unit,
        onSwitchIme: () -> Unit,
        onOpenSettings: () -> Unit,
        onStartEditMode: () -> Unit,
        onStartEditRecording: () -> Unit,
        onStartEditTranscribing: () -> Unit,
        onCancelEdit: () -> Unit,
        shouldShowRetry: () -> Boolean,
    ): View {
        keyboardView = layoutInflater.inflate(R.layout.keyboard_view, null) as ConstraintLayout
        buttonMic = keyboardView!!.findViewById(R.id.btn_mic)
        buttonEnter = keyboardView!!.findViewById(R.id.btn_enter)
        buttonCancel = keyboardView!!.findViewById(R.id.btn_cancel)
        buttonRetry = keyboardView!!.findViewById(R.id.btn_retry)
        labelStatus = keyboardView!!.findViewById(R.id.label_status)
        buttonSpaceBar = keyboardView!!.findViewById(R.id.btn_space_bar)
        buttonTab = keyboardView!!.findViewById(R.id.btn_tab)
        buttonEdit = keyboardView!!.findViewById(R.id.btn_edit)
        waitingIcon = keyboardView!!.findViewById(R.id.pb_waiting_icon)
        buttonBackspace = keyboardView!!.findViewById(R.id.btn_backspace)
        buttonPreviousIme = keyboardView!!.findViewById(R.id.btn_previous_ime)
        buttonSettings = keyboardView!!.findViewById(R.id.btn_settings)
        micRippleContainer = keyboardView!!.findViewById(R.id.mic_ripples)
        punctuationRow = keyboardView!!.findViewById(R.id.punctuation_row)
        micRipples = arrayOf(
            keyboardView!!.findViewById(R.id.mic_ripple_0),
            keyboardView!!.findViewById(R.id.mic_ripple_1),
            keyboardView!!.findViewById(R.id.mic_ripple_2),
            keyboardView!!.findViewById(R.id.mic_ripple_3)
        )

        if (!shouldOfferImeSwitch) {
            buttonPreviousIme!!.visibility = View.GONE
        }

        // Populate punctuation row
        populatePunctuationRow(layoutInflater.context)

        // Set listeners
        buttonMic!!.setOnClickListener { onButtonMicClick() }
        buttonEnter!!.setOnClickListener { onButtonEnterClick() }
        buttonCancel!!.setOnClickListener { onButtonCancelClick() }
        buttonRetry!!.setOnClickListener { onButtonRetryClick() }
        buttonSettings!!.setOnClickListener { onButtonSettingsClick() }
        buttonBackspace!!.setBackspaceCallback { onButtonBackspaceClick() }
        buttonSpaceBar!!.setOnClickListener { onButtonSpaceBarClick() }
        buttonTab!!.setOnClickListener { onButtonTabClick() }
        buttonEdit!!.setOnClickListener { onButtonEditClick() }

        if (shouldOfferImeSwitch) {
            buttonPreviousIme!!.setOnClickListener { onButtonPreviousImeClick() }
        }

        this.onStartRecording = onStartRecording
        this.onCancelRecording = onCancelRecording
        this.onStartTranscribing = onStartTranscribing
        this.onCancelTranscribing = onCancelTranscribing
        this.onButtonBackspace = onButtonBackspace
        this.onSwitchIme = onSwitchIme
        this.onOpenSettings = onOpenSettings
        this.onEnter = onEnter
        this.onSpaceBar = onSpaceBar
        this.onTab = onTab
        this.onPunctuation = onPunctuation
        this.onStartEditMode = onStartEditMode
        this.onStartEditRecording = onStartEditRecording
        this.onStartEditTranscribing = onStartEditTranscribing
        this.onCancelEdit = onCancelEdit
        this.shouldShowRetry = shouldShowRetry

        reset()
        return keyboardView!!
    }

    private fun populatePunctuationRow(context: Context) {
        val row = punctuationRow ?: return
        row.removeAllViews()
        for (char in PUNCTUATION_CHARS) {
            val btn = Button(context).apply {
                text = char
                textSize = 16f
                setTextColor(0xCCFFFFFF.toInt())
                setPadding(16, 0, 16, 0)
                minWidth = 0
                minimumWidth = 0
                background = null
                setOnClickListener { onPunctuation(char) }
            }
            row.addView(btn)
        }
    }

    fun reset() {
        editTargetLabel = ""
        setKeyboardStatus(KeyboardStatus.Idle)
    }

    fun setEditTargetLabel(label: String) {
        editTargetLabel = label
    }

    fun enterEditIdle(targetLabel: String) {
        editTargetLabel = targetLabel
        setKeyboardStatus(KeyboardStatus.EditIdle)
    }

    fun updateMicrophoneAmplitude(amplitude: Int) {
        if (keyboardStatus != KeyboardStatus.Recording && keyboardStatus != KeyboardStatus.EditRecording) return

        val clampedAmplitude = MathUtils.clamp(amplitude, AMPLITUDE_CLAMP_MIN, AMPLITUDE_CLAMP_MAX)
        val normalizedPower = (log10(clampedAmplitude * 1f) - LOG_10_10) / (LOG_10_25000 - LOG_10_10)

        for (micRippleIdx in micRipples.indices) {
            micRipples[micRippleIdx].clearAnimation()
            micRipples[micRippleIdx].alpha = normalizedPower.pow(amplitudePowers[micRippleIdx])
            micRipples[micRippleIdx].animate().alpha(0f).setDuration(AMPLITUDE_ANIMATION_DURATION).start()
        }
    }

    fun tryStartRecording() {
        if (keyboardStatus == KeyboardStatus.Idle) {
            setKeyboardStatus(KeyboardStatus.Recording)
            onStartRecording()
        }
    }

    fun tryCancelRecording() {
        if (keyboardStatus == KeyboardStatus.Recording) {
            setKeyboardStatus(KeyboardStatus.Idle)
            onCancelRecording()
        }
    }

    fun tryStartTranscribing(attachToEnd: String) {
        if (keyboardStatus == KeyboardStatus.Recording) {
            setKeyboardStatus(KeyboardStatus.Transcribing)
            onStartTranscribing(attachToEnd)
        }
    }

    private fun onButtonTabClick() {
        onTab()
    }

    private fun onButtonSpaceBarClick() {
        when (keyboardStatus) {
            KeyboardStatus.Recording -> {
                setKeyboardStatus(KeyboardStatus.Transcribing)
                onStartTranscribing(" ")
            }
            KeyboardStatus.EditRecording -> {
                setKeyboardStatus(KeyboardStatus.EditTranscribing)
                onStartEditTranscribing()
            }
            else -> onSpaceBar()
        }
    }

    private fun onButtonBackspaceClick() {
        this.onButtonBackspace()
    }

    private fun onButtonPreviousImeClick() {
        this.onSwitchIme()
    }

    private fun onButtonSettingsClick() {
        this.onOpenSettings()
    }

    private fun onButtonEditClick() {
        when (keyboardStatus) {
            KeyboardStatus.Idle -> {
                // Enter edit mode: service will determine target
                onStartEditMode()
            }
            KeyboardStatus.EditIdle -> {
                // Start recording command
                setKeyboardStatus(KeyboardStatus.EditRecording)
                onStartEditRecording()
            }
            KeyboardStatus.EditRecording -> {
                // Finish command recording, send to TextOps
                setKeyboardStatus(KeyboardStatus.EditTranscribing)
                onStartEditTranscribing()
            }
            KeyboardStatus.EditTranscribing -> {
                // Cancel
                setKeyboardStatus(KeyboardStatus.Idle)
                onCancelEdit()
            }
            else -> { /* no-op in dictation states */ }
        }
    }

    private fun onButtonMicClick() {
        when (keyboardStatus) {
            KeyboardStatus.Idle -> {
                setKeyboardStatus(KeyboardStatus.Recording)
                onStartRecording()
            }
            KeyboardStatus.Recording -> {
                setKeyboardStatus(KeyboardStatus.Transcribing)
                onStartTranscribing("")
            }
            KeyboardStatus.EditIdle -> {
                // Mic in edit mode → start recording command
                setKeyboardStatus(KeyboardStatus.EditRecording)
                onStartEditRecording()
            }
            KeyboardStatus.EditRecording -> {
                // Stop command recording → send to TextOps
                setKeyboardStatus(KeyboardStatus.EditTranscribing)
                onStartEditTranscribing()
            }
            KeyboardStatus.Transcribing, KeyboardStatus.EditTranscribing -> {
                return // avoid double-tap
            }
        }
    }

    private fun onButtonEnterClick() {
        when (keyboardStatus) {
            KeyboardStatus.Recording -> {
                setKeyboardStatus(KeyboardStatus.Transcribing)
                onStartTranscribing("\r\n")
            }
            KeyboardStatus.EditRecording -> {
                setKeyboardStatus(KeyboardStatus.EditTranscribing)
                onStartEditTranscribing()
            }
            else -> onEnter()
        }
    }

    private fun onButtonCancelClick() {
        when (keyboardStatus) {
            KeyboardStatus.Recording -> {
                setKeyboardStatus(KeyboardStatus.Idle)
                onCancelRecording()
            }
            KeyboardStatus.Transcribing -> {
                setKeyboardStatus(KeyboardStatus.Idle)
                onCancelTranscribing()
            }
            KeyboardStatus.EditIdle, KeyboardStatus.EditRecording, KeyboardStatus.EditTranscribing -> {
                setKeyboardStatus(KeyboardStatus.Idle)
                onCancelEdit()
            }
            else -> {}
        }
    }

    private fun onButtonRetryClick() {
        if (keyboardStatus == KeyboardStatus.Idle) {
            setKeyboardStatus(KeyboardStatus.Transcribing)
            onStartTranscribing("")
        }
    }

    private fun setKeyboardStatus(newStatus: KeyboardStatus) {
        when (newStatus) {
            KeyboardStatus.Idle -> {
                labelStatus!!.setText(R.string.whisper_to_input)
                buttonMic!!.setImageResource(R.drawable.mic_idle)
                waitingIcon!!.visibility = View.INVISIBLE
                buttonCancel!!.visibility = View.INVISIBLE
                buttonRetry!!.visibility = if (shouldShowRetry()) View.VISIBLE else View.INVISIBLE
                micRippleContainer!!.visibility = View.GONE
                buttonEdit!!.alpha = 1.0f
                keyboardView!!.keepScreenOn = false
            }
            KeyboardStatus.Recording -> {
                labelStatus!!.setText(R.string.recording)
                buttonMic!!.setImageResource(R.drawable.mic_pressed)
                waitingIcon!!.visibility = View.INVISIBLE
                buttonCancel!!.visibility = View.VISIBLE
                buttonRetry!!.visibility = View.INVISIBLE
                micRippleContainer!!.visibility = View.VISIBLE
                buttonEdit!!.alpha = 0.3f
                keyboardView!!.keepScreenOn = true
            }
            KeyboardStatus.Transcribing -> {
                labelStatus!!.setText(R.string.transcribing)
                buttonMic!!.setImageResource(R.drawable.mic_transcribing)
                waitingIcon!!.visibility = View.VISIBLE
                buttonCancel!!.visibility = View.VISIBLE
                buttonRetry!!.visibility = View.INVISIBLE
                micRippleContainer!!.visibility = View.GONE
                buttonEdit!!.alpha = 0.3f
                keyboardView!!.keepScreenOn = true
            }
            KeyboardStatus.EditIdle -> {
                val label = if (editTargetLabel.isNotEmpty())
                    "✏ $editTargetLabel"
                else
                    keyboardView!!.context.getString(R.string.edit_mode_idle)
                labelStatus!!.text = label
                buttonMic!!.setImageResource(R.drawable.mic_idle)
                waitingIcon!!.visibility = View.INVISIBLE
                buttonCancel!!.visibility = View.VISIBLE
                buttonRetry!!.visibility = View.INVISIBLE
                micRippleContainer!!.visibility = View.GONE
                buttonEdit!!.alpha = 1.0f
                keyboardView!!.keepScreenOn = false
            }
            KeyboardStatus.EditRecording -> {
                labelStatus!!.setText(R.string.edit_mode_recording)
                buttonMic!!.setImageResource(R.drawable.mic_pressed)
                waitingIcon!!.visibility = View.INVISIBLE
                buttonCancel!!.visibility = View.VISIBLE
                buttonRetry!!.visibility = View.INVISIBLE
                micRippleContainer!!.visibility = View.VISIBLE
                buttonEdit!!.alpha = 1.0f
                keyboardView!!.keepScreenOn = true
            }
            KeyboardStatus.EditTranscribing -> {
                labelStatus!!.setText(R.string.edit_mode_processing)
                buttonMic!!.setImageResource(R.drawable.mic_transcribing)
                waitingIcon!!.visibility = View.VISIBLE
                buttonCancel!!.visibility = View.VISIBLE
                buttonRetry!!.visibility = View.INVISIBLE
                micRippleContainer!!.visibility = View.GONE
                buttonEdit!!.alpha = 0.3f
                keyboardView!!.keepScreenOn = true
            }
        }
        keyboardStatus = newStatus
    }
}
