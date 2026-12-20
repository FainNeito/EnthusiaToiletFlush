package com.badgersmc.queuerestart.velocity.infrastructure.command

import com.badgersmc.queuerestart.velocity.application.network.NetworkRestartService
import com.badgersmc.queuerestart.velocity.application.ports.QueueRestartConfig
import com.badgersmc.queuerestart.velocity.domain.plan.PlanType
import com.badgersmc.queuerestart.velocity.domain.plan.RestartTimes
import com.velocitypowered.api.command.SimpleCommand
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import java.time.Duration
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class PublicRestartStatusCommand(
    private val service: NetworkRestartService,
    private val config: () -> QueueRestartConfig,
    private val scheduleView: Boolean,
) : SimpleCommand {
    private val time = DateTimeFormatter.ofPattern("h:mm a z")

    override fun execute(invocation: SimpleCommand.Invocation) {
        if (!scheduleView) next(invocation) else schedules(invocation)
    }

    private fun next(invocation: SimpleCommand.Invocation) {
        val now = Instant.now()
        val active = service.activePublicPlans().firstOrNull()
        val recurring = config().takeIf { it.networkRestart.enabled }?.schedules.orEmpty().filter { it.enabled && !it.silent }
            .map { def -> service.nextOccurrence(def, now) to label(PlanType.valueOf(def.type), def.targets.map { it.value }) }
            .minByOrNull { it.first }
        val selected = listOfNotNull(active?.let { it.executionAt to label(it.type, it.targets.map { target -> target.value }) }, recurring).minByOrNull { it.first }
        if (selected == null) {
            invocation.source().restartMessage(Component.text("No restart is scheduled.", RestartTheme.cream))
            return
        }
        invocation.source().restartMessage(
            Component.text("Next restart: ", RestartTheme.gold)
                .append(Component.text("${selected.second} in ${RestartTimes.format(Duration.between(now, selected.first))}.", RestartTheme.gold))
                .append(Component.text(" Click to view the schedule.", RestartTheme.cream).clickEvent(ClickEvent.runCommand("/restartschedule"))),
        )
    }

    private fun schedules(invocation: SimpleCommand.Invocation) {
        val now = Instant.now()
        val definitions = config().takeIf { it.networkRestart.enabled }?.schedules.orEmpty().filter { it.enabled && !it.silent }
        if (definitions.isEmpty()) {
            invocation.source().restartMessage(Component.text("No public recurring restarts are scheduled.", RestartTheme.cream))
            return
        }
        invocation.source().restartMessage(Component.text("RESTART SCHEDULE", RestartTheme.gold).decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
        definitions.forEach { def ->
            val next = service.nextOccurrence(def, now)
            val label = scheduleLabel(def, PlanType.valueOf(def.type))
            val zone = ZoneId.of(def.timezone)
            invocation.source().restartMessage(
                Component.text("• ", RestartTheme.gold)
                    .append(Component.text(label, RestartTheme.gold)),
            )
            invocation.source().restartMessage(
                Component.text("  At ", RestartTheme.muted)
                    .append(Component.text(next.atZone(zone).format(time), RestartTheme.cream))
                    .append(Component.text("  •  Next in ", RestartTheme.muted))
                    .append(Component.text(RestartTimes.format(Duration.between(now, next)), RestartTheme.gold)),
            )
        }
    }

    private fun label(type: PlanType, targets: List<String>): String = when (type) {
        PlanType.SERVER -> "${targets.firstOrNull() ?: "Server"} restarts"
        PlanType.PROXY -> "Proxy restarts"
        PlanType.NETWORK -> "Full-network restart"
    }

    private fun scheduleLabel(def: com.badgersmc.queuerestart.velocity.application.ports.ConfiguredRestartSchedule, type: PlanType): String {
        val label = label(type, def.targets.map { it.value })
        if (def.days.isEmpty() || def.days.containsAll(DayOfWeek.entries.map(DayOfWeek::name))) return "Daily $label"
        val days = DayOfWeek.entries.filter { it.name in def.days }
            .joinToString(", ") { it.name.lowercase().replaceFirstChar(Char::uppercase) }
        return "$label every $days"
    }

}
