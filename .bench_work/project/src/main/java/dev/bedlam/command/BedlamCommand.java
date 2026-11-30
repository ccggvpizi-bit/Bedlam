package dev.bedlam.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.bedlam.event.EventManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/**
 * /bedlam list | start <id> | stop | timer [секунды] | enable | disable
 */
public final class BedlamCommand {
    private BedlamCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("bedlam")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("start")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(EventManager.ids(), builder))
                                .executes(ctx -> start(ctx.getSource(), StringArgumentType.getString(ctx, "event")))))
                .then(Commands.literal("stop").executes(ctx -> stop(ctx.getSource())))
                .then(Commands.literal("timer")
                        .executes(ctx -> showTimer(ctx.getSource()))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1))
                                .executes(ctx -> setTimer(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds")))))
                .then(Commands.literal("enable").executes(ctx -> toggle(ctx.getSource(), true)))
                .then(Commands.literal("disable").executes(ctx -> toggle(ctx.getSource(), false))));
    }

    private static int list(CommandSourceStack src) {
        src.sendSuccess(() -> Component.literal("Ивенты: " + String.join(", ", EventManager.ids())), false);
        return 1;
    }

    private static int start(CommandSourceStack src, String id) {
        if (EventManager.currentId() != null) {
            src.sendFailure(Component.literal("Уже идёт ивент: " + EventManager.currentId() + " (/bedlam stop)"));
            return 0;
        }
        if (!EventManager.start(src.getServer(), id)) {
            src.sendFailure(Component.literal("Не удалось запустить '" + id + "' (нет такого id, нет игроков в Верхнем мире или не нашлось места)"));
            return 0;
        }
        return 1;
    }

    private static int stop(CommandSourceStack src) {
        if (!EventManager.stop(src.getServer())) {
            src.sendFailure(Component.literal("Сейчас нет активного ивента"));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Ивент остановлен"), true);
        return 1;
    }

    private static int showTimer(CommandSourceStack src) {
        String cur = EventManager.currentId();
        String text = cur != null
                ? "Идёт ивент: " + cur
                : "До следующего ивента: " + EventManager.cooldownTicks() / 20 + " сек"
                  + (EventManager.isEnabled() ? "" : " (ивенты выключены)");
        src.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int setTimer(CommandSourceStack src, int seconds) {
        EventManager.setCooldownTicks(seconds * 20);
        src.sendSuccess(() -> Component.literal("Следующий ивент через " + seconds + " сек"), true);
        return 1;
    }

    private static int toggle(CommandSourceStack src, boolean on) {
        EventManager.setEnabled(on);
        src.sendSuccess(() -> Component.literal(on ? "Случайные ивенты включены" : "Случайные ивенты выключены"), true);
        return 1;
    }
}
