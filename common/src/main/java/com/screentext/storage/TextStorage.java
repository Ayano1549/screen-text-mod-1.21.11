package com.screentext.storage;

import java.util.LinkedHashMap;
import java.util.Map;

public class TextStorage {
    public static String displayText = "";
    public static final int MAX_LENGTH = 100;
    public static int textColor = 0xFFFFFFFF;

    public static final Map<String, Integer> NAMED_COLORS = new LinkedHashMap<>() {{
        put("white",  0xFFFFFF); put("red",    0xFF5555); put("green",  0x55FF55);
        put("blue",   0x5555FF); put("yellow", 0xFFFF55); put("cyan",   0x55FFFF);
        put("pink",   0xFF55FF); put("orange", 0xFFAA00); put("gray",   0xAAAAAA);
        put("black",  0x000000); put("gold",   0xFFD700); put("purple", 0xAA00AA);
    }};

    public static boolean showBackground = true;
    public static final int BACKGROUND_COLOR = 0x60000000;
    public static float textScale = 1.0f;

    public enum Position { TOP_CENTER, TOP_LEFT, TOP_RIGHT, BOTTOM_CENTER, BOTTOM_LEFT, BOTTOM_RIGHT }
    public static Position position = Position.TOP_CENTER;

    public static long timerEndMs = -1;
    public static boolean showCountdown = false;

    // ─── Секундомер ──────────────────────────────────────
    public static boolean stopwatchRunning = false;
    public static long stopwatchStartMs = 0;
    /** Замороженное время при остановке — показывается пока не сбросят */
    public static long stopwatchFrozenMs = 0;

    // ─── Текст ───────────────────────────────────────────
    public static void setText(String text) {
        if (text == null || text.isBlank()) displayText = "";
        else if (text.length() > MAX_LENGTH) displayText = text.substring(0, MAX_LENGTH);
        else displayText = text;
        timerEndMs = -1;
    }

    public static void setText(String text, int seconds, boolean countdown) {
        setText(text);
        if (seconds > 0) { timerEndMs = System.currentTimeMillis() + seconds * 1000L; showCountdown = countdown; }
    }

    public static void clear() { displayText = ""; timerEndMs = -1; showCountdown = false; }
    public static boolean hasText() { return !displayText.isEmpty(); }

    public static void tickTimer() {
        if (timerEndMs > 0 && System.currentTimeMillis() >= timerEndMs) clear();
    }

    public static int getSecondsLeft() {
        if (timerEndMs <= 0) return 0;
        return (int) Math.max(0, (timerEndMs - System.currentTimeMillis() + 999) / 1000);
    }

    // ─── Секундомер ──────────────────────────────────────

    public static void startStopwatch() {
        if (stopwatchFrozenMs > 0 && !stopwatchRunning) {
            // Продолжаем с места остановки
            stopwatchStartMs = System.currentTimeMillis() - stopwatchFrozenMs;
        } else {
            // Новый старт
            stopwatchStartMs = System.currentTimeMillis();
            stopwatchFrozenMs = 0;
        }
        stopwatchRunning = true;
    }

    public static void stopStopwatch() {
        if (stopwatchRunning) {
            // Сохраняем время — оно останется на экране
            stopwatchFrozenMs = System.currentTimeMillis() - stopwatchStartMs;
            stopwatchRunning = false;
        }
    }

    public static void resetStopwatch() {
        stopwatchRunning = false;
        stopwatchStartMs = 0;
        stopwatchFrozenMs = 0;
    }

    /** Показывать ли секундомер на экране (работает или остановлен с временем) */
    public static boolean hasStopwatch() {
        return stopwatchRunning || stopwatchFrozenMs > 0;
    }

    public static String getStopwatchString() {
        long e = stopwatchRunning
            ? System.currentTimeMillis() - stopwatchStartMs
            : stopwatchFrozenMs; // замороженное время если остановлен
        return String.format("%02d:%02d.%d", e/60000, (e%60000)/1000, (e%1000)/100);
    }
}
