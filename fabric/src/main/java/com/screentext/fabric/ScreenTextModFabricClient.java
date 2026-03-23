package com.screentext.fabric;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.screentext.fabric.config.ModConfig;
import com.screentext.storage.TextStorage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class ScreenTextModFabricClient implements ClientModInitializer {

    private static final int FONT_HEIGHT = 9;
    private static final int PADDING = 3;

    // Храним был ли секундомер запущен до паузы
    private static boolean wasRunningBeforePause = false;

    @Override
    public void onInitializeClient() {
        // Загружаем глобальный конфиг при старте
        ModConfig.loadGlobal();

        // Сохраняем при закрытии игры
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> ModConfig.save());

        // Входим в мир
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            client.execute(() -> {
                String worldKey = getWorldKey(client);
                ModConfig.onWorldJoin(worldKey);
            });
        });

        // Выходим из мира
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ModConfig.onWorldLeave();
        });

        // Пауза — следим за состоянием экрана каждый тик
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean isPaused = client.screen instanceof PauseScreen;
            if (isPaused && TextStorage.stopwatchRunning) {
                wasRunningBeforePause = true;
                TextStorage.stopStopwatch();
            } else if (!isPaused && wasRunningBeforePause) {
                wasRunningBeforePause = false;
                TextStorage.startStopwatch();
            }
        });

        // Регистрируем команды
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {

            // /stext
            dispatcher.register(ClientCommandManager.literal("stext")
                .then(ClientCommandManager.argument("text", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        TextStorage.setText(StringArgumentType.getString(ctx, "text"));
                        ModConfig.save();
                        ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.stext.set", TextStorage.displayText));
                        return 1;
                    }))
                .executes(ctx -> {
                    TextStorage.clear();
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.stext.cleared"));
                    return 1;
                }));

            // /stimer
            dispatcher.register(ClientCommandManager.literal("stimer")
                .then(ClientCommandManager.literal("off").executes(ctx -> {
                    TextStorage.timerEndMs = -1; TextStorage.showCountdown = false;
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.stimer.off"));
                    return 1;
                }))
                .then(ClientCommandManager.argument("seconds", IntegerArgumentType.integer(1, 3600))
                    .then(ClientCommandManager.literal("countdown").executes(ctx -> {
                        int s = IntegerArgumentType.getInteger(ctx, "seconds");
                        TextStorage.setText(TextStorage.displayText, s, true);
                        ModConfig.save();
                        ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.stimer.set_countdown", s));
                        return 1;
                    }))
                    .executes(ctx -> {
                        int s = IntegerArgumentType.getInteger(ctx, "seconds");
                        TextStorage.setText(TextStorage.displayText, s, false);
                        ModConfig.save();
                        ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.stimer.set", s));
                        return 1;
                    })));

            // /scolor
            dispatcher.register(ClientCommandManager.literal("scolor")
                .then(ClientCommandManager.literal("reset").executes(ctx -> {
                    TextStorage.textColor = 0xFFFFFFFF;
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.scolor.reset"));
                    return 1;
                }))
                .then(ClientCommandManager.argument("color", StringArgumentType.word()).executes(ctx -> {
                    String input = StringArgumentType.getString(ctx, "color").toLowerCase();
                    if (TextStorage.NAMED_COLORS.containsKey(input)) {
                        TextStorage.textColor = TextStorage.NAMED_COLORS.get(input) | 0xFF000000;
                        ModConfig.save();
                        ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.scolor.set", input));
                    } else {
                        try {
                            TextStorage.textColor = (int) Long.parseLong(input.replace("#",""), 16) | 0xFF000000;
                            ModConfig.save();
                            ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.scolor.set", "#" + input.toUpperCase()));
                        } catch (NumberFormatException e) {
                            ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.scolor.invalid"));
                        }
                    }
                    return 1;
                })));

            // /spos
            dispatcher.register(ClientCommandManager.literal("spos")
                .then(ClientCommandManager.literal("top_center").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_CENTER)))
                .then(ClientCommandManager.literal("top_left").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_LEFT)))
                .then(ClientCommandManager.literal("top_right").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.TOP_RIGHT)))
                .then(ClientCommandManager.literal("bottom_center").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_CENTER)))
                .then(ClientCommandManager.literal("bottom_left").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_LEFT)))
                .then(ClientCommandManager.literal("bottom_right").executes(ctx -> setPos(ctx.getSource(), TextStorage.Position.BOTTOM_RIGHT))));

            // /ssize
            dispatcher.register(ClientCommandManager.literal("ssize")
                .then(ClientCommandManager.argument("scale", FloatArgumentType.floatArg(0.5f, 5.0f)).executes(ctx -> {
                    TextStorage.textScale = FloatArgumentType.getFloat(ctx, "scale");
                    ModConfig.save();
                    float s = TextStorage.textScale;
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.ssize.set", s));
                    return 1;
                }))
                .then(ClientCommandManager.literal("reset").executes(ctx -> {
                    TextStorage.textScale = 1.0f;
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.ssize.reset"));
                    return 1;
                })));

            // /sbg
            dispatcher.register(ClientCommandManager.literal("sbg")
                .then(ClientCommandManager.literal("on").executes(ctx -> {
                    TextStorage.showBackground = true;
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.sbg.on"));
                    return 1;
                }))
                .then(ClientCommandManager.literal("off").executes(ctx -> {
                    TextStorage.showBackground = false;
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.sbg.off"));
                    return 1;
                })));

            // /swatch
            dispatcher.register(ClientCommandManager.literal("swatch")
                .then(ClientCommandManager.literal("start").executes(ctx -> {
                    TextStorage.startStopwatch();
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.swatch.start"));
                    return 1;
                }))
                .then(ClientCommandManager.literal("stop").executes(ctx -> {
                    TextStorage.stopStopwatch();
                    ModConfig.save();
                    String time = TextStorage.getStopwatchString();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.swatch.stop", time));
                    return 1;
                }))
                .then(ClientCommandManager.literal("reset").executes(ctx -> {
                    TextStorage.resetStopwatch();
                    ModConfig.save();
                    ctx.getSource().sendFeedback(Component.translatable("command.screentextmod.swatch.reset"));
                    return 1;
                })));

            // /ssave
            dispatcher.register(ClientCommandManager.literal("ssave")
                .then(ClientCommandManager.literal("text")
                    .then(ClientCommandManager.argument("value", BoolArgumentType.bool())
                        .executes(ctx -> {
                            boolean v = BoolArgumentType.getBool(ctx, "value");
                            ModConfig.setSaveText(v);
                            ctx.getSource().sendFeedback(Component.translatable(
                                v ? "command.screentextmod.ssave.on" : "command.screentextmod.ssave.off", "text"));
                            return 1;
                        })))
                .then(ClientCommandManager.literal("stopwatch")
                    .then(ClientCommandManager.argument("value", BoolArgumentType.bool())
                        .executes(ctx -> {
                            boolean v = BoolArgumentType.getBool(ctx, "value");
                            ModConfig.setSaveStopwatch(v);
                            ctx.getSource().sendFeedback(Component.translatable(
                                v ? "command.screentextmod.ssave.on" : "command.screentextmod.ssave.off", "stopwatch"));
                            return 1;
                        })))
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(Component.literal(
                        "§aSave text: §f" + ModConfig.isSaveText() +
                        " §a| Save stopwatch: §f" + ModConfig.isSaveStopwatch()));
                    return 1;
                }));
        });

        // HUD рендер
        HudRenderCallback.EVENT.register((guiGraphics, tickDelta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null) return;
            TextStorage.tickTimer();
            renderText(guiGraphics, mc);
            renderStopwatch(guiGraphics, mc);
        });
    }

    private void renderText(GuiGraphics g, Minecraft mc) {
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
            ? TextStorage.textColor | 0xFF000000
            : TextStorage.textColor;

        g.drawString(mc.font, text, 0, 0, argbColor, false);
        g.pose().popMatrix();
    }

    private void renderStopwatch(GuiGraphics g, Minecraft mc) {
        if (!TextStorage.hasStopwatch()) return;
        String sw = (TextStorage.stopwatchRunning ? "⏱ " : "⏸ ") + TextStorage.getStopwatchString();
        int screenW = mc.getWindow().getGuiScaledWidth();
        int tw = mc.font.width(sw);
        int x = screenW - tw - 5, y = 5;
        g.fill(x - PADDING, y - PADDING, x + tw + PADDING, y + FONT_HEIGHT + PADDING, 0x60000000);
        int color = TextStorage.stopwatchRunning ? 0xFFFFFF55 : 0xFFAAAAAA;
        g.drawString(mc.font, sw, x, y, color, false);
    }

    private int setPos(FabricClientCommandSource src, TextStorage.Position pos) {
        TextStorage.position = pos;
        ModConfig.save();
        src.sendFeedback(Component.translatable("command.screentextmod.spos.set", pos.name().toLowerCase()));
        return 1;
    }

    private int calcX(TextStorage.Position pos, int sw, int tw, int m) {
        return switch (pos) {
            case TOP_LEFT, BOTTOM_LEFT   -> m;
            case TOP_RIGHT, BOTTOM_RIGHT -> sw - tw - m;
            default                      -> (sw - tw) / 2;
        };
    }

    private int calcY(TextStorage.Position pos, int sh, int th, int m) {
        return switch (pos) {
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> sh - th - m;
            default -> m;
        };
    }

    /**
     * Определяем ключ мира:
     * — одиночная игра: имя папки мира
     * — мультиплеер: IP сервера
     */
    private String getWorldKey(Minecraft mc) {
        // Мультиплеер
        if (mc.getCurrentServer() != null) {
            ServerData server = mc.getCurrentServer();
            return "server_" + server.ip.replace(":", "_");
        }
        // Одиночная игра
        if (mc.getSingleplayerServer() != null) {
            return "world_" + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        return "unknown";
    }
}