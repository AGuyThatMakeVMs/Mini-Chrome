package com.thedarkone.minichrome;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * v2.3: trabalho leve em segundo plano num pool único e limitado (3 threads daemon).
 * Antes cada consulta de sugestões criava uma Thread nova; agora todas reutilizam estas.
 */
public final class Bg {
    private Bg() {}

    private static final ExecutorService IO = Executors.newFixedThreadPool(3, new ThreadFactory() {
        private int n = 0;
        @Override public synchronized Thread newThread(Runnable r) {
            Thread t = new Thread(r, "mc-bg-" + (++n));
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        }
    });
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Roda a tarefa fora da thread principal (nunca na thread chamadora). */
    public static void io(Runnable r) {
        if (r == null) return;
        try { IO.execute(r); } catch (Throwable t) { r.run(); }
    }

    /** Roda a tarefa na thread principal (agora se já estiver nela). */
    public static void main(Runnable r) {
        if (r == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else MAIN.post(r);
    }

    /** Agenda na thread principal (sempre posta). */
    public static void post(Runnable r) {
        if (r != null) MAIN.post(r);
    }
}
