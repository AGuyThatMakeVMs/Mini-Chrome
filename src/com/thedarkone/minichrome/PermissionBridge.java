package com.thedarkone.minichrome;

import android.webkit.ValueCallback;

/**
 * Guarda o callback pendente de um pedido de permissão do Android (microfone/câmera) feito em
 * nome de um site, enquanto a Activity transparente mostra o diálogo do sistema.
 */
public final class PermissionBridge {
    public interface OnDone { void onDone(); }

    private static final class Pending {
        final int id;
        final ValueCallback<boolean[]> callback;
        final OnDone onDone;
        Pending(int id, ValueCallback<boolean[]> callback, OnDone onDone) {
            this.id = id; this.callback = callback; this.onDone = onDone;
        }
    }

    private static int nextId = 1;
    private static Pending pending;

    private PermissionBridge() {}

    /** Registra um pedido; se havia outro pendente, ele é concluído como negado. */
    public static int register(ValueCallback<boolean[]> callback, OnDone onDone) {
        Pending old;
        int id;
        synchronized (PermissionBridge.class) {
            old = pending;
            id = nextId++;
            if (id <= 0) { id = 1; nextId = 2; }
            pending = new Pending(id, callback, onDone);
        }
        if (old != null) finish(old, new boolean[0]);
        return id;
    }

    /** Entrega o resultado (true = concedida). Ignora id vencido. */
    public static void deliver(int id, boolean[] granted) {
        Pending p;
        synchronized (PermissionBridge.class) {
            if (pending == null || pending.id != id) return;
            p = pending;
            pending = null;
        }
        finish(p, granted == null ? new boolean[0] : granted);
    }

    /** Conclui o pedido pendente como negado (usuário cancelou / janela fechou). */
    public static void cancelPending() {
        Pending p;
        synchronized (PermissionBridge.class) {
            p = pending;
            pending = null;
        }
        if (p != null) finish(p, new boolean[0]);
    }

    /** Conclui um pedido específico como negado. */
    public static void cancel(int id) { deliver(id, null); }

    public static boolean hasPending() {
        synchronized (PermissionBridge.class) { return pending != null; }
    }

    public static int pendingId() {
        synchronized (PermissionBridge.class) { return pending == null ? 0 : pending.id; }
    }

    private static void finish(Pending p, boolean[] granted) {
        if (p.callback != null) {
            try { p.callback.onReceiveValue(granted); } catch (Throwable ignored) {}
        }
        if (p.onDone != null) {
            try { p.onDone.onDone(); } catch (Throwable ignored) {}
        }
    }
}
