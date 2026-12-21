package com.badgersmc.queuerestart.velocity.infrastructure.audience

import com.badgersmc.queuerestart.velocity.application.ports.SoundCue
import com.velocitypowered.api.proxy.Player
import net.kyori.adventure.key.Key
import net.kyori.adventure.sound.Sound
import org.slf4j.LoggerFactory

internal object CountdownSounds {
    private val logger = LoggerFactory.getLogger("queue-restart")

    fun play(players: Collection<Player>, cue: SoundCue, target: String) {
        val sound = Sound.sound(Key.key(cue.key), Sound.Source.MASTER, cue.volume, cue.pitch)
        var sent = 0
        for (player in players) {
            try {
                player.playSound(sound, Sound.Emitter.self())
                sent++
            } catch (failure: RuntimeException) {
                logger.warn("Could not send countdown sound on {} to one listener", target, failure)
            }
        }
        logger.info("Countdown sound {} dispatched to {}/{} listeners on {}", cue.key, sent, players.size, target)
    }
}
