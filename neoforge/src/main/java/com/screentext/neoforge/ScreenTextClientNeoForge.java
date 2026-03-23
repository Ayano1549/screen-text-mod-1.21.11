package com.screentext.neoforge;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.screentext.neoforge.config.ModConfigNeoForge;
import com.screentext.storage.TextStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = "screentextmod", value = Dist.CLIENT)
public class ScreenTextClientNeoForge {

    private static final int FONT_HEIGHT = 9;
    private static final int PADDING = 3;
    private static boolean wasRunningBeforePause = false;

    // ─── Вход в мир ──────────────────────────────────────
    @SubscribeEvent
    public static void onWorldLoad(LevelEvent.Load event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.getLevel().isClientSide()) return;
        mc.execute(() -> {
            String worldKey = getWorldKey(mc);
            ModConfigNeoForge.onWorldJoin(worldKey);
        });
    }

    // ─── Выход из мира ────────────────────────────────────
    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        ModConfigNeoForge.onWorldLeave();
    }

    // ─── Пауза — останавливаем секундомер ─────────────────
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean isPaused = mc.screen instanceof PauseScreen;
        if (isPaused && TextStorage.stopwatchRunning) {
            wasRunningBeforePause = true;
            TextStorage.stopStopwatch();
        } else if (!isPaused && wasRunningBeforePause) {
            wasRunningBeforePause = false;
            TextStorage.startStopwatch();
        }
        TextStorage.tickTimer();
    }

    // ─── Регистрация команд ───────────────────────────────
    @SubscribeEvent
    public static void onRegisterCommands(RegisterClientCommandsEvent event) {
        var dispatcher = event.getDispatcher();

        // /stext
        dispatcher.register(net.minecraft.commands.Commands.literal("stext")
            .then(net.minecraft.commands.Commands.argument("text", StringArgumentType.greedyString())
                .executes(ctx -> {
                    TextStorage.setText(StringArgumentType.getString(ctx, "text"));
                    ModConfigNeoForge.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stext.set", TextStorage.displayText), false);
                    return 1;
                }))
            .executes(ctx -> {
                TextStorage.clear(); ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stext.cleared"), false);
                return 1;
            }));

        // /stimer
        dispatcher.register(net.minecraft.commands.Commands.literal("stimer")
            .then(net.minecraft.commands.Commands.literal("off").executes(ctx -> {
                TextStorage.timerEndMs = -1; TextStorage.showCountdown = false; ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.off"), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.argument("seconds", IntegerArgumentType.integer(1, 3600))
                .then(net.minecraft.commands.Commands.literal("countdown").executes(ctx -> {
                    int s = IntegerArgumentType.getInteger(ctx, "seconds");
                    TextStorage.setText(TextStorage.displayText, s, true); ModConfigNeoForge.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.set_countdown", s), false);
                    return 1;
                }))
                .executes(ctx -> {
                    int s = IntegerArgumentType.getInteger(ctx, "seconds");
                    TextStorage.setText(TextStorage.displayText, s, false); ModConfigNeoForge.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.stimer.set", s), false);
                    return 1;
                })));

        // /scolor
        dispatcher.register(net.minecraft.commands.Commands.literal("scolor")
            .then(net.minecraft.commands.Commands.literal("reset").executes(ctx -> {
                TextStorage.textColor = 0xFFFFFFFF; ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.reset"), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.argument("color", StringArgumentType.word()).executes(ctx -> {
                String input = StringArgumentType.getString(ctx, "color").toLowerCase();
                if (TextStorage.NAMED_COLORS.containsKey(input)) {
                    TextStorage.textColor = TextStorage.NAMED_COLORS.get(input) | 0xFF000000;
                    ModConfigNeoForge.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.set", input), false);
                } else {
                    try {
                        TextStorage.textColor = (int) Long.parseLong(input.replace("#",""), 16) | 0xFF000000;
                        ModConfigNeoForge.save();
                        ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.set", "#" + input.toUpperCase()), false);
                    } catch (NumberFormatException e) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.scolor.invalid"), false);
                    }
                }
                return 1;
            })));

        // /spos
        dispatcher.register(net.minecraft.commands.Commands.literal("spos")
            .then(net.minecraft.commands.Commands.literal("top_center").executes(ctx -> setPos(ctx, TextStorage.Position.TOP_CENTER)))
            .then(net.minecraft.commands.Commands.literal("top_left").executes(ctx -> setPos(ctx, TextStorage.Position.TOP_LEFT)))
            .then(net.minecraft.commands.Commands.literal("top_right").executes(ctx -> setPos(ctx, TextStorage.Position.TOP_RIGHT)))
            .then(net.minecraft.commands.Commands.literal("bottom_center").executes(ctx -> setPos(ctx, TextStorage.Position.BOTTOM_CENTER)))
            .then(net.minecraft.commands.Commands.literal("bottom_left").executes(ctx -> setPos(ctx, TextStorage.Position.BOTTOM_LEFT)))
            .then(net.minecraft.commands.Commands.literal("bottom_right").executes(ctx -> setPos(ctx, TextStorage.Position.BOTTOM_RIGHT))));

        // /ssize
        dispatcher.register(net.minecraft.commands.Commands.literal("ssize")
            .then(net.minecraft.commands.Commands.argument("scale", FloatArgumentType.floatArg(0.5f, 5.0f)).executes(ctx -> {
                TextStorage.textScale = FloatArgumentType.getFloat(ctx, "scale"); ModConfigNeoForge.save();
                float s = TextStorage.textScale;
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.ssize.set", s), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.literal("reset").executes(ctx -> {
                TextStorage.textScale = 1.0f; ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.ssize.reset"), false);
                return 1;
            })));

        // /sbg
        dispatcher.register(net.minecraft.commands.Commands.literal("sbg")
            .then(net.minecraft.commands.Commands.literal("on").executes(ctx -> {
                TextStorage.showBackground = true; ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.sbg.on"), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.literal("off").executes(ctx -> {
                TextStorage.showBackground = false; ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.sbg.off"), false);
                return 1;
            })));

        // /swatch
        dispatcher.register(net.minecraft.commands.Commands.literal("swatch")
            .then(net.minecraft.commands.Commands.literal("start").executes(ctx -> {
                TextStorage.startStopwatch(); ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.start"), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.literal("stop").executes(ctx -> {
                TextStorage.stopStopwatch(); ModConfigNeoForge.save();
                String time = TextStorage.getStopwatchString();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.stop", time), false);
                return 1;
            }))
            .then(net.minecraft.commands.Commands.literal("reset").executes(ctx -> {
                TextStorage.resetStopwatch(); ModConfigNeoForge.save();
                ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.swatch.reset"), false);
                return 1;
            })));

        // /ssave
        dispatcher.register(net.minecraft.commands.Commands.literal("ssave")
            .then(net.minecraft.commands.Commands.literal("text")
                .then(net.minecraft.commands.Commands.argument("value", BoolArgumentType.bool()).executes(ctx -> {
                    boolean v = BoolArgumentType.getBool(ctx, "value");
                    ModConfigNeoForge.setSaveText(v);
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                        v ? "command.screentextmod.ssave.on" : "command.screentextmod.ssave.off", "text"), false);
                    return 1;
                })))
            .then(net.minecraft.commands.Commands.literal("stopwatch")
                .then(net.minecraft.commands.Commands.argument("value", BoolArgumentType.bool()).executes(ctx -> {
                    boolean v = BoolArgumentType.getBool(ctx, "value");
                    ModConfigNeoForge.setSaveStopwatch(v);
                    ctx.getSource().sendSuccess(() -> Component.translatable(
                        v ? "command.screentextmod.ssave.on" : "command.screentextmod.ssave.off", "stopwatch"), false);
                    return 1;
                })))
            .executes(ctx -> {
                ctx.getSource().sendSuccess(() -> Component.literal(
                    "§aSave text: §f" + ModConfigNeoForge.isSaveText() +
                    " §a| Save stopwatch: §f" + ModConfigNeoForge.isSaveStopwatch()), false);
                return 1;
            }));
    }

    // ─── Рендер HUD ───────────────────────────────────────
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        renderText(event.getGuiGraphics(), mc);
        renderStopwatch(event.getGuiGraphics(), mc);
    }

    private static void renderText(GuiGraphics g, Minecraft mc) {
        if (!TextStorage.hasText()) return;
        String text = TextStorage.displayText;
        if (TextStorage.showCountdown && TextStorage.timerEndMs > 0)
            text += " [" + TextStorage.getSecondsLeft() + "s]";

        float scale = TextStorage.textScale;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        int tw = mc.font.width(text);
        int x = calcX(TextStorage.position, sw, (int)(tw * scale), 5);
        int y = calcY(TextStorage.position, sh, (int)(FONT_HEIGHT * scale), 5);

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        if (TextStorage.showBackground)
            g.fill(-PADDING, -PADDING, tw + PADDING, FONT_HEIGHT + PADDING, 0x60000000);
        int argbColor = (TextStorage.textColor & 0xFF000000) == 0
            ? TextStorage.textColor | 0xFF000000 : TextStorage.textColor;
        g.drawString(mc.font, text, 0, 0, argbColor, false);
        g.pose().popMatrix();
    }

    private static void renderStopwatch(GuiGraphics g, Minecraft mc) {
        if (!TextStorage.hasStopwatch()) return;
        String sw = (TextStorage.stopwatchRunning ? "⏱ " : "⏸ ") + TextStorage.getStopwatchString();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int tw = mc.font.width(sw);
        int x = screenW - tw - 5, y = 5;
        g.fill(x - PADDING, y - PADDING, x + tw + PADDING, y + FONT_HEIGHT + PADDING, 0x60000000);
        int color = TextStorage.stopwatchRunning ? 0xFFFFFF55 : 0xFFAAAAAA;
        g.drawString(mc.font, sw, x, y, color, false);
    }

    private static int setPos(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx, TextStorage.Position pos) {
        TextStorage.position = pos; ModConfigNeoForge.save();
        ctx.getSource().sendSuccess(() -> Component.translatable("command.screentextmod.spos.set", pos.name().toLowerCase()), false);
        return 1;
    }

    private static int calcX(TextStorage.Position pos, int sw, int tw, int m) {
        return switch (pos) {
            case TOP_LEFT, BOTTOM_LEFT   -> m;
            case TOP_RIGHT, BOTTOM_RIGHT -> sw - tw - m;
            default                      -> (sw - tw) / 2;
        };
    }

    private static int calcY(TextStorage.Position pos, int sh, int th, int m) {
        return switch (pos) {
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> sh - th - m;
            default -> m;
        };
    }

    private static String getWorldKey(Minecraft mc) {
        if (mc.getCurrentServer() != null) {
            ServerData server = mc.getCurrentServer();
            return "server_" + server.ip.replace(":", "_");
        }
        if (mc.getSingleplayerServer() != null) {
            return "world_" + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        return "unknown";
    }
}
