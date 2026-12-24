package com.urbanonorte.autoaceite;

import android.os.Handler;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public final class BotState {
    public interface StateListener {
        void onStateChanged();
    }

    private static final int MAX_LOGS = 25;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final CopyOnWriteArrayList<StateListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ArrayDeque<String> LOGS = new ArrayDeque<>();
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault());

    public static volatile boolean accessibilityConnected = false;
    public static volatile boolean capturing = false;
    public static volatile boolean armed = true;
    public static volatile boolean calibrating = false;
    public static volatile boolean captureContentVisible = true;
    public static volatile boolean wizardInProgress = false;

    public static volatile String activePackage = "";
    public static volatile int acceptedCount = 0;
    public static volatile int skippedCount = 0;
    public static volatile long lastActionMs = 0L;
    public static volatile String lastSummary = "Aguardando nova corrida...";

    private BotState() {}

    public static void addListener(StateListener listener) {
        if (listener != null) {
            LISTENERS.addIfAbsent(listener);
        }
    }

    public static void removeListener(StateListener listener) {
        if (listener != null) {
            LISTENERS.remove(listener);
        }
    }

    public static void addLog(String message) {
        String ts;
        synchronized (TIME_FMT) {
            ts = TIME_FMT.format(new Date());
        }
        String entry = "[" + ts + "] " + message;
        synchronized (LOGS) {
            LOGS.addFirst(entry);
            while (LOGS.size() > MAX_LOGS) {
                LOGS.removeLast();
            }
        }
        notifyChanged();
    }

    public static List<String> getLogsSnapshot() {
        synchronized (LOGS) {
            return new ArrayList<>(LOGS);
        }
    }

    public static void clearLogs() {
        synchronized (LOGS) {
            LOGS.clear();
        }
        notifyChanged();
    }

    public static void notifyChanged() {
        MAIN_HANDLER.post(() -> {
            for (StateListener listener : LISTENERS) {
                listener.onStateChanged();
            }
        });
    }
}
