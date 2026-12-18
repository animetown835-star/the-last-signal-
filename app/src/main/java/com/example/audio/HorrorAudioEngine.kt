package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class HorrorAudioEngine {

  private data class OneShotEvent(
    val freqStart: Float,
    val freqEnd: Float,
    val durationSec: Float,
    val noiseMix: Float,
    val amplitude: Float
  )

  private val sampleRate = 22050
  private val events = ConcurrentLinkedQueue<OneShotEvent>()
  @Volatile private var running = false
  @Volatile var masterVolume = 0.85f
  @Volatile var dangerLevel = 0f
  @Volatile var isPlayingMode = false
  @Volatile var isOutdoors = true

  private var audioThread: Thread? = null

  fun start() {
    if (running) return
    running = true
    audioThread = Thread(::audioLoop, "HorrorAudioThread").apply {
      priority = Thread.NORM_PRIORITY
      start()
    }
  }

  fun stop() {
    running = false
    audioThread?.join(350)
    audioThread = null
  }

  fun playFootstep(outdoors: Boolean, sprinting: Boolean) {
    val amp = if (sprinting) 0.28f else 0.17f
    if (outdoors) {
      events.add(OneShotEvent(140f, 65f, 0.09f, 0.75f, amp))
    } else {
      events.add(OneShotEvent(190f, 80f, 0.075f, 0.35f, amp))
    }
  }

  fun playFlashlightClick() {
    events.add(OneShotEvent(1400f, 520f, 0.028f, 0.4f, 0.22f))
  }

  fun playPickup() {
    events.add(OneShotEvent(440f, 880f, 0.14f, 0.05f, 0.24f))
  }

  fun playDoorUnlock() {
    events.add(OneShotEvent(220f, 110f, 0.26f, 0.45f, 0.32f))
  }

  fun playDoorLocked() {
    events.add(OneShotEvent(130f, 95f, 0.12f, 0.5f, 0.26f))
  }

  fun playKeypadBeep(success: Boolean) {
    if (success) {
      events.add(OneShotEvent(660f, 990f, 0.18f, 0f, 0.25f))
    } else {
      events.add(OneShotEvent(540f, 540f, 0.05f, 0f, 0.2f))
    }
  }

  fun playRadioChirp() {
    events.add(OneShotEvent(1150f, 920f, 0.16f, 0.55f, 0.22f))
  }

  fun playAlertSting() {
    events.add(OneShotEvent(165f, 75f, 0.45f, 0.3f, 0.42f))
  }

  private class ActiveShot(val e: OneShotEvent, var posSamples: Int = 0)

  private fun audioLoop() {
    val chunkSamples = 512
    val minBuf = AudioTrack.getMinBufferSize(
      sampleRate,
      AudioFormat.CHANNEL_OUT_MONO,
      AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(chunkSamples * 4)

    val track = runCatching {
      AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(minBuf)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
    }.getOrNull() ?: return

    track.play()
    val pcm = ShortArray(chunkSamples)
    val active = mutableListOf<ActiveShot>()
    val rng = Random(1337)

    var phaseDrone = 0.0
    var phaseWind = 0.0
    var windFilter = 0f
    var heartTimer = 0f
    var timeSec = 0.0

    while (running) {
      while (true) {
        val next = events.poll() ?: break
        if (active.size < 12) active.add(ActiveShot(next))
      }

      val vol = masterVolume.coerceIn(0f, 1f)
      val danger = dangerLevel.coerceIn(0f, 1f)
      val playing = isPlayingMode
      val outdoors = isOutdoors

      for (i in 0 until chunkSamples) {
        timeSec += 1.0 / sampleRate
        val white = rng.nextFloat() * 2f - 1f
        windFilter = windFilter * 0.94f + white * 0.06f

        // Sub-bass horror drone
        phaseDrone += (48.0 + 4.0 * sin(timeSec * 0.3)) * 2.0 * PI / sampleRate
        phaseWind += (92.0 + 18.0 * sin(timeSec * 0.17)) * 2.0 * PI / sampleRate

        var mix = 0f
        if (playing) {
          val droneAmp = 0.045f + danger * 0.06f
          mix += (sin(phaseDrone) * droneAmp).toFloat()
          val windAmp = if (outdoors) 0.18f else 0.07f
          mix += windFilter * windAmp

          // Heartbeat thump + proximity radio static when enemy is nearby
          if (danger > 0.12f) {
            val bpm = 65f + danger * 85f
            val period = 60f / bpm
            heartTimer += 1f / sampleRate
            if (heartTimer >= period) heartTimer = 0f
            if (heartTimer < 0.13f) {
              val env = exp((-heartTimer * 26f).toDouble()).toFloat()
              mix += sin(heartTimer * 2f * PI.toFloat() * 58f) * env * danger * 0.38f
            }
            mix += white * (danger * danger * 0.08f)
          }
        } else {
          // Subtle menu ambience
          mix += (sin(phaseDrone) * 0.03f + sin(phaseWind) * 0.015f).toFloat() + windFilter * 0.06f
        }

        // Mix active one-shot SFX
        val it = active.iterator()
        while (it.hasNext()) {
          val s = it.next()
          val total = (s.e.durationSec * sampleRate).toInt().coerceAtLeast(1)
          if (s.posSamples >= total) {
            it.remove()
            continue
          }
          val t = s.posSamples.toFloat() / total
          val freq = s.e.freqStart + (s.e.freqEnd - s.e.freqStart) * t
          val env = (1f - t) * (1f - t)
          val tone = sin(2.0 * PI * freq * (s.posSamples.toDouble() / sampleRate)).toFloat()
          val sample = tone * (1f - s.e.noiseMix) + white * s.e.noiseMix
          mix += sample * env * s.e.amplitude
          s.posSamples++
        }

        val scaled = (mix * vol).coerceIn(-0.95f, 0.95f)
        pcm[i] = (scaled * 32767f).toInt().toShort()
      }

      track.write(pcm, 0, pcm.size)
    }

    runCatching {
      track.stop()
      track.release()
    }
  }
}
