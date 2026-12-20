package com.badgersmc.queuerestart.velocity.infrastructure.command

import com.badgersmc.queuerestart.velocity.application.network.NetworkRestartService
import com.badgersmc.queuerestart.velocity.application.ports.QueueRestartConfig
import com.badgersmc.queuerestart.velocity.domain.plan.RestartPlan
import com.badgersmc.queuerestart.velocity.domain.plan.RestartTimes
import com.velocitypowered.api.command.SimpleCommand
import net.kyori.adventure.text.Component
import java.time.Duration
import java.time.Instant

/** Public summary of the most recently completed proxy and backend restarts. */
class LastRestartCommand(
    private val service: NetworkRestartService,
    private val config: () -> QueueRestartConfig,
) : SimpleCommand {
    override fun execute(invocation: SimpleCommand.Invocation) {
        val now = Instant.now()
        val rows = buildList {
            add("Proxy" to service.lastCompletedProxyRestart())
            config().networkRestart.serverIds.keys
                .sortedBy { it.value.lowercase() }
                .forEach { server -> add(server.value to service.lastCompletedServerRestart(server)) }
        }
        if (rows.all { it.second == null }) {
            invocation.source().restartMessage(Component.text("No completed restarts have been recorded yet.", RestartTheme.cream))
            return
        }

        invocation.source().restartMessage(Component.text("LAST RESTARTS", RestartTheme.gold).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
        rows.forEach { (name, plan) -> invocation.source().restartMessage(row(name, plan, now)) }
    }

    private fun row(name: String, plan: RestartPlan?, now: Instant): Component {
        val value = plan?.completedAt?.let { "${RestartTimes.format(Duration.between(it, now).coerceAtLeast(Duration.ZERO))} ago" }
            ?: "No recorded restart"
        val color = if (plan == null) RestartTheme.muted else RestartTheme.gold
        return Component.text("• ", RestartTheme.gold)
            .append(Component.text("$name: ", RestartTheme.cream))
            .append(Component.text(value, color))
    }

}
