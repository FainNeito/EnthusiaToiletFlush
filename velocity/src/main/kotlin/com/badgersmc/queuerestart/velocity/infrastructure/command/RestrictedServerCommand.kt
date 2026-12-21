package com.badgersmc.queuerestart.velocity.infrastructure.command

import com.badgersmc.queuerestart.velocity.application.ports.QueueRestartConfig
import com.badgersmc.queuerestart.velocity.domain.id.ServerId
import com.badgersmc.queuerestart.velocity.infrastructure.velocity.BackendRestrictionPolicy
import com.velocitypowered.api.command.SimpleCommand
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.proxy.server.RegisteredServer
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent

class RestrictedServerCommand(
    private val proxy: ProxyServer,
    private val config: () -> QueueRestartConfig,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val player = invocation.source() as? Player
        if (player == null) {
            invocation.source().restartMessage(Component.text("This command is player-only.", RestartTheme.error))
            return
        }

        val args = invocation.arguments()
        if (args.isEmpty()) {
            showServers(player)
            return
        }

        val target = visibleServers(player)
            .firstOrNull { it.serverInfo.name.equals(args[0], ignoreCase = true) }
        if (target == null) {
            player.restartMessage(Component.text("Unknown server.", RestartTheme.error))
            return
        }
        player.createConnectionRequest(target).fireAndForget()
    }

    override fun suggest(invocation: SimpleCommand.Invocation): List<String> {
        val player = invocation.source() as? Player ?: return emptyList()
        val prefix = invocation.arguments().firstOrNull().orEmpty()
        return visibleServers(player)
            .map { it.serverInfo.name }
            .filter { it.startsWith(prefix, ignoreCase = true) }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    override fun hasPermission(invocation: SimpleCommand.Invocation): Boolean =
        invocation.source().hasPermission("velocity.command.server")

    private fun visibleServers(player: Player): List<RegisteredServer> =
        proxy.allServers.filter { server ->
            val required = BackendRestrictionPolicy.requiredPermission(
                config(),
                ServerId(server.serverInfo.name),
            )
            required == null || player.hasPermission(required)
        }

    private fun showServers(player: Player) {
        val current = player.currentServer.map { it.serverInfo.name }.orElse("unknown")
        player.restartMessage(
            Component.text("Current server: ", RestartTheme.cream)
                .append(Component.text(current, RestartTheme.gold)),
        )
        val visible = visibleServers(player).sortedBy { it.serverInfo.name.lowercase() }
        var line = Component.text("Servers: ", RestartTheme.cream)
        visible.forEachIndexed { index, server ->
            if (index > 0) line = line.append(Component.text(", ", RestartTheme.muted))
            val name = server.serverInfo.name
            line = line.append(
                Component.text(name, RestartTheme.gold)
                    .clickEvent(ClickEvent.runCommand("/server $name")),
            )
        }
        player.restartMessage(line)
    }
}
