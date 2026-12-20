package com.badgersmc.queuerestart.velocity.infrastructure.command

import com.badgersmc.queuerestart.velocity.application.schedule.AdminCommandResult
import com.badgersmc.queuerestart.velocity.application.schedule.QRestartAdminCommandHandler
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.tree.LiteralCommandNode
import com.velocitypowered.api.command.BrigadierCommand
import com.velocitypowered.api.command.CommandSource
import net.kyori.adventure.text.Component

/**
 * Brigadier shim for `/qrestart`. Permission-gated on
 * `queuerestart.command.admin`.
 *
 * Tree:
 * ```
 *  /qrestart reload
 *  /qrestart trigger <name>
 *  /qrestart resolve <planIdPrefix>
 * ```
 */
class QRestartAdminCommand(
    private val handler: QRestartAdminCommandHandler,
) {
    companion object {
        const val PERMISSION = "queuerestart.command.admin"
        const val LITERAL = "qrestart"
    }

    fun build(): BrigadierCommand {
        val root = BrigadierCommand.literalArgumentBuilder(LITERAL)
            .requires { it.hasPermission(PERMISSION) }
            .executes { ctx ->
                send(ctx, "<#f2aaa2>Usage: /$LITERAL reload | trigger <scheduleName> | resolve <planIdPrefix>")
                0
            }
            .then(
                BrigadierCommand.literalArgumentBuilder("reload")
                    .executes { ctx ->
                        renderResult(ctx, handler.reload())
                        1
                    },
            )
            .then(
                BrigadierCommand.literalArgumentBuilder("trigger")
                    .then(
                        BrigadierCommand.requiredArgumentBuilder<String>(
                            "name",
                            StringArgumentType.word(),
                        )
                            .executes { ctx ->
                                val name = StringArgumentType.getString(ctx, "name")
                                renderResult(ctx, handler.trigger(name))
                                1
                            },
                    )
                    .executes { ctx ->
                        send(ctx, "<#f2aaa2>Usage: /$LITERAL trigger <scheduleName>")
                        0
                    },
            )
            .then(
                BrigadierCommand.literalArgumentBuilder("resolve")
                    .then(
                        BrigadierCommand.requiredArgumentBuilder<String>(
                            "plan",
                            StringArgumentType.word(),
                        ).executes { ctx ->
                            renderResult(ctx, handler.resolve(StringArgumentType.getString(ctx, "plan")))
                            1
                        },
                    )
                    .executes { ctx ->
                        send(ctx, "<#f2aaa2>Usage: /$LITERAL resolve <planIdPrefix>")
                        0
                    },
            )

        val node: LiteralCommandNode<CommandSource> = root.build()
        return BrigadierCommand(node)
    }

    private fun renderResult(ctx: CommandContext<CommandSource>, result: AdminCommandResult) {
        when (result) {
            is AdminCommandResult.Reloaded ->
                send(ctx, "<#b6d7a8>Config + cron reloaded. In-flight countdowns preserved.")
            is AdminCommandResult.Triggered ->
                ctx.source.restartMessage(
                    Component.text("Triggered schedule ", RestartTheme.success)
                        .append(Component.text(result.schedule, RestartTheme.cream))
                        .append(Component.text(".", RestartTheme.success)),
                )
            is AdminCommandResult.Resolved ->
                ctx.source.restartMessage(
                    Component.text("Resolved NEEDS_REVIEW plan ", RestartTheme.gold)
                        .append(Component.text(result.plan, RestartTheme.cream))
                        .append(
                            Component.text(
                                ". Verify the network manually before reopening access.",
                                RestartTheme.gold,
                            ),
                        ),
                )
            is AdminCommandResult.Rejected ->
                ctx.source.restartMessage(
                    Component.text("Rejected: ", RestartTheme.error)
                        .append(Component.text(result.reason, RestartTheme.cream)),
                )
        }
    }

    private fun send(ctx: CommandContext<CommandSource>, mini: String) {
        ctx.source.restartRichMessage(mini)
    }
}
