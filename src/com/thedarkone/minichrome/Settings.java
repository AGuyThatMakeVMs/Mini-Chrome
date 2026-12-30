package com.thedarkone.minichrome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Preferências do app: tema, idioma, primeiro acesso, página inicial, janela, favoritos e sessão. */
public final class Settings {
    private static final String P = "mini_chrome";
    private static Settings inst;

    public static final int[] ACCENTS = {
            0xFF35E0C2, 0xFF9B6CFF, 0xFFFF4FA3, 0xFFFF9A3C,
            0xFF4CD964, 0xFFFF4D5E, 0xFF3B9CFF, 0xFFFFC93C
    };

    public interface Listener { void onSettingsChanged(); }

    private final SharedPreferences sp;
    private final Context app;
    private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Settings(Context c) {
        app = c.getApplicationContext();
        sp = app.getSharedPreferences(P, Context.MODE_PRIVATE);
    }

    public static synchronized Settings get(Context c) {
        Context app = c.getApplicationContext();
        if (inst == null || inst.app != app) inst = new Settings(c);
        return inst;
    }
    /** Descarta a instância em cache (usado nos testes quando as preferências são trocadas). */
    public static synchronized void reload() { inst = null; }

    public void addListener(Listener l) { if (l != null && !listeners.contains(l)) listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    private void changed() {
        sp.edit().putInt("version", sp.getInt("version", 0) + 1).apply();
        main.post(new Runnable() {
            @Override public void run() {
                for (Listener l : listeners) l.onSettingsChanged();
            }
        });
    }

    public int version() { return sp.getInt("version", 0); }

    // ---- Aparência ----
    public boolean dark() { return sp.getBoolean("dark", true); }
    public void setDark(boolean v) { sp.edit().putBoolean("dark", v).apply(); changed(); }

    public int accentIndex() { return clamp(sp.getInt("accent", 0), 0, ACCENTS.length - 1); }
    public void setAccentIndex(int v) { sp.edit().putInt("accent", clamp(v, 0, ACCENTS.length - 1)).apply(); changed(); }

    public int panelOpacity() { return clamp(sp.getInt("panel_opacity", 94), 35, 100); }
    public void setPanelOpacity(int v) { sp.edit().putInt("panel_opacity", clamp(v, 35, 100)).apply(); changed(); }

    /** 0 pequeno, 1 normal, 2 grande. */
    public int textSize() { return clamp(sp.getInt("text_size", 1), 0, 2); }
    public void setTextSize(int v) { sp.edit().putInt("text_size", clamp(v, 0, 2)).apply(); changed(); }

    // ---- Idioma, primeiro acesso e página inicial ----

    /** Código do idioma escolhido ("pt", "en", "es") ou "" se ainda não escolhido. */
    public String language() { return sp.getString("lang", ""); }
    public void setLanguage(String code) {
        sp.edit().putString("lang", L.normalize(code)).apply();
        changed();
    }

    /** true depois que o usuário passou pela escolha de idioma e pela configuração rápida. */
    public boolean onboarded() { return sp.getBoolean("onboarded", false); }
    public void setOnboarded(boolean v) { sp.edit().putBoolean("onboarded", v).apply(); }

    /** Página que abre com a janela do navegador (botão Iniciar, início e novas abas). */
    public String homePage() {
        String h = sp.getString("home_url", "");
        return (h == null || h.trim().isEmpty()) ? AddressBar.HOME : h.trim();
    }
    public void setHomePage(String url) {
        String u = (url == null || url.trim().isEmpty()) ? AddressBar.HOME : url.trim();
        sp.edit().putString("home_url", u).apply();
        changed();
    }

    // ---- Favoritos (estrela da barra de endereço) ----

    /** Lista de favoritos como pares {título, url}. */
    public List<String[]> bookmarks() {
        List<String[]> out = new ArrayList<>();
        String raw = sp.getString("bookmarks", "");
        if (raw == null || raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            if (line.isEmpty()) continue;
            int tab = line.indexOf('\t');
            if (tab < 0) out.add(new String[]{"", line});
            else out.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
        }
        return out;
    }

    private void saveBookmarks(List<String[]> list) {
        StringBuilder sb = new StringBuilder();
        for (String[] b : list) {
            if (sb.length() > 0) sb.append('\n');
            String t = b[0] == null ? "" : b[0].replace('\t', ' ').replace('\n', ' ');
            String u = b[1] == null ? "" : b[1].replace('\n', ' ');
            sb.append(t).append('\t').append(u);
        }
        sp.edit().putString("bookmarks", sb.toString()).apply();
        changed();
    }

    public boolean isBookmarked(String url) {
        if (url == null || url.isEmpty()) return false;
        String n = normUrl(url);
        for (String[] b : bookmarks()) if (normUrl(b[1]).equals(n)) return true;
        return false;
    }

    /** Adiciona ou remove o favorito. Devolve true se foi adicionado. */
    public boolean toggleBookmark(String title, String url) {
        if (url == null || url.trim().isEmpty()) return false;
        List<String[]> list = bookmarks();
        String n = normUrl(url);
        for (int i = 0; i < list.size(); i++) {
            if (normUrl(list.get(i)[1]).equals(n)) {
                list.remove(i);
                saveBookmarks(list);
                return false;
            }
        }
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) t = AddressBar.host(url);
        list.add(new String[]{t, url.trim()});
        saveBookmarks(list);
        return true;
    }

    public void removeBookmark(String url) {
        if (url == null) return;
        List<String[]> list = bookmarks();
        String n = normUrl(url);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (normUrl(list.get(i)[1]).equals(n)) list.remove(i);
        }
        saveBookmarks(list);
    }

    public void clearBookmarks() {
        sp.edit().remove("bookmarks").apply();
        changed();
    }

    private static String normUrl(String u) {
        String s = u == null ? "" : u.trim().toLowerCase();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---- Janela do navegador ----

    /** Geometria salva da janela (modo normal). Retorna false se nunca foi salva. */
    public boolean hasBrowserGeometry() {
        return sp.getInt("br_w", 0) > 0 && sp.getInt("br_h", 0) > 0;
    }
    public int browserX() { return sp.getInt("br_x", 0); }
    public int browserY() { return sp.getInt("br_y", 0); }
    public int browserW() { return sp.getInt("br_w", 0); }
    public int browserH() { return sp.getInt("br_h", 0); }
    public boolean browserMaximized() { return sp.getBoolean("br_max", false); }
    public void saveBrowserGeometry(int x, int y, int w, int h, boolean maximized) {
        sp.edit().putInt("br_x", x).putInt("br_y", y).putInt("br_w", w).putInt("br_h", h)
                .putBoolean("br_max", maximized).apply();
    }

    /** Posição da barrinha (modo minimizado). */
    public int miniX() { return sp.getInt("mini_x", -1); }
    public int miniY() { return sp.getInt("mini_y", -1); }
    public void setMiniPos(int x, int y) {
        sp.edit().putInt("mini_x", x).putInt("mini_y", y).apply();
    }

    /** Posição da barrinha de cada janela (v2.2, várias janelas). Índice 0 usa as chaves antigas. */
    public int miniX(int index) { return index <= 0 ? miniX() : sp.getInt("mini_x_" + index, -1); }
    public int miniY(int index) { return index <= 0 ? miniY() : sp.getInt("mini_y_" + index, -1); }
    public void setMiniPos(int index, int x, int y) {
        if (index <= 0) { setMiniPos(x, y); return; }
        sp.edit().putInt("mini_x_" + index, x).putInt("mini_y_" + index, y).apply();
    }

    /** Abas abertas, para reabrir o navegador do jeito que estava. */
    public void saveBrowserSession(List<String> urls, int activeIndex) {
        saveWindowSession(0, urls, activeIndex);
    }
    public void clearBrowserSession() {
        clearWindowSessions();
    }

    /** v2.2: sessão de cada janela (índice 0 = janela principal, chave antiga "br_session"). */
    private static String sessionKey(int index) { return index <= 0 ? "br_session" : "br_session_" + index; }
    public void saveWindowSession(int index, List<String> urls, int activeIndex) {
        int i = Math.max(0, index);
        StringBuilder sb = new StringBuilder();
        sb.append(Math.max(0, activeIndex));
        for (String u : urls) {
            if (u == null) u = "";
            sb.append('\n').append(u.replace('\n', ' '));
        }
        int count = Math.max(windowCount(), i + 1);
        sp.edit().putString(sessionKey(i), sb.toString()).putInt("br_window_count", count).apply();
    }
    public String[] loadWindowSession(int index) {
        String s = sp.getString(sessionKey(Math.max(0, index)), "");
        if (s == null || s.isEmpty()) return null;
        String[] parts = s.split("\n", -1);
        if (parts.length < 2) return null;
        return parts;
    }
    /** Quantas janelas existiam na última sessão (0 = nenhuma). */
    public int windowCount() { return sp.getInt("br_window_count", 0); }
    public void clearWindowSessions() {
        SharedPreferences.Editor ed = sp.edit();
        ed.remove("br_session").remove("br_window_count");
        for (int i = 1; i < 8; i++) ed.remove("br_session_" + i);
        ed.apply();
    }

    // ---- v2.2: histórico de pesquisa (sugestões da barra de endereço) ----

    // v2.3: cache em memória do JSON já interpretado (evita reparsear a cada tecla/atualização)
    private String histRaw;
    private List<String> histCache;
    private String dlRaw;
    private List<Downloads.Entry> dlCache;

    public List<String> searchHistory() {
        String raw = sp.getString("search_history", "");
        if (histCache != null && raw.equals(histRaw)) return new ArrayList<>(histCache);
        List<String> parsed = MiniJson.parseStringArray(raw);
        histRaw = raw;
        histCache = parsed;
        return new ArrayList<>(parsed);
    }
    private void saveSearchHistory(List<String> list) {
        String json = MiniJson.encodeArray(list);
        sp.edit().putString("search_history", json).apply();
        histRaw = json;
        histCache = new ArrayList<>(list);
    }
    public void addSearchHistory(String query) {
        if (query == null || query.trim().isEmpty()) return;
        saveSearchHistory(Suggestions.pushHistory(searchHistory(), query));
    }
    public void removeSearchHistory(String query) {
        saveSearchHistory(Suggestions.removeHistory(searchHistory(), query));
    }
    public void clearSearchHistory() {
        sp.edit().remove("search_history").apply();
        histRaw = "";
        histCache = new ArrayList<>();
    }

    // ---- v2.2: transferências (downloads) ----

    public List<Downloads.Entry> downloads() {
        String raw = sp.getString("downloads", "");
        if (dlCache != null && raw.equals(dlRaw)) return new ArrayList<>(dlCache);
        List<Downloads.Entry> parsed = Downloads.fromJson(raw);
        dlRaw = raw;
        dlCache = parsed;
        return new ArrayList<>(parsed);
    }
    public void saveDownloads(List<Downloads.Entry> list) {
        String json = Downloads.toJson(list);
        sp.edit().putString("downloads", json).apply();
        dlRaw = json;
        dlCache = list == null ? new ArrayList<>() : new ArrayList<>(list);
    }
    public void clearDownloads() {
        sp.edit().remove("downloads").apply();
        dlRaw = "";
        dlCache = new ArrayList<>();
    }

    // ---- Diagnóstico oculto do controle ----

    /** Mostra uma janelinha com os eventos de controle recebidos (ativado por 7 toques na versão). */
    public boolean diagGamepad() { return sp.getBoolean("diag_gamepad", false); }
    public void setDiagGamepad(boolean v) {
        sp.edit().putBoolean("diag_gamepad", v).apply();
        changed();
    }

    /** Retorna [índiceAtivo, url1, url2, ...] ou null se não houver sessão salva. */
    public String[] loadBrowserSession() {
        return loadWindowSession(0);
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
