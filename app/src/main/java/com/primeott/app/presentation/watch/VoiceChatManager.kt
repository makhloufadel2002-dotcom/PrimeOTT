package com.primeott.app.presentation.watch

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * VoiceChatManager - محرك صوتي فائق السرعة مع توجيه ذكي لسماعات البلوتوث والسماعات السلكية:
 * - أثناء كتم المايك (الوضع الافتراضي): يبقي النظام على MODE_NORMAL + USAGE_MEDIA حتى يبقى صوت الفيلم
 *   والدردشة الصوتية داخل سماعات البلوتوث (A2DP Stereo Hi-Fi) دون تحويله أبداً لسماعة الهاتف.
 * - عند فتح المايك للتحدث: يفعّل MODE_IN_COMMUNICATION + AudioRecord (AEC/NS/AGC) ويختار تلقائياً
 *   سماعة البلوتوث (BLE / SCO عبر setCommunicationDevice على Android 12+ أو startBluetoothSco على الأقدم)
 *   أو السماعة السلكية، ولا يفعّل مكبر صوت الهاتف إلا عند عدم وجود أي سماعة متصلة.
 * - يراقب توصيل/فصل البلوتوث لحظياً عبر AudioDeviceCallback ويعيد التوجيه تلقائياً، ويعيد MODE_NORMAL عند المغادرة.
 */
class VoiceChatManager(
    private val context: Context,
    private val roomId: String,
    private val userId: String,
    private val userName: String = "Viewer",
    private val isWebSocketActive: () -> Boolean = { false },
    private val onLocalSpeakingChanged: ((Boolean, Int) -> Unit)? = null
) {
    private val sampleRate = 8000
    private val frameSamples = 320 // 40ms @ 8kHz -> 640 bytes PCM16 -> 320 bytes u-law
    private val isRunning = AtomicBoolean(false)
    private val isMicMuted = AtomicBoolean(true)
    private val isHostForceMuted = AtomicBoolean(false)
    private val isSpeakerMuted = AtomicBoolean(false)

    private val locallyMutedParticipants = ConcurrentHashMap.newKeySet<String>()
    private val incomingPlayQueue = ArrayBlockingQueue<ByteArray>(16)

    private val audioLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var audioManager: AudioManager? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null

    @Volatile
    private var audioRecord: AudioRecord? = null

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var isAudioTrackInVoiceMode: Boolean = false

    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var gainControl: AutomaticGainControl? = null

    private var recordThread: Thread? = null
    private var playThread: Thread? = null

    /** يُرسل مقطع u-law الثنائي مباشرة عبر WebSocket */
    var onOutgoingUlawFrame: ((ByteArray) -> Boolean)? = null

    fun startVoiceChat() {
        if (isRunning.getAndSet(true)) return

        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            audioManager = am

            registerAudioDeviceListener(am)

            synchronized(audioLock) {
                val micActive = !isMuted()
                applySmartAudioRouteLocked(micActive)
                rebuildAudioTrackLocked(forVoiceComm = micActive)
                if (micActive) {
                    startMicrophoneCaptureLocked()
                }
            }

            // خيط التشغيل منخفض التأخير: يفك ضغط u-law ويكتب مباشرة إلى AudioTrack
            playThread = Thread {
                while (isRunning.get()) {
                    try {
                        val ulaw = incomingPlayQueue.take()
                        if (!isSpeakerMuted.get()) {
                            val pcm = decodeUlaw(ulaw)
                            val track = audioTrack
                            if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                                track.write(pcm, 0, pcm.size)
                            }
                        }
                    } catch (_: InterruptedException) {
                        break
                    } catch (_: Exception) {
                    }
                }
            }.apply {
                isDaemon = true
                priority = Thread.MAX_PRIORITY
                name = "ReyzoVoicePlay"
                start()
            }
        } catch (_: Exception) {
            isRunning.set(false)
        }
    }

    private fun registerAudioDeviceListener(am: AudioManager?) {
        if (am == null || audioDeviceCallback != null) return
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                if (!isRunning.get()) return
                if (addedDevices.isNullOrEmpty()) return
                if (addedDevices.any { isRelevantAudioRouteDevice(it.type) }) {
                    synchronized(audioLock) {
                        if (isRunning.get()) {
                            applySmartAudioRouteLocked(micActive = !isMuted())
                        }
                    }
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                if (!isRunning.get()) return
                if (removedDevices.isNullOrEmpty()) return
                if (removedDevices.any { isRelevantAudioRouteDevice(it.type) }) {
                    synchronized(audioLock) {
                        if (isRunning.get()) {
                            applySmartAudioRouteLocked(micActive = !isMuted())
                        }
                    }
                }
            }
        }
        audioDeviceCallback = cb
        runCatching { am.registerAudioDeviceCallback(cb, mainHandler) }
    }

    private fun unregisterAudioDeviceListener() {
        val am = audioManager
        val cb = audioDeviceCallback
        audioDeviceCallback = null
        if (am != null && cb != null) {
            runCatching { am.unregisterAudioDeviceCallback(cb) }
        }
    }

    private fun isRelevantAudioRouteDevice(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
        ) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && type == AudioDeviceInfo.TYPE_USB_HEADSET) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && type == AudioDeviceInfo.TYPE_HEARING_AID) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) return true
        return false
    }

    private fun isBluetoothOutputConnected(am: AudioManager): Boolean {
        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull() ?: return false
        return outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET || dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }
    }

    private fun isWiredOutputConnected(am: AudioManager): Boolean {
        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull() ?: return false
        return outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && dev.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && dev.type == AudioDeviceInfo.TYPE_HEARING_AID)
        }
    }

    @Suppress("DEPRECATION")
    private fun applySmartAudioRouteLocked(micActive: Boolean) {
        val am = audioManager ?: return
        runCatching {
            if (!micActive) {
                // Listening mode (default when entering room): keep normal A2DP/media routing untouched!
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { am.clearCommunicationDevice() }
                } else {
                    if (am.isBluetoothScoOn) {
                        am.isBluetoothScoOn = false
                    }
                    runCatching { am.stopBluetoothSco() }
                }
                if (am.isSpeakerphoneOn) {
                    am.isSpeakerphoneOn = false
                }
                if (am.mode != AudioManager.MODE_NORMAL) {
                    am.mode = AudioManager.MODE_NORMAL
                }
                return
            }

            // Speaking mode: enable voice communication with Echo Cancellation & smart headset routing
            if (am.mode != AudioManager.MODE_IN_COMMUNICATION) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val available = runCatching { am.availableCommunicationDevices }.getOrNull().orEmpty()
                val preferred = available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }
                    ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                    ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
                    ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
                    ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES }
                    ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_HEARING_AID }
                    ?: if (!isBluetoothOutputConnected(am) && !isWiredOutputConnected(am)) {
                        available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    } else null

                if (preferred != null) {
                    runCatching { am.setCommunicationDevice(preferred) }
                } else if (isBluetoothOutputConnected(am) || isWiredOutputConnected(am)) {
                    // External headset connected (e.g., A2DP-only headphones): never force phone speaker!
                    runCatching { am.clearCommunicationDevice() }
                    am.isSpeakerphoneOn = false
                } else {
                    am.isSpeakerphoneOn = true
                }
            } else {
                when {
                    isBluetoothOutputConnected(am) -> {
                        am.isSpeakerphoneOn = false
                        am.isBluetoothScoOn = true
                        runCatching { am.startBluetoothSco() }
                    }
                    isWiredOutputConnected(am) -> {
                        am.isBluetoothScoOn = false
                        runCatching { am.stopBluetoothSco() }
                        am.isSpeakerphoneOn = false
                    }
                    else -> {
                        am.isBluetoothScoOn = false
                        runCatching { am.stopBluetoothSco() }
                        am.isSpeakerphoneOn = true
                    }
                }
            }
        }
    }

    private fun rebuildAudioTrackLocked(forVoiceComm: Boolean) {
        if (audioTrack != null && isAudioTrackInVoiceMode == forVoiceComm && audioTrack?.state == AudioTrack.STATE_INITIALIZED) {
            return
        }
        val oldTrack = audioTrack
        audioTrack = null
        runCatching {
            oldTrack?.stop()
            oldTrack?.release()
        }

        val minPlayBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(frameSamples * 4)

        val usage = if (forVoiceComm) {
            AudioAttributes.USAGE_VOICE_COMMUNICATION
        } else {
            AudioAttributes.USAGE_MEDIA
        }

        val trackBuilder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minPlayBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        val newTrack = runCatching { trackBuilder.build() }.getOrNull()
        if (newTrack != null && newTrack.state == AudioTrack.STATE_INITIALIZED) {
            runCatching { newTrack.play() }
            audioTrack = newTrack
            isAudioTrackInVoiceMode = forVoiceComm
        } else {
            runCatching { newTrack?.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicrophoneCaptureLocked() {
        if (audioRecord != null && recordThread?.isAlive == true) return
        stopMicrophoneCaptureLocked()

        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(frameSamples * 4)

        val sourcesToTry = intArrayOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.DEFAULT
        )
        var createdRecord: AudioRecord? = null
        for (src in sourcesToTry) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf * 2
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                createdRecord = candidate
                break
            } else {
                runCatching { candidate?.release() }
            }
        }
        if (createdRecord == null) return
        audioRecord = createdRecord

        val sessionId = createdRecord.audioSessionId
        if (sessionId != 0) {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = runCatching { AcousticEchoCanceler.create(sessionId)?.apply { enabled = true } }.getOrNull()
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = runCatching { NoiseSuppressor.create(sessionId)?.apply { enabled = true } }.getOrNull()
            }
            if (AutomaticGainControl.isAvailable()) {
                gainControl = runCatching { AutomaticGainControl.create(sessionId)?.apply { enabled = true } }.getOrNull()
            }
        }

        runCatching { createdRecord.startRecording() }

        // خيط التسجيل: يقرأ 40ms، يضغط u-law، ويرسل عبر WebSocket بدون أي حجز
        val recRef = createdRecord
        recordThread = Thread {
            val pcmShorts = ShortArray(frameSamples)
            var hangoverFrames = 0
            var lastSpeaking = false

            while (isRunning.get() && !isMicMuted.get() && !isHostForceMuted.get() && audioRecord === recRef) {
                try {
                    val read = recRef.read(pcmShorts, 0, frameSamples)
                    if (read > 0) {
                        val rms = calculateRms(pcmShorts, read)
                        if (rms > 240) {
                            hangoverFrames = 7 // ~280ms hangover حتى لا تتقطع نهاية الكلمات
                        } else if (hangoverFrames > 0) {
                            hangoverFrames--
                        }
                        val speaking = hangoverFrames > 0
                        if (speaking != lastSpeaking) {
                            lastSpeaking = speaking
                            onLocalSpeakingChanged?.invoke(speaking, rms)
                        }
                        if (speaking) {
                            val ulaw = encodeUlaw(pcmShorts, read)
                            onOutgoingUlawFrame?.invoke(ulaw)
                        }
                    } else if (read < 0) {
                        break
                    }
                } catch (_: InterruptedException) {
                    break
                } catch (_: Exception) {
                }
            }
            if (lastSpeaking) {
                onLocalSpeakingChanged?.invoke(false, 0)
            }
        }.apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY
            name = "ReyzoVoiceRec"
            start()
        }
    }

    private fun stopMicrophoneCaptureLocked() {
        val t = recordThread
        recordThread = null
        runCatching { t?.interrupt() }
        runCatching { echoCanceler?.release() }
        runCatching { noiseSuppressor?.release() }
        runCatching { gainControl?.release() }
        echoCanceler = null
        noiseSuppressor = null
        gainControl = null
        val rec = audioRecord
        audioRecord = null
        runCatching {
            rec?.stop()
            rec?.release()
        }
    }

    /** استقبال فوري لمقطع u-law من WebSocket بدون أي تأخير (يدير الطابور تلقائياً لمنع تراكم التأخير) */
    fun playIncomingUlawVoice(senderId: String, ulawBytes: ByteArray) {
        if (!isRunning.get() || isSpeakerMuted.get() || senderId == userId) return
        if (locallyMutedParticipants.contains(senderId)) return
        if (!incomingPlayQueue.offer(ulawBytes)) {
            incomingPlayQueue.poll() // حذف أقدم 40ms فقط للحفاظ على تزامن لحظي 0-lag
            incomingPlayQueue.offer(ulawBytes)
        }
    }

    private fun calculateRms(samples: ShortArray, len: Int): Int {
        var sum = 0.0
        for (i in 0 until len) {
            val s = samples[i].toDouble()
            sum += s * s
        }
        return if (len > 0) sqrt(sum / len).toInt() else 0
    }

    // G.711 u-law encoder (16-bit PCM -> 8-bit u-law)
    private fun encodeUlaw(pcm: ShortArray, len: Int): ByteArray {
        val out = ByteArray(len)
        for (i in 0 until len) {
            var sample = pcm[i].toInt()
            val sign = (sample shr 8) and 0x80
            if (sign != 0) sample = -sample
            if (sample > 32635) sample = 32635
            sample += 0x84
            var exp = 7
            var expMask = 0x4000
            while ((sample and expMask) == 0 && exp > 0) {
                exp--
                expMask = expMask shr 1
            }
            val mantissa = (sample shr (exp + 3)) and 0x0F
            out[i] = (sign or (exp shl 4) or mantissa).inv().toByte()
        }
        return out
    }

    // G.711 u-law decoder (8-bit u-law -> 16-bit PCM)
    private fun decodeUlaw(ulaw: ByteArray): ShortArray {
        val out = ShortArray(ulaw.size)
        for (i in ulaw.indices) {
            val u = ulaw[i].toInt().inv() and 0xFF
            val sign = u and 0x80
            val exp = (u shr 4) and 0x07
            val mantissa = u and 0x0F
            var sample = ((mantissa shl 3) + 0x84) shl exp
            sample -= 0x84
            out[i] = (if (sign != 0) -sample else sample).toShort()
        }
        return out
    }

    fun setMuted(muted: Boolean) {
        if (isHostForceMuted.get() && !muted) return
        val prevMuted = isMicMuted.getAndSet(muted)
        if (muted) onLocalSpeakingChanged?.invoke(false, 0)
        if (!isRunning.get() || prevMuted == muted) return

        synchronized(audioLock) {
            if (!isRunning.get()) return
            if (muted) {
                stopMicrophoneCaptureLocked()
                applySmartAudioRouteLocked(micActive = false)
                rebuildAudioTrackLocked(forVoiceComm = false)
            } else {
                applySmartAudioRouteLocked(micActive = true)
                rebuildAudioTrackLocked(forVoiceComm = true)
                startMicrophoneCaptureLocked()
            }
        }
    }

    fun setHostForceMuted(forceMuted: Boolean) {
        isHostForceMuted.set(forceMuted)
        if (forceMuted) {
            val wasUnmuted = !isMicMuted.getAndSet(true)
            onLocalSpeakingChanged?.invoke(false, 0)
            if (isRunning.get() && wasUnmuted) {
                synchronized(audioLock) {
                    if (isRunning.get()) {
                        stopMicrophoneCaptureLocked()
                        applySmartAudioRouteLocked(micActive = false)
                        rebuildAudioTrackLocked(forVoiceComm = false)
                    }
                }
            }
        }
    }

    fun isMuted(): Boolean = isMicMuted.get() || isHostForceMuted.get()

    fun isForceMutedByHost(): Boolean = isHostForceMuted.get()

    fun setSpeakerMuted(muted: Boolean) {
        isSpeakerMuted.set(muted)
        if (muted) incomingPlayQueue.clear()
    }

    fun isSpeakerMuted(): Boolean = isSpeakerMuted.get()

    fun setParticipantMutedLocally(targetUserId: String, muted: Boolean) {
        if (muted) locallyMutedParticipants.add(targetUserId)
        else locallyMutedParticipants.remove(targetUserId)
    }

    fun isParticipantMutedLocally(targetUserId: String): Boolean =
        locallyMutedParticipants.contains(targetUserId)

    fun stopVoiceChat() {
        isRunning.set(false)
        incomingPlayQueue.clear()
        unregisterAudioDeviceListener()
        val pt = playThread
        playThread = null
        runCatching { pt?.interrupt() }

        synchronized(audioLock) {
            stopMicrophoneCaptureLocked()
            val tr = audioTrack
            audioTrack = null
            runCatching {
                tr?.stop()
                tr?.release()
            }
            applySmartAudioRouteLocked(micActive = false)
        }
    }

    fun release() = stopVoiceChat()
}