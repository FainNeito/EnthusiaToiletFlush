package com.badgersmc.queuerestart.velocity.infrastructure.command

import com.velocitypowered.api.command.CommandSource
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage

internal object RestartTheme {
    val gold = TextColor.color(0xffcf1f)
    val cream = TextColor.color(0xfff6e0)
    val muted = TextColor.color(0xbfae98)
    val success = TextColor.color(0xb6d7a8)
    val error = TextColor.color(0xf2aaa2)
    private val prefix = Component.text("✦ ", TextColor.color(0xc0261d))
        .append(Component.text("ENTHUSIA ", gold, TextDecoration.BOLD))

    fun line(body: Component): Component = Component.empty().append(prefix).append(body)
}

internal fun CommandSource.restartMessage(body: Component) = sendMessage(RestartTheme.line(body))
internal fun CommandSource.restartRichMessage(body: String) = restartMessage(MiniMessage.miniMessage().deserialize(body))
