package com.thedarkone.minichrome;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Lógica pura (sem Android) da barra de endereço: transforma o que o usuário digitou
 * em URL, decide se é endereço ou busca, e formata a URL para exibição.
 */
public final class AddressBar {
    public static final String HOME = "https://www.google.com/";
    public static final String SEARCH = "https://www.google.com/search?q=";

    private AddressBar() {}

    /** Devolve a URL que deve ser carregada, ou null se o texto estiver vazio. */
    public static String toUrl(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;
        // remove quebras de linha / espaços internos no início
        if (s.startsWith("about:") || s.startsWith("data:") || s.startsWith("file:")) return s;
        String lower = s.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return s.replace(" ", "%20");
        }
        if (lower.startsWith("www.")) return "https://" + s;
        if (!s.contains(" ") && looksLikeHost(s)) return "https://" + s;
        // busca
        try {
            return SEARCH + URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return SEARCH + s.replace(" ", "%20");
        }
    }

    /** true se o texto parece um endereço (ex.: darkvalues-mm2.pages.dev, localhost:8080, site.com/path). */
    public static boolean looksLikeHost(String s) {
        if (s == null || s.isEmpty() || s.contains(" ")) return false;
        String host = s;
        int slash = host.indexOf('/');
        if (slash >= 0) host = host.substring(0, slash);
        int q = host.indexOf('?');
        if (q >= 0) host = host.substring(0, q);
        if (host.isEmpty()) return false;
        if (host.equalsIgnoreCase("localhost") || host.startsWith("localhost:")) return true;
        int colon = host.indexOf(':');
        String name = colon >= 0 ? host.substring(0, colon) : host;
        if (colon >= 0) {
            String port = host.substring(colon + 1);
            if (port.isEmpty()) return false;
            for (int i = 0; i < port.length(); i++) if (!Character.isDigit(port.charAt(i))) return false;
        }
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) return false;
        String tld = name.substring(dot + 1);
        if (tld.length() < 2) return false;
        for (int i = 0; i < tld.length(); i++) if (!Character.isLetter(tld.charAt(i))) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '_')) return false;
        }
        return true;
    }

    /** URL como aparece na barra: sem esquema, sem "www." e sem barra final. */
    public static String display(String url) {
        if (url == null) return "";
        String s = url.trim();
        if (s.startsWith("https://")) s = s.substring(8);
        else if (s.startsWith("http://")) s = s.substring(7);
        if (s.startsWith("www.")) s = s.substring(4);
        if (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    /** Nome curto do site (para o título da aba quando a página não manda título). */
    public static String host(String url) {
        if (url == null || url.isEmpty()) return "Nova aba";
        String s = url.trim();
        int p = s.indexOf("://");
        if (p >= 0) s = s.substring(p + 3);
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        if (s.startsWith("www.")) s = s.substring(4);
        if (s.isEmpty()) return "Nova aba";
        return s;
    }

    /** Esquema da URL (http, https, about, ...), em minúsculas. */
    public static String scheme(String url) {
        if (url == null) return "";
        int p = url.indexOf("://");
        if (p < 0) return url.startsWith("about:") ? "about" : "";
        return url.substring(0, p).toLowerCase();
    }

    /** true para páginas que o WebView deve carregar (http/https/about). */
    public static boolean isWebUrl(String url) {
        String sc = scheme(url);
        return sc.equals("http") || sc.equals("https") || sc.equals("about");
    }
}
