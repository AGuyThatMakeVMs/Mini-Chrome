package com.thedarkone.minichrome;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.URLUtil;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * v2.2: Transferências (downloads). Enfileira no DownloadManager, guarda o histórico em
 * Settings, acompanha o progresso (receiver de DOWNLOAD_COMPLETE + consulta ao DownloadManager)
 * e abre/remove arquivos.
 */
public final class DownloadsManager {
    private DownloadsManager() {}

    private static boolean receiverRegistered = false;
    private static BroadcastReceiver receiver;
    private static final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();

    public static void addListener(Runnable r) { if (r != null && !listeners.contains(r)) listeners.add(r); }
    public static void removeListener(Runnable r) { listeners.remove(r); }

    private static void notifyListeners() {
        for (Runnable r : listeners) {
            try { r.run(); } catch (Throwable ignored) {}
        }
    }

    /** Registra o receiver de download concluído (chamado quando o serviço abre). */
    public static void init(Context ctx) {
        if (ctx == null || receiverRegistered) return;
        try {
            receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent intent) {
                    try { refresh(c); } catch (Throwable ignored) {}
                }
            };
            IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED);
            else ctx.registerReceiver(receiver, f);
            receiverRegistered = true;
        } catch (Throwable ignored) {}
    }

    /** Cancela o registro do receiver (ao desligar o serviço). */
    public static void shutdown(Context ctx) {
        if (!receiverRegistered || ctx == null) return;
        try { ctx.unregisterReceiver(receiver); } catch (Throwable ignored) {}
        receiverRegistered = false;
        receiver = null;
        listeners.clear();
    }

    /** Enfileira o download e registra em Transferências. Devolve a entrada ou null se falhou. */
    public static Downloads.Entry enqueue(Context ctx, String url, String userAgent, String contentDisposition, String mimetype) {
        if (ctx == null || url == null || !(url.startsWith("http://") || url.startsWith("https://"))) return null;
        try {
            String name = URLUtil.guessFileName(url, contentDisposition, mimetype);
            if (name == null || name.trim().isEmpty()) name = "arquivo_" + System.currentTimeMillis();
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            if (mimetype != null && !mimetype.isEmpty()) req.setMimeType(mimetype);
            if (userAgent != null) req.addRequestHeader("User-Agent", userAgent);
            try {
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) req.addRequestHeader("Cookie", cookie);
            } catch (Throwable ignored) {}
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) return null;
            long id = dm.enqueue(req);
            Settings st = Settings.get(ctx);
            Downloads.Entry e = new Downloads.Entry(id, name, url, mimetype == null ? "" : mimetype, System.currentTimeMillis());
            st.saveDownloads(Downloads.push(st.downloads(), e));
            notifyListeners();
            return e;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Consulta o DownloadManager e atualiza progresso/status das transferências em andamento. */
    public static void refresh(Context ctx) {
        if (ctx == null) return;
        Settings st = Settings.get(ctx);
        List<Downloads.Entry> list = st.downloads();
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        boolean changed = false;
        if (dm != null) {
            for (Downloads.Entry e : list) {
                if (e == null || e.id == 0 || e.status != Downloads.STATUS_RUNNING) continue;
                Cursor c = null;
                try {
                    c = dm.query(new DownloadManager.Query().setFilterById(e.id));
                    if (c != null && c.moveToFirst()) {
                        int status = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS));
                        long done = getLong(c, DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR, e.done);
                        long total = getLong(c, DownloadManager.COLUMN_TOTAL_SIZE_BYTES, e.total);
                        int st2;
                        if (status == DownloadManager.STATUS_SUCCESSFUL) st2 = Downloads.STATUS_DONE;
                        else if (status == DownloadManager.STATUS_FAILED) st2 = Downloads.STATUS_FAILED;
                        else st2 = Downloads.STATUS_RUNNING;
                        if (Downloads.update(list, e.id, done, total, st2)) changed = true;
                    }
                } catch (Throwable ignored) {
                } finally {
                    try { if (c != null) c.close(); } catch (Throwable ignored) {}
                }
            }
        }
        if (changed) {
            st.saveDownloads(list);
            notifyListeners();
        }
    }

    private static long getLong(Cursor c, String col, long def) {
        try {
            int idx = c.getColumnIndex(col);
            if (idx < 0 || c.isNull(idx)) return def;
            return c.getLong(idx);
        } catch (Throwable t) {
            return def;
        }
    }

    /** Remove da lista (e cancela, se ainda estiver baixando). */
    public static void remove(Context ctx, long id) {
        if (ctx == null) return;
        try {
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null && id != 0) dm.remove(id);
        } catch (Throwable ignored) {}
        Settings st = Settings.get(ctx);
        st.saveDownloads(Downloads.remove(st.downloads(), id));
        notifyListeners();
    }

    /** Limpa a lista de transferências (os arquivos já baixados continuam na pasta Downloads). */
    public static void clear(Context ctx) {
        if (ctx == null) return;
        Settings.get(ctx).clearDownloads();
        notifyListeners();
    }

    /**
     * Abre o arquivo baixado. Usa o content:// do DownloadManager; se nenhum app conseguir abrir,
     * copia para cacheDir/uploads e tenta de novo pelo nosso provider.
     */
    public static boolean open(Context ctx, Downloads.Entry e) {
        if (ctx == null || e == null) return false;
        String mime = (e.mime == null || e.mime.isEmpty()) ? FileStore.mimeForName(e.name) : e.mime;
        Uri dmUri = null;
        try {
            DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm != null && e.id != 0) dmUri = dm.getUriForDownloadedFile(e.id);
        } catch (Throwable ignored) {}
        if (dmUri != null && view(ctx, dmUri, mime)) return true;
        // alternativa: cópia para o cache do app + provider próprio
        Uri local = null;
        try {
            File f = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), e.name);
            if (f.exists()) local = FileStore.copyToUploads(ctx, Uri.fromFile(f));
        } catch (Throwable ignored) {}
        if (local == null && dmUri != null) {
            try { local = FileStore.copyToUploads(ctx, dmUri); } catch (Throwable ignored) {}
        }
        if (local != null) return view(ctx, local, mime);
        return false;
    }

    private static boolean view(Context ctx, Uri uri, String mime) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, mime == null ? "*/*" : mime);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            ctx.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Abre o app/pasta de Downloads do sistema. */
    public static boolean openFolder(Context ctx) {
        if (ctx == null) return false;
        try {
            Intent i = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
