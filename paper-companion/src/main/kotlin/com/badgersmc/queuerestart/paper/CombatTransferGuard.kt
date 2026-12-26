package com.badgersmc.queuerestart.paper

import com.badgersmc.queuerestart.common.protocol.TransferPermit
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerEvent
import org.bukkit.plugin.Plugin
import java.util.UUID
import java.util.logging.Level

/** Main thread only. A grant belongs to one connection and one transfer attempt. */
internal class CombatTransferGuard(private val owner: Plugin) : Listener {
    private var installed: Plugin? = null
    private val permits = TransferPermits()

    fun install(combat: Plugin): Boolean {
        if (installed != null) return installed === combat
        return runCatching {
            // Optional CombatLogX API. Check the contract before acknowledging preparation.
            val type = combat.javaClass.classLoader.loadClass(
                "com.github.sirblobman.combatlogx.api.event.PlayerPunishEvent",
            ).asSubclass(Event::class.java)
            require(PlayerEvent::class.java.isAssignableFrom(type) && Cancellable::class.java.isAssignableFrom(type))
            val reason = type.getMethod("getPunishReason")
            require(reason.returnType.enumConstants.any { (it as Enum<*>).name == "QUIT" })
            owner.server.pluginManager.registerEvent(type, this, EventPriority.LOWEST, { _, event ->
                if (type.isInstance(event) && !event.isAsynchronous &&
                    permits.consume((event as PlayerEvent).player, (reason.invoke(event) as Enum<*>).name)
                ) (event as Cancellable).isCancelled = true
            }, owner)
            installed = combat
            true
        }.getOrElse {
            owner.logger.log(Level.SEVERE, "Cannot guard CombatLogX transfers; refusing drain", it)
            false
        }
    }

    fun grant(frame: TransferPermit): Boolean {
        if (installed?.isEnabled != true) return false
        val player = owner.server.getPlayer(frame.playerId) ?: return false
        owner.server.scheduler.runTaskLater(owner, Runnable { revoke(frame) }, 200L)
        permits.grant(player, frame)
        return true
    }

    fun revoke(frame: TransferPermit) = permits.revoke(frame)
}

internal class TransferPermits(private val nanoTime: () -> Long = System::nanoTime) {
    private data class Grant(val session: Player, val id: UUID, val started: Long)
    private val active = mutableMapOf<UUID, Grant>()

    fun grant(player: Player, frame: TransferPermit) {
        active[frame.playerId] = Grant(player, frame.requestId, nanoTime())
    }

    fun revoke(frame: TransferPermit) {
        if (active[frame.playerId]?.id == frame.requestId) active.remove(frame.playerId)
    }

    fun consume(player: Player, reason: String): Boolean {
        if (reason != "QUIT") return false
        val grant = active[player.uniqueId] ?: return false
        if (grant.session !== player) return false
        active.remove(player.uniqueId)
        return nanoTime() - grant.started < 10_000_000_000L
    }
}
