package com.thedarkone.minichrome;

import java.util.ArrayList;
import java.util.List;

/**
 * Leitor/escritor JSON mínimo (sem depender de org.json, que não funciona na JVM dos testes).
 * Suporta só o que o app precisa: strings, arrays de strings e objetos simples (chave → string/número).
 * Classe pura (sem Android) para ser testada na JVM.
 */
public final class MiniJson {
    private MiniJson() {}

    /** Escapa uma string como literal JSON, com aspas. */
    public static String quote(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }

    /** Codifica uma lista de strings como array JSON. */
    public static String encodeArray(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(quote(list.get(i)));
            }
        }
        return sb.append(']').toString();
    }

    /**
     * Decodifica uma string JSON literal ("texto" com escapes) ou um valor simples.
     * Devolve null se for null/vazio.
     */
    public static String parseString(String json) {
        if (json == null) return null;
        String s = json.trim();
        if (s.isEmpty() || s.equals("null")) return null;
        if (s.charAt(0) == '"' && s.length() >= 2) {
            StringBuilder out = new StringBuilder(s.length());
            int end = s.length() - 1;
            for (int i = 1; i < end; i++) {
                char c = s.charAt(i);
                if (c != '\\') { out.append(c); continue; }
                if (i + 1 >= end) break;
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'u':
                        if (i + 4 < end) {
                            try {
                                out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (NumberFormatException e) { out.append('u'); }
                        }
                        break;
                    case '"': out.append('"'); break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/'); break;
                    default: out.append(n); break;
                }
            }
            return out.toString();
        }
        return s;
    }

    /** Lê um array JSON de strings (ex.: ["a","b"]). Devolve lista vazia se inválido. */
    public static List<String> parseStringArray(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        int i = skipWs(json, 0);
        if (i >= json.length() || json.charAt(i) != '[') return out;
        i++;
        while (i < json.length()) {
            i = skipWs(json, i);
            if (i >= json.length()) break;
            char c = json.charAt(i);
            if (c == ']') break;
            if (c == ',') { i++; continue; }
            if (c == '"') {
                int[] next = new int[1];
                String v = readString(json, i, next);
                if (v == null) break;
                out.add(v);
                i = next[0];
            } else {
                // valor que não é string: pula até a próxima vírgula ou colchete
                int j = i;
                while (j < json.length() && json.charAt(j) != ',' && json.charAt(j) != ']') j++;
                i = j;
            }
        }
        return out;
    }

    /** Lê o array que está na posição {@code start} (usado para o Google Suggest). */
    public static List<String> parseStringArrayAt(String json, int start) {
        if (json == null || start < 0 || start >= json.length()) return new ArrayList<>();
        return parseStringArray(json.substring(start));
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    /** Lê uma string JSON começando na aspa em {@code start}; grava o índice seguinte em next[0]. */
    private static String readString(String s, int start, int[] next) {
        StringBuilder out = new StringBuilder();
        int i = start + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"') { next[0] = i + 1; return out.toString(); }
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'u':
                        if (i + 4 < s.length()) {
                            try {
                                out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (NumberFormatException e) { out.append('u'); }
                        }
                        break;
                    default: out.append(n); break;
                }
            } else {
                out.append(c);
            }
            i++;
        }
        return null;
    }

    /** Lê um objeto JSON raso {chave: valor} em um mapa (valores viram String; números sem aspas). */
    public static java.util.Map<String, String> parseFlatObject(String json) {
        java.util.Map<String, String> map = new java.util.LinkedHashMap<>();
        if (json == null) return map;
        int i = skipWs(json, 0);
        if (i >= json.length() || json.charAt(i) != '{') return map;
        i++;
        while (i < json.length()) {
            i = skipWs(json, i);
            if (i >= json.length() || json.charAt(i) == '}') break;
            if (json.charAt(i) == ',') { i++; continue; }
            if (json.charAt(i) != '"') break;
            int[] next = new int[1];
            String key = readString(json, i, next);
            if (key == null) break;
            i = skipWs(json, next[0]);
            if (i >= json.length() || json.charAt(i) != ':') break;
            i = skipWs(json, i + 1);
            if (i >= json.length()) break;
            String val;
            if (json.charAt(i) == '"') {
                val = readString(json, i, next);
                if (val == null) break;
                i = next[0];
            } else {
                int j = i;
                while (j < json.length() && json.charAt(j) != ',' && json.charAt(j) != '}') j++;
                val = json.substring(i, j).trim();
                i = j;
            }
            map.put(key, val);
        }
        return map;
    }

    /** Separa os objetos de um array JSON de objetos em strings (cada uma "{...}"). */
    public static List<String> splitObjectArray(String json) {
        List<String> out = new ArrayList<>();
        if (json == null) return out;
        int depth = 0, start = -1;
        boolean inStr = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inStr) {
                if (c == '\\') { i++; continue; }
                if (c == '"') inStr = false;
                continue;
            }
            if (c == '"') { inStr = true; continue; }
            if (c == '{') { if (depth == 0) start = i; depth++; }
            else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) { out.add(json.substring(start, i + 1)); start = -1; }
            }
        }
        return out;
    }

    /** Converte para long com segurança. */
    public static long toLong(String s, long def) {
        if (s == null) return def;
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return def; }
    }
}
