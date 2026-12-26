package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

enum class AudioOutputMode(val label: String) {
    LOCAL_PREVIEW("Local Preview"),
    GAME_VOICE_CHAT("Game Voice Chat")
}

enum class TransmissionState(val label: String) {
    IDLE("Idle"),
    ACTIVE("Transmitting"),
    UNAVAILABLE("Unavailable"),
    PAUSED_FOR_CALL("Paused (Call)")
}

data class AudioRoutingReport(
    val mode: AudioOutputMode = AudioOutputMode.LOCAL_PREVIEW,
    val canTransmitToVoiceChat: Boolean = false,
    val isInCallOrRing: Boolean = false,
    val isVoipActive: Boolean = false,
    val hasExternalUsbAudio: Boolean = false,
    val hasWiredHeadset: Boolean = false,
    val hasBluetoothAudio: Boolean = false,
    val detectedInputs: List<String> = emptyList(),
    val detectedOutputs: List<String> = emptyList(),
    val audioModeLabel: String = "Normal",
    val shortStatus: String = "Local speaker/headset preview",
    val compatibilityDetail: String = "Android isolates third-party app audio from other apps' microphone streams. Root detection alone does not enable microphone injection."
)

/**
 * Inspects real Android audio routing capabilities via documented AudioManager APIs.
 *
 * Important:
 * - Never treats root/Magisk/KernelSU/APatch/Shizuku presence as proof of mic injection.
 * - Never uses hidden microphone interception, game-process patching, or anti-cheat bypasses.
 * - Honestly reports when direct third-party audio injection into game voice chat is unsupported.
 */
object AudioRoutingManager {

    fun inspect(
        context: Context,
        selectedMode: AudioOutputMode = AudioOutputMode.LOCAL_PREVIEW
    ): AudioRoutingReport {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioRoutingReport(
                mode = selectedMode,
                shortStatus = "Audio service unavailable"
            )

        val audioMode = runCatching { am.mode }.getOrDefault(AudioManager.MODE_NORMAL)
        val isInCallOrRing = audioMode == AudioManager.MODE_IN_CALL ||
            audioMode == AudioManager.MODE_RINGTONE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && audioMode == AudioManager.MODE_CALL_SCREENING)
        val isVoipActive = audioMode == AudioManager.MODE_IN_COMMUNICATION

        val audioModeLabel = when (audioMode) {
            AudioManager.MODE_IN_CALL -> "In Phone Call"
            AudioManager.MODE_RINGTONE -> "Incoming Ring"
            AudioManager.MODE_IN_COMMUNICATION -> "VoIP / Voice Chat"
            else -> "Normal"
        }

        val inputDevices = runCatching {
            am.getDevices(AudioManager.GET_DEVICES_INPUTS).toList()
        }.getOrDefault(emptyList())

        val outputDevices = runCatching {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        }.getOrDefault(emptyList())

        val hasExternalUsbAudio = inputDevices.any {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        } && outputDevices.any {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }

        val hasWiredHeadset = inputDevices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        val hasBluetoothAudio = inputDevices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }

        val inputLabels = inputDevices.map { describeDevice(it) }.distinct()
        val outputLabels = outputDevices.map { describeDevice(it) }.distinct()

        // Standard Android does NOT expose a public API allowing a normal app to inject
        // MediaPlayer audio directly into another app's microphone stream while muting
        // the local speaker. Root binaries alone do not create a virtual mic sink either.
        // We strictly return false unless a verified platform-supported voice-chat routing
        // sink is exposed by the OS.
        val canTransmit = false

        val shortStatus = when {
            isInCallOrRing -> "Blocked during active phone call"
            selectedMode == AudioOutputMode.GAME_VOICE_CHAT && hasExternalUsbAudio ->
                "USB audio detected • Hardware loopback required"
            selectedMode == AudioOutputMode.GAME_VOICE_CHAT ->
                "Direct game mic routing unsupported on this device"
            hasWiredHeadset -> "Local Preview • Wired headset"
            hasBluetoothAudio -> "Local Preview • Bluetooth audio"
            else -> "Local Preview • Device speaker"
        }

        val detail = buildString {
            append(
                "Android restricts third-party apps from injecting audio directly into another " +
                    "app's voice chat microphone stream while muting the phone speaker. " +
                    "Root detection (Magisk/KernelSU/APatch) alone does not provide microphone injection."
            )
            if (hasExternalUsbAudio) {
                append(
                    "\n\nUSB audio device detected: To send audio into another app without playing " +
                        "through your speaker, route playback through a physical USB audio mixer or " +
                        "hardware loopback interface."
                )
            } else {
                append(
                    "\n\nMojib Voice keeps Local Preview separate from Game Voice Chat and blocks " +
                        "speaker playback while Game Voice Chat mode is selected so audio will not " +
                        "accidentally play aloud pretending to be transmitted."
                )
            }
            if (isVoipActive) {
                append("\n\nActive VoIP / communication audio mode detected.")
            }
            append("\n\nPrivacy note: Microphone capture permission (RECORD_AUDIO) is intentionally not requested.")
        }

        return AudioRoutingReport(
            mode = selectedMode,
            canTransmitToVoiceChat = canTransmit,
            isInCallOrRing = isInCallOrRing,
            isVoipActive = isVoipActive,
            hasExternalUsbAudio = hasExternalUsbAudio,
            hasWiredHeadset = hasWiredHeadset,
            hasBluetoothAudio = hasBluetoothAudio,
            detectedInputs = inputLabels,
            detectedOutputs = outputLabels,
            audioModeLabel = audioModeLabel,
            shortStatus = shortStatus,
            compatibilityDetail = detail
        )
    }

    private fun describeDevice(info: AudioDeviceInfo): String {
        val typeName = when (info.type) {
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio Device"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset"
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory"
            AudioDeviceInfo.TYPE_AUX_LINE -> "AUX Line"
            AudioDeviceInfo.TYPE_LINE_ANALOG -> "Analog Line"
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Digital Line"
            AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info.type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                    "LE Audio Headset"
                } else {
                    "Audio Device #${info.type}"
                }
            }
        }
        val product = info.productName?.toString()?.trim().orEmpty()
        return if (product.isNotEmpty() && !product.equals(android.os.Build.MODEL, ignoreCase = true)) {
            "$typeName ($product)"
        } else {
            typeName
        }
    }
}
