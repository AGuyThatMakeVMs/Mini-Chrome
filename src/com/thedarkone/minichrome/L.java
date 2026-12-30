package com.thedarkone.minichrome;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * Textos do app em três idiomas: Português do Brasil (padrão), English e Español.
 * As telas são escritas em pt-BR e passam por L.s(...) na hora de exibir; o dicionário
 * traduz para o idioma escolhido. Textos das telas de início/configuração usam L.m(...).
 */
public final class L {
    public static final String PT = "pt", EN = "en", ES = "es";
    /** Códigos na ordem em que aparecem na escolha de idioma. */
    public static final String[] CODES = {PT, EN, ES};
    /** Nome de cada idioma no próprio idioma. */
    public static final String[] NATIVE = {"Português (Brasil)", "English", "Español"};
    /** Bandeiras (emoji) para a escolha de idioma. */
    public static final String[] FLAGS = {"\uD83C\uDDE7\uD83C\uDDF7", "\uD83C\uDDFA\uD83C\uDDF8", "\uD83C\uDDEA\uD83C\uDDF8"};

    private static final Map<String, String> EN_MAP = new HashMap<>();
    private static final Map<String, String> ES_MAP = new HashMap<>();
    private static String lang = PT;

    private L() {}

    private static void p(String pt, String en, String es) {
        EN_MAP.put(pt, en);
        ES_MAP.put(pt, es);
    }

    static {
        // ---------- permissões / configuração ----------
        p("Sobrepor a outros apps", "Display over other apps", "Superponer sobre otras apps");
        p("Permitido", "Allowed", "Permitido");
        p("Pendente", "Pending", "Pendiente");
        p("Ativado", "On", "Activado");
        p("Desativado", "Off", "Desactivado");
        p("Permitir sobreposição", "Allow overlay", "Permitir superposición");
        p("Abra Configurações > Apps > Acesso especial > Sobrepor a outros apps.", "Open Settings > Apps > Special access > Display over other apps.", "Abre Ajustes > Apps > Acceso especial > Superponer sobre otras apps.");
        p("Permita \"Sobrepor a outros apps\" primeiro.", "Allow \"Display over other apps\" first.", "Permite \"Superponer sobre otras apps\" primero.");
        p("Página inicial", "Home page", "Página de inicio");
        p("Acessibilidade (opcional)", "Accessibility (optional)", "Accesibilidad (opcional)");
        p("Ativar acessibilidade", "Turn on accessibility", "Activar accesibilidad");
        p("Abrir ajustes de acessibilidade", "Open accessibility settings", "Abrir ajustes de accesibilidad");

        // ---------- serviço / notificação ----------
        p("Permita \"Sobrepor a outros apps\" para usar a janela do Mini Chrome.", "Allow \"Display over other apps\" to use the Mini Chrome window.", "Permite \"Superponer sobre otras apps\" para usar la ventana de Mini Chrome.");
        p("Não foi possível abrir a janela do navegador.", "Couldn't open the browser window.", "No se pudo abrir la ventana del navegador.");
        p("Não foi possível restaurar a janela do navegador.", "Couldn't restore the browser window.", "No se pudo restaurar la ventana del navegador.");
        p("Não foi possível mostrar a barrinha do navegador.", "Couldn't show the browser bar.", "No se pudo mostrar la barra del navegador.");
        p("Não foi possível abrir este link em outro app.", "Couldn't open this link in another app.", "No se pudo abrir este enlace en otra app.");
        p("Mini Chrome", "Mini Chrome", "Mini Chrome");
        p("Mantém a janela do Mini Chrome aberta por cima dos outros apps.", "Keeps the Mini Chrome window open on top of other apps.", "Mantiene la ventana de Mini Chrome abierta sobre otras apps.");
        p("Mini Chrome ativo", "Mini Chrome is on", "Mini Chrome activo");
        p("Janela do Mini Chrome aberta.", "Mini Chrome window is open.", "Ventana de Mini Chrome abierta.");
        p("Mini Chrome minimizado.", "Mini Chrome is minimized.", "Mini Chrome minimizado.");
        p("Desligar", "Turn off", "Apagar");
        p("Navegador", "Browser", "Navegador");
        p("Fechar navegador", "Close browser", "Cerrar navegador");

        // ---------- confirmação de fechar ----------
        p("Você quer mesmo fechar?", "Do you really want to close?", "¿De verdad quieres cerrar?");
        p("Cancelar", "Cancel", "Cancelar");
        p("Fechar", "Close", "Cerrar");
        p("Fechar janela", "Close window", "Cerrar ventana");

        // ---------- janela do navegador ----------
        p("Minimizar", "Minimize", "Minimizar");
        p("Maximizar ou restaurar", "Maximize or restore", "Maximizar o restaurar");
        p("Nova aba", "New tab", "Nueva pestaña");
        p("Abas", "Tabs", "Pestañas");
        p("Voltar", "Back", "Atrás");
        p("Avançar", "Forward", "Adelante");
        p("Recarregar", "Reload", "Recargar");
        p("Pesquisar ou digitar endereço", "Search or type URL", "Buscar o escribir dirección");
        p("Menu", "Menu", "Menú");
        p("Recarregar página", "Reload page", "Recargar página");
        p("Pesquisar por voz", "Search by voice", "Buscar por voz");
        p("Pesquisar com a câmera (Lens)", "Search with your camera (Lens)", "Buscar con la cámara (Lens)");
        p("Adicionar aos favoritos", "Add to bookmarks", "Añadir a favoritos");
        p("Remover dos favoritos", "Remove from bookmarks", "Quitar de favoritos");
        p("Favoritos", "Bookmarks", "Favoritos");
        p("Nenhum favorito ainda.", "No bookmarks yet.", "Aún no hay favoritos.");
        p("Não foi possível acessar esta página", "This page couldn't be reached", "No se pudo acceder a esta página");
        p("Tentar novamente", "Try again", "Reintentar");
        p("Máximo de ", "Maximum of ", "Máximo de ");
        p(" abas. Feche uma para abrir outra.", " tabs. Close one to open another.", " pestañas. Cierra una para abrir otra.");
        p("Não foi possível criar a página (WebView indisponível neste aparelho).", "Couldn't create the page (WebView unavailable on this device).", "No se pudo crear la página (WebView no disponible en este dispositivo).");
        p("O certificado de segurança do site não é válido.", "The site's security certificate isn't valid.", "El certificado de seguridad del sitio no es válido.");
        p("Escolher arquivos não é suportado nesta janela.", "Choosing files isn't supported in this window.", "Elegir archivos no es compatible con esta ventana.");
        p("Escolher arquivo", "Choose file", "Elegir archivo");
        p("Não foi possível abrir o seletor de arquivos.", "Couldn't open the file picker.", "No se pudo abrir el selector de archivos.");
        p("Download iniciado: ", "Download started: ", "Descarga iniciada: ");
        p("Não foi possível baixar este arquivo.", "Couldn't download this file.", "No se pudo descargar este archivo.");
        p("Downloads deste tipo não são suportados no Mini Chrome.", "Downloads of this type aren't supported in Mini Chrome.", "Las descargas de este tipo no son compatibles con Mini Chrome.");
        p("A página parou de responder.", "The page stopped responding.", "La página dejó de responder.");
        p("O site não foi encontrado. Confira o endereço e a conexão com a internet.", "Site not found. Check the address and your internet connection.", "No se encontró el sitio. Revisa la dirección y la conexión a internet.");
        p("Não foi possível conectar ao site. Confira sua conexão com a internet.", "Couldn't connect to the site. Check your internet connection.", "No se pudo conectar al sitio. Revisa tu conexión a internet.");
        p("O site demorou demais para responder.", "The site took too long to respond.", "El sitio tardó demasiado en responder.");
        p("Não foi possível abrir uma conexão segura com este site.", "Couldn't open a secure connection to this site.", "No se pudo abrir una conexión segura con este sitio.");
        p("O site não respondeu.", "The site didn't respond.", "El sitio no respondió.");
        p("A conexão foi interrompida.", "The connection was interrupted.", "La conexión se interrumpió.");
        p("Erro ", "Error ", "Error ");
        p("Permita o microfone para usar a pesquisa por voz.", "Allow the microphone to use voice search.", "Permite el micrófono para usar la búsqueda por voz.");
        p("O microfone não está disponível neste aparelho.", "The microphone isn't available on this device.", "El micrófono no está disponible en este dispositivo.");
        p("Não foi possível iniciar a pesquisa por voz.", "Couldn't start voice search.", "No se pudo iniciar la búsqueda por voz.");

        // ---------- seleção e cópia de texto ----------
        p("Copiar", "Copy", "Copiar");
        p("Selecionar tudo", "Select all", "Seleccionar todo");
        p("Colar", "Paste", "Pegar");
        p("Copiado", "Copied", "Copiado");
        p("Nada selecionado para copiar.", "Nothing selected to copy.", "Nada seleccionado para copiar.");
        p("Não foi possível copiar.", "Couldn't copy.", "No se pudo copiar.");
        p("A área de transferência está vazia.", "The clipboard is empty.", "El portapapeles está vacío.");
        p("Não foi possível colar.", "Couldn't paste.", "No se pudo pegar.");

        // ---------- câmera/microfone de sites e diagnóstico do controle ----------
        p("Permita o microfone para usar este recurso do site.", "Allow the microphone to use this site feature.", "Permite el micrófono para usar esta función del sitio.");
        p("Permita a câmera para usar este recurso do site.", "Allow the camera to use this site feature.", "Permite la cámara para usar esta función del sitio.");
        p("Permita o microfone e a câmera para usar este recurso do site.", "Allow the microphone and camera to use this site feature.", "Permite el micrófono y la cámara para usar esta función del sitio.");
        p("O site pediu acesso ao microfone, mas a permissão foi negada.", "The site asked for microphone access, but permission was denied.", "El sitio pidió acceso al micrófono, pero se denegó el permiso.");
        p("O site pediu acesso à câmera, mas a permissão foi negada.", "The site asked for camera access, but permission was denied.", "El sitio pidió acceso a la cámara, pero se denegó el permiso.");
        p("O site pediu acesso à câmera e ao microfone, mas a permissão foi negada.", "The site asked for camera and microphone access, but permission was denied.", "El sitio pidió acceso a la cámara y al micrófono, pero se denegó el permiso.");
        p("Diagnóstico do controle ativado", "Controller diagnostics on", "Diagnóstico del control activado");
        p("Diagnóstico do controle desativado", "Controller diagnostics off", "Diagnóstico del control desactivado");

        // ---------- barrinha minimizada ----------
        p("1 aba", "1 tab", "1 pestaña");
        p(" abas", " tabs", " pestañas");

        // ---------- v2.2: sugestões de pesquisa ----------
        p("Sugestões", "Suggestions", "Sugerencias");
        p("Pesquisas recentes", "Recent searches", "Búsquedas recientes");
        p("Limpar histórico", "Clear history", "Borrar historial");
        p("Histórico de pesquisa limpo", "Search history cleared", "Historial de búsqueda borrado");

        // ---------- v2.2: seleção de texto ----------
        p("Selecionar texto", "Select text", "Seleccionar texto");
        p("Toque no texto que quer copiar.", "Tap the text you want to copy.", "Toca el texto que quieres copiar.");
        p("Nenhum texto encontrado aqui.", "No text found here.", "No se encontró texto aquí.");

        // ---------- v2.2: transferências ----------
        p("Transferências", "Downloads", "Descargas");
        p("Nenhuma transferência.", "No downloads.", "Ninguna descarga.");
        p("Abrir", "Open", "Abrir");
        p("Remover", "Remove", "Quitar");
        p("Abrir pasta", "Open folder", "Abrir carpeta");
        p("Limpar lista", "Clear list", "Limpiar lista");
        p("Baixando…", "Downloading…", "Descargando…");
        p("Concluído", "Done", "Completado");
        p("Falhou", "Failed", "Falló");
        p("Transferência removida", "Download removed", "Descarga quitada");
        p("Não foi possível abrir o arquivo.", "Couldn't open the file.", "No se pudo abrir el archivo.");
        p("Não foi possível abrir a pasta de downloads.", "Couldn't open the downloads folder.", "No se pudo abrir la carpeta de descargas.");
        p("O download foi cancelado.", "The download was cancelled.", "La descarga fue cancelada.");

        // ---------- v2.2: senhas e login ----------
        p("Senhas salvas", "Saved passwords", "Contraseñas guardadas");
        p("Nenhuma senha salva.", "No saved passwords.", "Ninguna contraseña guardada.");
        p("Preencher", "Fill", "Rellenar");
        p("Preencher senha de ", "Fill password for ", "Rellenar contraseña de ");
        p("Salvar senha?", "Save password?", "¿Guardar contraseña?");
        p("Salvar", "Save", "Guardar");
        p("Agora não", "Not now", "Ahora no");
        p("Senha salva.", "Password saved.", "Contraseña guardada.");
        p("Senha removida.", "Password removed.", "Contraseña eliminada.");
        p("Salvar senha desta página", "Save password for this page", "Guardar contraseña de esta página");
        p("Nenhum formulário de senha encontrado.", "No password form found.", "No se encontró formulario de contraseña.");
        p("Abrindo login do Google no navegador do sistema…", "Opening Google sign-in in the system browser…", "Abriendo el inicio de sesión de Google en el navegador del sistema…");
        p("Usuário", "Username", "Usuario");
        p("Senha", "Password", "Contraseña");
        p("Usar senha salva", "Use saved password", "Usar contraseña guardada");
        p("Remover senha de ", "Remove password for ", "Quitar contraseña de ");

        // ---------- v2.2: várias janelas ----------
        p("Nova janela", "New window", "Nueva ventana");
        p("Limite de 4 janelas abertas. Feche uma para abrir outra.", "Limit of 4 open windows. Close one to open another.", "Límite de 4 ventanas abiertas. Cierra una para abrir otra.");
        p("Janela ", "Window ", "Ventana ");

        // ---------- versão ----------
        p("Mini Chrome 2.3 · app não oficial, sem ligação com o Google/Chrome.", "Mini Chrome 2.3 · unofficial app, not affiliated with Google/Chrome.", "Mini Chrome 2.3 · app no oficial, sin relación con Google/Chrome.");
    }

    /** Normaliza o código do idioma salvo ("pt-BR", "en_US", "es"...) para pt, en ou es. */
    public static String normalize(String code) {
        if (code == null) return PT;
        String c = code.trim().toLowerCase();
        if (c.startsWith("en")) return EN;
        if (c.startsWith("es")) return ES;
        return PT;
    }

    /** Define o idioma em uso. */
    public static void set(String code) { lang = normalize(code); }

    /** Lê o idioma salvo nas preferências ("mini_chrome" / "lang") e aplica. */
    public static void init(Context c) {
        try {
            String code = c.getSharedPreferences("mini_chrome", Context.MODE_PRIVATE).getString("lang", "");
            set(code == null || code.isEmpty() ? PT : code);
        } catch (Throwable ignored) { set(PT); }
    }

    public static String get() { return lang; }

    /** Índice do idioma em CODES/NATIVE/FLAGS (0 pt, 1 en, 2 es). */
    public static int index(String code) {
        String n = normalize(code);
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(n)) return i;
        return 0;
    }

    /** Traduz um texto escrito em pt-BR para o idioma escolhido (sem tradução: devolve o original). */
    public static String s(String pt) {
        if (pt == null || PT.equals(lang)) return pt;
        Map<String, String> m = EN.equals(lang) ? EN_MAP : ES_MAP;
        String v = m.get(pt);
        return v != null ? v : pt;
    }

    public static CharSequence s(CharSequence cs) {
        if (cs == null) return null;
        if (PT.equals(lang)) return cs;
        String v = s(cs.toString());
        return v == null ? cs : v;
    }

    /** Texto trilíngue direto (para telas novas): escolhe pela ordem pt, en, es. */
    public static String m(String pt, String en, String es) {
        if (EN.equals(lang)) return en;
        if (ES.equals(lang)) return es;
        return pt;
    }

    /** Quantidade de chaves do dicionário (usado nos testes). */
    public static int size() { return EN_MAP.size(); }

    /** Chaves do dicionário (usado nos testes). */
    public static java.util.Set<String> keys() { return EN_MAP.keySet(); }

    /** Tradução registrada para uma chave num idioma específico (usado nos testes). */
    public static String forLang(String code, String pt) {
        Map<String, String> m = EN.equals(normalize(code)) ? EN_MAP : (ES.equals(normalize(code)) ? ES_MAP : null);
        if (m == null) return pt;
        String v = m.get(pt);
        return v != null ? v : pt;
    }

    /** true se a chave tem tradução nos dois idiomas (usado nos testes). */
    public static boolean hasAll(String pt) { return EN_MAP.containsKey(pt) && ES_MAP.containsKey(pt); }
}
