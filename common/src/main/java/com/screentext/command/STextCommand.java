package com.screentext.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.screentext.storage.TextStorage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.function.Consumer;

public class STextCommand {
    public static Consumer<ServerPlayer> syncCallback = null;

    private static void sync(CommandSourceStack source) {
        try {
            ServerPlayer player = source.getPlayerOrException();
            if (syncCallback != null) syncCallback.accept(player);
        } catch (Exception ignored) {}
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("stext")
            .then(Commands.argument("text", StringArgumentType.greedyString())
                .executes(ctx -> {
                    TextStorage.setText(StringArgumentType.getString(ctx, "text"));
                    sync(ctx.getSource());
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stext.set", TextStorage.displayText), false);
                    return 1;
                }))
            .executes(ctx -> {
                TextStorage.clear(); sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stext.cleared"), false);
                return 1;
            }));

        dispatcher.register(Commands.literal("stimer")
            .then(Commands.literal("off").executes(ctx -> {
                TextStorage.timerEndMs = -1; TextStorage.showCountdown = false; sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.off"), false);
                return 1;
            }))
            .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600))
                .then(Commands.literal("countdown").executes(ctx -> {
                    int s = IntegerArgumentType.getInteger(ctx, "seconds");
                    TextStorage.setText(TextStorage.displayText, s, true); sync(ctx.getSource());
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.set_countdown", s), false);
                    return 1;
                }))
                .executes(ctx -> {
                    int s = IntegerArgumentType.getInteger(ctx, "seconds");
                    TextStorage.setText(TextStorage.displayText, s, false); sync(ctx.getSource());
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.set", s), false);
                    return 1;
                })));

        dispatcher.register(Commands.literal("scolor")
            .then(Commands.literal("reset").executes(ctx -> {
                TextStorage.textColor = 0xFFFFFF; sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.reset"), false);
                return 1;
            }))
            .then(Commands.argument("color", StringArgumentType.word()).executes(ctx -> {
                String input = StringArgumentType.getString(ctx, "color").toLowerCase();
                if (TextStorage.NAMED_COLORS.containsKey(input)) {
                    TextStorage.textColor = TextStorage.NAMED_COLORS.get(input);
                    sync(ctx.getSource());
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.set", input), false);
                } else {
                    try {
                        TextStorage.textColor = (int) Long.parseLong(input.replace("#",""), 16);
                        sync(ctx.getSource());
                        ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.set", "#" + input.toUpperCase()), false);
                    } catch (NumberFormatException e) {
                        ctx.getSource().sendFailure(Component.translatable("command.screentextmod.scolor.invalid"));
                    }
                }
                return 1;
            })));

        dispatcher.register(Commands.literal("spos")
            .then(Commands.literal("top_center").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_CENTER)))
            .then(Commands.literal("top_left").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_LEFT)))
            .then(Commands.literal("top_right").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_RIGHT)))
            .then(Commands.literal("bottom_center").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_CENTER)))
            .then(Commands.literal("bottom_left").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_LEFT)))
            .then(Commands.literal("bottom_right").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_RIGHT))));

        dispatcher.register(Commands.literal("ssize")
            .then(Commands.argument("scale", FloatArgumentType.floatArg(0.5f, 5.0f)).executes(ctx -> {
                TextStorage.textScale = FloatArgumentType.getFloat(ctx, "scale"); sync(ctx.getSource());
                float s = TextStorage.textScale;
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.ssize.set", s), false);
                return 1;
            }))
            .then(Commands.literal("reset").executes(ctx -> {
                TextStorage.textScale = 1.0f; sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.ssize.reset"), false);
                return 1;
            })));

        dispatcher.register(Commands.literal("sbg")
            .then(Commands.literal("on").executes(ctx -> {
                TextStorage.showBackground = true; sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.sbg.on"), false);
                return 1;
            }))
            .then(Commands.literal("off").executes(ctx -> {
                TextStorage.showBackground = false; sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.sbg.off"), false);
                return 1;
            })));

        dispatcher.register(Commands.literal("swatch")
            .then(Commands.literal("start").executes(ctx -> {
                TextStorage.startStopwatch(); sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.start"), false);
                return 1;
            }))
            .then(Commands.literal("stop").executes(ctx -> {
                TextStorage.stopStopwatch(); sync(ctx.getSource());
                String time = TextStorage.getStopwatchString();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.stop", time), false);
                return 1;
            }))
            .then(Commands.literal("reset").executes(ctx -> {
                TextStorage.resetStopwatch(); sync(ctx.getSource());
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.reset"), false);
                return 1;
            })));
    }

    private static int setPos(CommandSourceStack src, TextStorage.Position pos) {
        TextStorage.position = pos; sync(src);
        src.sendSuccess(() -> Component.translatable("command.screentextmod.spos.set", pos.name().toLowerCase()), false);
        return 1;
    }
}
