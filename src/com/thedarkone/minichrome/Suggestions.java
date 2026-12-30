package com.thedarkone.minichrome;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sugestões de pesquisa estilo Chrome: histórico local + Google Suggest.
 * Classe pura (sem Android) para ser testada na JVM.
 */
public final class Suggestions {
    private Suggestions() {}

    public static final int MAX_ITEMS = 8;
    public static final int MAX_HISTORY = 30;
    public static final String SUGGEST_ENDPOINT = "https://suggestqueries.google.com/complete/search?client=firefox&q=";

    /** URL do Google Suggest para o idioma escolhido ("pt", "en", "es"). */
    public static String suggestUrl(String query, String lang) {
        String hl = lang == null || lang.isEmpty() ? "pt" : L.normalize(lang);
        return "https://suggestqueries.google.com/complete/search?client=firefox&hl=" + hl + "&q=" + encode(query);
    }

    static String encode(String s) {
        if (s == null) return "";
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    /**
     * Lê a resposta do Google Suggest (client=firefox): ["consulta",["sug1","sug2",...],{...}].
     * Devolve lista vazia se a resposta não for válida.
     */
    public static List<String> parseSuggest(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        String s = json.trim();
        if (s.isEmpty() || s.charAt(0) != '[') return out;
        // a primeira string é a consulta; as sugestões estão no primeiro array depois dela
        int i = 1;
        boolean inStr = false;
        for (; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) {
                if (c == '\\') { i++; continue; }
                if (c == '"') inStr = false;
                continue;
            }
            if (c == '"') { inStr = true; continue; }
            if (c == '[') break;
        }
        if (i >= s.length()) return out;
        List<String> raw = MiniJson.parseStringArrayAt(s, i);
        for (String v : raw) {
            if (v == null) continue;
            String t = v.trim();
            if (!t.isEmpty() && !out.contains(t)) out.add(t);
        }
        return out;
    }

    /** Histórico filtrado pelo que o usuário digitou (mais recentes primeiro), sem repetir. */
    public static List<String> filterHistory(List<String> history, String query) {
        List<String> out = new ArrayList<>();
        if (history == null) return out;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (String h : history) {
            if (h == null) continue;
            String t = h.trim();
            if (t.isEmpty()) continue;
            if (!q.isEmpty() && !t.toLowerCase(Locale.ROOT).contains(q)) continue;
            if (!out.contains(t)) out.add(t);
            if (out.size() >= MAX_ITEMS) break;
        }
        return out;
    }

    /** Junta histórico e sugestões remotas (histórico primeiro), sem repetir, limitado a MAX_ITEMS. */
    public static List<String> merge(List<String> history, List<String> remote) {
        List<String> out = new ArrayList<>();
        if (history != null) {
            for (String h : history) {
                if (h == null) continue;
                String t = h.trim();
                if (!t.isEmpty() && !out.contains(t)) out.add(t);
                if (out.size() >= MAX_ITEMS) return out;
            }
        }
        if (remote != null) {
            for (String r : remote) {
                if (r == null) continue;
                String t = r.trim();
                if (!t.isEmpty() && !out.contains(t)) out.add(t);
                if (out.size() >= MAX_ITEMS) return out;
            }
        }
        return out;
    }

    /** Insere a consulta no topo do histórico (sem repetir, corta no limite). */
    public static List<String> pushHistory(List<String> history, String query) {
        List<String> out = new ArrayList<>();
        if (query != null) {
            String t = query.trim();
            if (!t.isEmpty()) out.add(t);
        }
        if (history != null) {
            for (String h : history) {
                if (h == null) continue;
                String t = h.trim();
                if (t.isEmpty() || out.contains(t)) continue;
                out.add(t);
                if (out.size() >= MAX_HISTORY) break;
            }
        }
        return out;
    }

    /** Remove uma entrada do histórico. */
    public static List<String> removeHistory(List<String> history, String query) {
        List<String> out = new ArrayList<>();
        if (history == null) return out;
        for (String h : history) {
            if (h == null) continue;
            if (query != null && h.trim().equals(query.trim())) continue;
            out.add(h);
        }
        return out;
    }

    /** true se o texto parece uma URL/endereço (nesse caso não vale pedir sugestões ao Google). */
    public static boolean looksLikeAddress(String text) {
        if (text == null) return false;
        String s = text.trim();
        if (s.isEmpty()) return false;
        if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("about:") || s.startsWith("file:")) return true;
        if (s.contains(" ")) return false;
        return AddressBar.looksLikeHost(s);
    }
}
