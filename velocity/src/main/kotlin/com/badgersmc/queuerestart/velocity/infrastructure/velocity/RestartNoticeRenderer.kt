package com.badgersmc.queuerestart.velocity.infrastructure.velocity

import com.badgersmc.queuerestart.velocity.application.ports.CountdownConfig
import com.badgersmc.queuerestart.velocity.application.ports.RestartNotice
import com.badgersmc.queuerestart.velocity.infrastructure.audience.MiniMessageRenderer
import net.kyori.adventure.text.Component
import net.kyori.adventure.title.Title
import java.time.Duration

class RestartNoticeRenderer(private val countdown: () -> CountdownConfig? = { null }) {
    private val renderer = MiniMessageRenderer()
    private val brand = "<#c0261d>✦</#c0261d> <#ffcf1f><bold>ENTHUSIA</bold></#ffcf1f> "
    private val reconnect = "<#fff6e0>Please reconnect shortly.</#fff6e0>"

    fun notice(notice: RestartNotice): Component {
        val cfg = countdown()
        val fields = mapOf(
            "server" to notice.subject, "time" to notice.countdownTime.orEmpty(),
            "detail" to notice.detail, "warning" to notice.warning, "reason" to notice.reason,
        )
        if (notice.heading == "RESTART CANCELLED") {
            return renderer.render(cfg?.cancelMessage ?: "$brand<#fff6e0><server> restart cancelled.</#fff6e0>", fields)
        }
        // Only reuse the SMP headline. A network outage cannot promise a transfer to Hub.
        val headline = cfg?.message?.lineSequence()?.firstOrNull()
            ?.takeIf { notice.countdownTime != null && "<time>" in it && "<server>" in it && "<hub>" !in it }
            ?: "$brand<#fff6e0><detail></#fff6e0>"
        val warning = if (notice.warning.isBlank()) "" else "\n<#fff6e0><warning></#fff6e0>"
        val reason = if (notice.reason.isBlank()) "" else "\n<#ffcf1f>Reason: <reason></#ffcf1f>"
        return renderer.render(headline + warning + reason, fields)
    }

    fun finalTitle(): Title? {
        val title = countdown()?.titleT0?.takeIf { it.isNotBlank() } ?: return null
        return Title.title(
            renderer.render(title, mapOf("server" to "Network")),
            renderer.render(reconnect, emptyMap()),
            Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofMillis(500)),
        )
    }

    fun disconnect(message: RestartNotice): Component = notice(message)
}