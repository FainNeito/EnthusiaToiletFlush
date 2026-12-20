package com.badgersmc.queuerestart.velocity.application.schedule

import com.badgersmc.queuerestart.velocity.application.ports.SoundCue

/** Shared by backend, proxy and full-network countdowns, including ad-hoc start times. */
object CountdownSoundPolicy {
    fun resolve(sounds: Map<String, SoundCue>, secondsRemaining: Long): SoundCue? {
        if (secondsRemaining < 0 || sounds.isEmpty()) return null
        if (secondsRemaining == 0L) return sounds["t0"]
        if (secondsRemaining % 3600 == 0L) sounds["${secondsRemaining / 3600}h"]?.let { return it }
        if (secondsRemaining % 60 == 0L) sounds["${secondsRemaining / 60}m"]?.let { return it }
        return sounds["${secondsRemaining}s"] ?: sounds["tick"] ?: sounds["warn"] ?: sounds.values.first()
    }
}