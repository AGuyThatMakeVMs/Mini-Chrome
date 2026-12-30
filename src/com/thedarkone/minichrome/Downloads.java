package com.thedarkone.minichrome;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Transferências (downloads): modelo, serialização e formatação de tamanho/data.
 * Classe pura (sem Android) para ser testada na JVM.
 */
public final class Downloads {
    private Downloads() {}

    public static final int STATUS_RUNNING = 0;
    public static final int STATUS_DONE = 1;
    public static final int STATUS_FAILED = 2;
    public static final int MAX_ENTRIES = 60;

    /** Uma transferência registrada pelo app. */
    public static final class Entry {
        public long id;          // id do DownloadManager (0 se ainda não enfileirado)
        public String name;      // nome do arquivo
        public String url;
        public String mime;
        public long total;       // tamanho total em bytes (-1 desconhecido)
        public long done;        // bytes baixados
        public long time;        // quando começou (ms)
        public int status = STATUS_RUNNING;

        public Entry() {}
        public Entry(long id, String name, String url, String mime, long time) {
            this.id = id; this.name = name; this.url = url; this.mime = mime; this.time = time;
        }
        public boolean isRunning() { return status == STATUS_RUNNING; }
        public boolean isDone() { return status == STATUS_DONE; }
        public int percent() {
            if (status == STATUS_DONE) return 100;
            if (total <= 0 || done <= 0) return 0;
            return (int) Math.max(0, Math.min(99, Math.round(done * 100.0 / total)));
        }
    }

    /** Serializa a lista para JSON (usado em SharedPreferences). */
    public static String toJson(List<Entry> list) {
        StringBuilder sb = new StringBuilder("[");
        if (list != null) {
            boolean first = true;
            for (Entry e : list) {
                if (e == null) continue;
                if (!first) sb.append(',');
                first = false;
                sb.append('{')
                  .append("\"id\":").append(e.id).append(',')
                  .append("\"name\":").append(MiniJson.quote(e.name == null ? "" : e.name)).append(',')
                  .append("\"url\":").append(MiniJson.quote(e.url == null ? "" : e.url)).append(',')
                  .append("\"mime\":").append(MiniJson.quote(e.mime == null ? "" : e.mime)).append(',')
                  .append("\"total\":").append(e.total).append(',')
                  .append("\"done\":").append(e.done).append(',')
                  .append("\"time\":").append(e.time).append(',')
                  .append("\"status\":").append(e.status)
                  .append('}');
            }
        }
        return sb.append(']').toString();
    }

    /** Lê a lista do JSON. Devolve lista vazia se inválido. */
    public static List<Entry> fromJson(String json) {
        List<Entry> out = new ArrayList<>();
        for (String obj : MiniJson.splitObjectArray(json)) {
            java.util.Map<String, String> m = MiniJson.parseFlatObject(obj);
            if (m.isEmpty()) continue;
            Entry e = new Entry();
            e.id = MiniJson.toLong(m.get("id"), 0);
            e.name = m.get("name") == null ? "" : m.get("name");
            e.url = m.get("url") == null ? "" : m.get("url");
            e.mime = m.get("mime") == null ? "" : m.get("mime");
            e.total = MiniJson.toLong(m.get("total"), -1);
            e.done = MiniJson.toLong(m.get("done"), 0);
            e.time = MiniJson.toLong(m.get("time"), 0);
            e.status = (int) MiniJson.toLong(m.get("status"), STATUS_RUNNING);
            if (!e.name.isEmpty() || e.id != 0) out.add(e);
        }
        return out;
    }

    /** Insere no topo (mais recente primeiro), sem repetir id e cortando no limite. */
    public static List<Entry> push(List<Entry> list, Entry e) {
        List<Entry> out = new ArrayList<>();
        if (e != null) out.add(e);
        if (list != null) {
            for (Entry x : list) {
                if (x == null) continue;
                if (e != null && x.id != 0 && x.id == e.id) continue;
                out.add(x);
                if (out.size() >= MAX_ENTRIES) break;
            }
        }
        return out;
    }

    /** Remove pelo id. */
    public static List<Entry> remove(List<Entry> list, long id) {
        List<Entry> out = new ArrayList<>();
        if (list != null) for (Entry x : list) if (x != null && x.id != id) out.add(x);
        return out;
    }

    /** Acha a entrada pelo id (ou null). */
    public static Entry find(List<Entry> list, long id) {
        if (list != null) for (Entry x : list) if (x != null && x.id == id) return x;
        return null;
    }

    /** Atualiza tamanho/status de uma entrada; devolve true se mudou algo. */
    public static boolean update(List<Entry> list, long id, long done, long total, int status) {
        Entry e = find(list, id);
        if (e == null) return false;
        boolean changed = e.done != done || e.total != total || e.status != status;
        e.done = done;
        if (total > 0) e.total = total;
        e.status = status;
        return changed;
    }

    /** Tamanho legível: "0 B", "512 B", "1,5 KB", "12,3 MB", "1,1 GB". */
    public static String formatSize(long bytes) {
        if (bytes < 0) return "";
        if (bytes < 1024) return bytes + " B";
        double v = bytes / 1024.0;
        String unit = "KB";
        if (v >= 1024) { v /= 1024.0; unit = "MB"; }
        if (v >= 1024) { v /= 1024.0; unit = "GB"; }
        if (v >= 100) return String.format(Locale.US, "%.0f %s", v, unit).replace('.', ',');
        return String.format(Locale.US, "%.1f %s", v, unit).replace('.', ',');
    }

    /** Data curta: "30/12 13:05" (ou "30/12/25 13:05" se não for do ano atual). */
    public static String formatDate(long time) {
        if (time <= 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
        return f.format(new Date(time));
    }
}
