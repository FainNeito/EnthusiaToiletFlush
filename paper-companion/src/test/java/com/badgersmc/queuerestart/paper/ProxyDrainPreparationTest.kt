package com.badgersmc.queuerestart.paper

import com.badgersmc.queuerestart.common.protocol.PrepareDrainMessage
import com.badgersmc.queuerestart.common.protocol.PrepareDrainResultMessage
import com.badgersmc.queuerestart.common.security.AuthenticatedMessageCodec
import com.badgersmc.queuerestart.common.security.ControlDirection
import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.PluginManager
import org.bukkit.scheduler.BukkitScheduler
import org.bukkit.scheduler.BukkitTask
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import com.badgersmc.queuerestart.common.protocol.TransferPermit
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.util.UUID
import java.util.logging.Logger

class ProxyDrainPreparationTest {
    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `combat preparation never disables or reloads plugins`(enabled: Boolean) {
        val owner = mock(Plugin::class.java)
        val combatLog = mock(Plugin::class.java)
        val server = mock(Server::class.java)
        val manager = mock(PluginManager::class.java)
        val scheduler = mock(BukkitScheduler::class.java)
        val carrier = mock(Player::class.java)
        val task = mock(BukkitTask::class.java)
        val secret = "0123456789abcdef0123456789abcdef"
        val codec = AuthenticatedMessageCodec(secret, nowSeconds = { 1000 })
        val peer = AuthenticatedMessageCodec(secret, nowSeconds = { 1000 })
        val request = PrepareDrainMessage(UUID.randomUUID(), 150)
        var reply: PrepareDrainResultMessage? = null
        `when`(owner.server).thenReturn(server)
        `when`(owner.logger).thenReturn(Logger.getAnonymousLogger())
        `when`(server.scheduler).thenReturn(scheduler)
        `when`(server.pluginManager).thenReturn(manager)
        `when`(server.onlinePlayers).thenReturn(listOf(carrier))
        `when`(manager.getPlugin("CombatLogX")).thenReturn(combatLog)
        `when`(combatLog.isEnabled).thenAnswer { enabled }
        `when`(scheduler.runTask(eq(owner), any(Runnable::class.java))).thenAnswer {
            it.getArgument<Runnable>(1).run()
            task
        }
        doAnswer {
            reply = peer.decode(it.getArgument(2), ControlDirection.BACKEND_TO_PROXY, "smp") as PrepareDrainResultMessage
            null
        }.`when`(carrier).sendPluginMessage(eq(owner), eq(ProxyMessageListener.CHANNEL), any(ByteArray::class.java))
        val listener = ProxyMessageListener(owner, "smp", RestartExecutor(object : ServerControl {
            override fun shutdown() = error("Preparation must not shut down the backend")
        }), codec)
        listener.onPluginMessageReceived(ProxyMessageListener.CHANNEL, carrier,
            peer.encode(request, ControlDirection.PROXY_TO_BACKEND, "smp"))
        val available = runCatching {
            combatLog.javaClass.classLoader.loadClass("com.github.sirblobman.combatlogx.api.event.PlayerPunishEvent")
        }.isSuccess && enabled
        if (enabled && java.lang.Boolean.getBoolean("expectCombatApi")) assertTrue(available)
        assertEquals(PrepareDrainResultMessage(request.requestId, available, scoped = available), reply)
        if (available) {
            val id = UUID.randomUUID()
            `when`(carrier.uniqueId).thenReturn(id)
            `when`(server.getPlayer(id)).thenReturn(carrier)
            val permit = TransferPermit(UUID.randomUUID(), id)
            listener.onPluginMessageReceived(ProxyMessageListener.CHANNEL, carrier,
                peer.encode(permit, ControlDirection.PROXY_TO_BACKEND, "smp"))
            assertEquals(PrepareDrainResultMessage(permit.requestId, true), reply)
            val eventClass = Class.forName("com.github.sirblobman.combatlogx.api.event.PlayerPunishEvent")
            val reason = Class.forName("com.github.sirblobman.combatlogx.api.object.UntagReason")
                .enumConstants.first { (it as Enum<*>).name == "QUIT" }
            val executor = org.mockito.Mockito.mockingDetails(manager).invocations
                .single { it.method.name == "registerEvent" }.arguments[3] as org.bukkit.plugin.EventExecutor
            for (first in listOf(true, false)) {
                val event = eventClass.constructors.single().newInstance(carrier, reason, emptyList<Any>())
                executor.execute(mock(org.bukkit.event.Listener::class.java), event as org.bukkit.event.Event)
                assertEquals(first, (event as org.bukkit.event.Cancellable).isCancelled)
            }
        }
        verify(manager, never()).disablePlugin(combatLog)
        verify(manager, never()).enablePlugin(combatLog)
    }

    @Test
    fun `only one quit on the intended connection during the lease is exempt`() {
        var now = 0L
        val guard = TransferPermits { now }
        val player = mock(Player::class.java)
        val other = mock(Player::class.java)
        val id = UUID.randomUUID()
        `when`(player.uniqueId).thenReturn(id)
        `when`(other.uniqueId).thenReturn(id)
        val frame = TransferPermit(UUID.randomUUID(), id)
        guard.grant(player, frame)
        assertFalse(guard.consume(other, "QUIT"))
        assertFalse(guard.consume(player, "KICK"))
        assertTrue(guard.consume(player, "QUIT"))
        assertFalse(guard.consume(player, "QUIT"))
        guard.grant(player, frame)
        guard.revoke(frame)
        assertFalse(guard.consume(player, "QUIT"))
        guard.grant(player, frame)
        now = 10_000_000_000L
        assertFalse(guard.consume(player, "QUIT"))
    }
}
