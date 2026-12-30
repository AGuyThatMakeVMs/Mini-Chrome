package com.thedarkone.minichrome;

import android.net.Uri;
import android.webkit.ValueCallback;

/**
 * Guarda o callback pendente do seletor de arquivos (WebChromeClient.onShowFileChooser) para que
 * ele não seja perdido enquanto a Activity do seletor está aberta. Tudo na thread principal.
 */
public final class FileChooserBridge {
    public interface OnDone { void onDone(); }

    private static final class Pending {
        final int id;
        final ValueCallback<Uri[]> callback;
        final OnDone onDone;
        Pending(int id, ValueCallback<Uri[]> callback, OnDone onDone) {
            this.id = id; this.callback = callback; this.onDone = onDone;
        }
    }

    private static int nextId = 1;
    private static Pending pending;

    private FileChooserBridge() {}

    /** Registra um novo pedido; se havia outro pendente, ele é cancelado com null. */
    public static int register(ValueCallback<Uri[]> callback, OnDone onDone) {
        Pending old;
        int id;
        synchronized (FileChooserBridge.class) {
            old = pending;
            id = nextId++;
            if (id <= 0) { id = 1; nextId = 2; }
            pending = new Pending(id, callback, onDone);
        }
        if (old != null) finish(old, null);
        return id;
    }

    /** Entrega os arquivos escolhidos (ou null se cancelado). Ignora id vencido. */
    public static void deliver(int id, Uri[] uris) {
        Pending p;
        synchronized (FileChooserBridge.class) {
            if (pending == null || pending.id != id) return;
            p = pending;
            pending = null;
        }
        finish(p, uris);
    }

    public static void cancel(int id) { deliver(id, null); }

    /** Cancela qualquer pedido pendente (ex.: janela fechada). */
    public static void cancelPending() {
        Pending p;
        synchronized (FileChooserBridge.class) {
            p = pending;
            pending = null;
        }
        if (p != null) finish(p, null);
    }

    public static boolean hasPending() {
        synchronized (FileChooserBridge.class) { return pending != null; }
    }

    public static int pendingId() {
        synchronized (FileChooserBridge.class) { return pending == null ? 0 : pending.id; }
    }

    private static void finish(Pending p, Uri[] uris) {
        if (p.callback != null) {
            try { p.callback.onReceiveValue(uris); } catch (Throwable ignored) {}
        }
        if (p.onDone != null) {
            try { p.onDone.onDone(); } catch (Throwable ignored) {}
        }
    }
}
