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

/**
 * Estado global em memoria com canais 100% separados entre:
 * - REAL (app Urbano Norte - Motorista)
 * - SIMULACAO (SimulatorActivity)
 * Nunca mistura contadores, ultimo evento ou historico entre os dois.
 */
public final class BotState {
    public interface StateListener {
        void onStateChanged();
    }

    private static final int MAX_LOGS = 30;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final CopyOnWriteArrayList<StateListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final ArrayDeque<String> REAL_LOGS = new ArrayDeque<>();
    private static final ArrayDeque<String> SIM_LOGS = new ArrayDeque<>();
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault());

    public static volatile boolean accessibilityConnected = false;
    public static volatile boolean capturing = false;
    public static volatile boolean armed = true;
    public static volatile boolean calibrating = false;
    public static volatile boolean captureContentVisible = true;
    public static volatile boolean wizardInProgress = false;
    public static volatile boolean splashShownOnce = false;

    public static volatile String activePackage = "";
    public static volatile long captureStartedAtMs = 0L;

    // Canal REAL (Urbano Norte)
    public static volatile int realAcceptedCount = 0;
    public static volatile int realSkippedCount = 0;
    public static volatile long realLastActionMs = 0L;
    public static volatile String realLastSummary = "Aguardando corrida no Urbano Norte...";

    // Canal SIMULACAO (Testes)
    public static volatile int simAcceptedCount = 0;
    public static volatile int simSkippedCount = 0;
    public static volatile long simLastActionMs = 0L;
    public static volatile String simLastSummary = "Nenhuma simulação executada ainda.";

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

    /** Logs gerais do sistema / app real vao para o canal REAL. */
    public static void addLog(String message) {
        addChannelLog(false, message);
    }

    /** Logs exclusivos da simulacao vao apenas para o canal SIM. */
    public static void addSimLog(String message) {
        addChannelLog(true, message);
    }

    public static void addChannelLog(boolean isSimulation, String message) {
        String ts;
        synchronized (TIME_FMT) {
            ts = TIME_FMT.format(new Date());
        }
        String entry = "[" + ts + "] " + message;
        ArrayDeque<String> target = isSimulation ? SIM_LOGS : REAL_LOGS;
        synchronized (target) {
            target.addFirst(entry);
            while (target.size() > MAX_LOGS) {
                target.removeLast();
            }
        }
        notifyChanged();
    }

    public static void recordAccepted(boolean isSimulation, String summary) {
        if (isSimulation) {
            simAcceptedCount++;
            simLastActionMs = System.currentTimeMillis();
            simLastSummary = summary;
            addSimLog(summary);
        } else {
            realAcceptedCount++;
            realLastActionMs = System.currentTimeMillis();
            realLastSummary = summary;
            addLog(summary);
        }
    }

    public static void recordSkipped(boolean isSimulation, String summary) {
        if (isSimulation) {
            simSkippedCount++;
            simLastSummary = summary;
            addSimLog(summary);
        } else {
            realSkippedCount++;
            realLastSummary = summary;
            addLog(summary);
        }
    }

    public static List<String> getLogsSnapshot(boolean isSimulation) {
        ArrayDeque<String> target = isSimulation ? SIM_LOGS : REAL_LOGS;
        synchronized (target) {
            return new ArrayList<>(target);
        }
    }

    public static void clearChannel(boolean isSimulation) {
        if (isSimulation) {
            synchronized (SIM_LOGS) {
                SIM_LOGS.clear();
            }
            simAcceptedCount = 0;
            simSkippedCount = 0;
            simLastActionMs = 0L;
            simLastSummary = "Nenhuma simulação executada ainda.";
        } else {
            synchronized (REAL_LOGS) {
                REAL_LOGS.clear();
            }
            realAcceptedCount = 0;
            realSkippedCount = 0;
            realLastActionMs = 0L;
            realLastSummary = "Aguardando corrida no Urbano Norte...";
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
