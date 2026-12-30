package com.thedarkone.minichrome;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Tela inicial do Mini Chrome (v2.0).
 * - Primeiro acesso: escolha de idioma (pt-BR, English, Español) e configuração rápida
 *   (sobrepor a outros apps, notificações, página inicial e acessibilidade opcional).
 * - Depois: tela limpa com um botão grande "Iniciar", que abre SOMENTE a janela do Mini Chrome
 *   na página inicial já por cima da home do Android. Um menu discreto ("Mais opções") tem
 *   Idioma, Refazer configuração e Acessibilidade (opcional).
 * - Também recebe links (ACTION_VIEW http/https) quando o Mini Chrome é escolhido como navegador.
 */
public class StartActivity extends Activity {
    private static final int REQ_NOTIF = 21;
    private static final int MODE_LANG_FIRST = 0, MODE_SETUP = 1, MODE_START = 2, MODE_LANG_CHANGE = 3;

    /** Opções de página inicial: nome + URL (a primeira é o padrão). */
    public static final String[][] HOME_OPTIONS = {
            {"Google", "https://www.google.com/"},
            {"YouTube", "https://www.youtube.com/"},
            {"Roblox", "https://www.roblox.com/"},
            {"Wikipedia", "https://www.wikipedia.org/"}
    };

    private Settings settings;
    private Ui ui;
    private int mode;
    private String pendingLang;
    private String pendingUrl;
    private boolean menuOpen;
    private boolean setupFromStart;
    private boolean autoLaunching;
    private int lastVersion;
    private boolean lastPerm, lastNotif, lastA11y;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = Settings.get(this);
        String lang = settings.language();
        pendingUrl = urlFromIntent(getIntent());
        if (lang == null || lang.isEmpty()) {
            mode = MODE_LANG_FIRST;
            pendingLang = null;
        } else if (!settings.onboarded()) {
            mode = MODE_SETUP;
            pendingLang = lang;
        } else {
            mode = MODE_START;
            pendingLang = lang;
        }
        L.set(lang == null || lang.isEmpty() ? L.PT : lang);
        // Link recebido com o app já configurado: abre direto a janela na URL.
        if (mode == MODE_START && pendingUrl != null && canDrawOverlays()) {
            autoLaunching = true;
            onIniciarWithUrl(pendingUrl);
            return;
        }
        rebuild();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String u = urlFromIntent(intent);
        if (u == null) return;
        pendingUrl = u;
        String lang = settings.language();
        if (lang != null && !lang.isEmpty() && settings.onboarded() && canDrawOverlays()) {
            autoLaunching = true;
            onIniciarWithUrl(u);
            return;
        }
        rebuild();
    }

    /** Extrai um link http/https de um Intent ACTION_VIEW (ou null). */
    public static String urlFromIntent(Intent intent) {
        if (intent == null) return null;
        String action = intent.getAction();
        if (!Intent.ACTION_VIEW.equals(action)) return null;
        Uri data = intent.getData();
        if (data == null) return null;
        String scheme = data.getScheme();
        if (scheme == null) return null;
        scheme = scheme.toLowerCase();
        if (!scheme.equals("http") && !scheme.equals("https")) return null;
        return data.toString();
    }

    @Override protected void onResume() {
        super.onResume();
        if (autoLaunching) {
            autoLaunching = false;
            return;
        }
        String lang = settings.language();
        L.set(lang == null || lang.isEmpty() ? L.PT : lang);
        if (settings.version() != lastVersion || canDrawOverlays() != lastPerm
                || notifGranted() != lastNotif || a11yOn() != lastA11y) {
            rebuild();
        }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (mode == MODE_LANG_CHANGE || (mode == MODE_SETUP && setupFromStart)) {
            mode = MODE_START;
            setupFromStart = false;
            menuOpen = false;
            rebuild();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        rebuild();
    }

    // ---------------- montagem ----------------

    private void rebuild() {
        ui = new Ui(this, settings);
        lastVersion = settings.version();
        lastPerm = canDrawOverlays();
        lastNotif = notifGranted();
        lastA11y = a11yOn();
        setContentView(build());
        applyWindow();
    }

    private void applyWindow() {
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(ui.bg));
        w.setStatusBarColor(ui.bg);
        w.setNavigationBarColor(ui.bg);
        View dv = w.getDecorView();
        int flags = dv.getSystemUiVisibility();
        if (!ui.dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        dv.setSystemUiVisibility(flags);
    }

    private View build() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ui.bg);
        sv.setFillViewport(true);
        LinearLayout root = ui.vbox();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(ui.dp(20), ui.dp(26), ui.dp(20), ui.dp(26));
        root.setBackgroundColor(ui.bg);
        sv.addView(root, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (mode == MODE_LANG_FIRST || mode == MODE_LANG_CHANGE) buildLanguage(root);
        else if (mode == MODE_SETUP) buildSetup(root);
        else buildStart(root);
        return sv;
    }

    private View logo(int sizeDp) {
        FrameLayout f = new FrameLayout(this);
        ChromeLogoView logo = new ChromeLogoView(this);
        f.addView(logo, new FrameLayout.LayoutParams(ui.dp(sizeDp), ui.dp(sizeDp)));
        return f;
    }

    private LinearLayout.LayoutParams centerLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(topDp);
        return lp;
    }

    private TextView centered(TextView t) {
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        return t;
    }

    // ---------------- tela Iniciar ----------------

    private void buildStart(LinearLayout root) {
        root.addView(logo(96), centerLp(18));

        TextView name = centered(ui.tv("Mini Chrome", 30f, ui.text, true));
        name.setPadding(0, ui.dp(14), 0, 0);
        root.addView(name, ui.lpMatchWrap());

        TextView tag = centered(ui.tv(L.m("Navegador em janela flutuante.",
                "Browser in a floating window.",
                "Navegador en ventana flotante."), 13f, ui.dim, false));
        tag.setPadding(0, ui.dp(6), 0, 0);
        root.addView(tag, ui.lpMatchWrap());

        root.addView(ui.space(26));

        TextView start = ui.button(L.m("Iniciar", "Start", "Iniciar"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { onIniciar(); }
        });
        start.setTextSize(TypedValue.COMPLEX_UNIT_SP, ui.sp(21));
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setPadding(ui.dp(16), ui.dp(20), ui.dp(16), ui.dp(20));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(start, slp);

        TextView hint = centered(ui.tv(L.m("Abre a janela do Mini Chrome na página inicial, por cima da tela do celular.",
                "Opens the Mini Chrome window on the home page, over your phone screen.",
                "Abre la ventana de Mini Chrome en la página de inicio, sobre la pantalla del celular."), 11.5f, ui.dim, false));
        hint.setPadding(ui.dp(6), ui.dp(10), ui.dp(6), 0);
        hint.setLineSpacing(ui.dp(2), 1f);
        root.addView(hint, ui.lpMatchWrap());

        boolean open = OverlayService.running && OverlayService.browserOpen;
        boolean min = OverlayService.running && OverlayService.browserMinimized;
        String status = open ? L.m("Janela aberta", "Window open", "Ventana abierta")
                : min ? L.m("Janela minimizada", "Window minimized", "Ventana minimizada")
                : L.m("Janela fechada", "Window closed", "Ventana cerrada");
        TextView st = centered(ui.tv(status, 12f, (open || min) ? ui.good : ui.dim, true));
        st.setPadding(0, ui.dp(14), 0, 0);
        root.addView(st, ui.lpMatchWrap());
        TextView newWin = ui.link("\uFF0B " + L.m("Nova janela", "New window", "Nueva ventana"), new View.OnClickListener() {
            @Override public void onClick(View v) { onNewWindow(); }
        });
        newWin.setPadding(0, ui.dp(12), 0, 0);
        root.addView(newWin, centerLp(0));

        root.addView(ui.space(22));

        TextView more = ui.link("\u2630 " + L.m("Mais opções", "More options", "M\u00e1s opciones"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                menuOpen = !menuOpen;
                rebuild();
            }
        });
        root.addView(more, centerLp(0));

        if (menuOpen) root.addView(buildMenu(), centerLp(8));

        TextView ver = centered(ui.tv("Mini Chrome 2.2", 10.5f, ui.dim, false));
        ver.setPadding(0, ui.dp(20), 0, 0);
        // gatilho oculto: 7 toques rápidos na versão ligam/desligam o diagnóstico do controle
        ver.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onVersionTap(); }
        });
        root.addView(ver, ui.lpMatchWrap());
    }

    private int verTaps = 0;
    private long verFirstTap = 0;

    /** 7 toques em até 2,5 s alternam o diagnóstico oculto do controle (mostra os eventos recebidos). */
    private void onVersionTap() {
        long now = android.os.SystemClock.uptimeMillis();
        if (verTaps == 0 || now - verFirstTap > 2500) {
            verTaps = 1;
            verFirstTap = now;
        } else {
            verTaps++;
        }
        if (verTaps >= 7) {
            verTaps = 0;
            boolean on = !settings.diagGamepad();
            settings.setDiagGamepad(on);
            android.widget.Toast.makeText(this,
                    on ? L.s("Diagnóstico do controle ativado") : L.s("Diagnóstico do controle desativado"),
                    android.widget.Toast.LENGTH_SHORT).show();
        } else if (verTaps >= 4) {
            android.widget.Toast.makeText(this, (7 - verTaps) + "…", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout buildMenu() {
        LinearLayout box = ui.cardBox();
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        box.setLayoutParams(blp);
        box.addView(menuRow(L.m("Idioma", "Language", "Idioma"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                pendingLang = settings.language();
                menuOpen = false;
                mode = MODE_LANG_CHANGE;
                rebuild();
            }
        }), ui.lpMatchWrap());
        box.addView(ui.divider());
        box.addView(menuRow(L.m("Refazer configuração", "Run setup again", "Repetir configuración"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                menuOpen = false;
                setupFromStart = true;
                mode = MODE_SETUP;
                rebuild();
            }
        }), ui.lpMatchWrap());
        box.addView(ui.divider());
        String a11yLabel = L.s("Acessibilidade (opcional)") + " · " + (a11yOn() ? L.s("Ativado") : L.s("Desativado"));
        box.addView(menuRow(a11yLabel, new View.OnClickListener() {
            @Override public void onClick(View v) { openA11ySettings(); }
        }), ui.lpMatchWrap());
        return box;
    }

    private LinearLayout menuRow(String label, View.OnClickListener l) {
        LinearLayout row = ui.hbox();
        row.setPadding(ui.dp(8), ui.dp(11), ui.dp(8), ui.dp(11));
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(ui.rrect(10, Color.TRANSPARENT));
        row.setOnClickListener(l);
        row.addView(ui.tv(label, 14f, ui.text, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(ui.tv("\u203A", 16f, ui.dim, true));
        return row;
    }

    // ---------------- escolha de idioma ----------------

    private void buildLanguage(LinearLayout root) {
        root.addView(logo(64), centerLp(10));

        TextView title = centered(ui.tv(L.m("Escolha o seu idioma", "Choose your language", "Elige tu idioma"), 23f, ui.text, true));
        title.setPadding(0, ui.dp(14), 0, 0);
        root.addView(title, ui.lpMatchWrap());

        TextView sub = centered(ui.tv(L.m("Você pode mudar depois em Mais opções.", "You can change it later in More options.", "Puedes cambiarlo después en Más opciones."), 12.5f, ui.dim, false));
        sub.setPadding(0, ui.dp(6), 0, 0);
        root.addView(sub, ui.lpMatchWrap());

        root.addView(ui.space(20));

        for (int i = 0; i < L.CODES.length; i++) {
            final String code = L.CODES[i];
            boolean sel = code.equals(pendingLang);
            LinearLayout card = ui.hbox();
            card.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));
            card.setClickable(true);
            card.setFocusable(true);
            card.setBackground(sel ? ui.rrect(14, Ui.withAlpha(ui.accent, 40), 2, ui.accent) : ui.rrect(14, ui.card, 1, ui.line));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pendingLang = code;
                    rebuild();
                }
            });
            TextView flag = ui.tv(L.FLAGS[i], 26f, ui.text, false);
            flag.setIncludeFontPadding(false);
            card.addView(flag);
            TextView nat = ui.tv(L.NATIVE[i], 16f, ui.text, sel);
            nat.setPadding(ui.dp(12), 0, 0, 0);
            card.addView(nat, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (sel) card.addView(ui.tv("\u2713", 18f, ui.accent, true));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = ui.dp(10);
            root.addView(card, clp);
        }

        root.addView(ui.space(10));

        boolean can = pendingLang != null;
        TextView go = ui.button(L.m("Continuar", "Continue", "Continuar"), can, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (pendingLang == null) {
                    toast(L.m("Escolha um idioma.", "Choose a language.", "Elige un idioma."));
                    return;
                }
                settings.setLanguage(pendingLang);
                L.set(pendingLang);
                if (mode == MODE_LANG_FIRST) mode = MODE_SETUP;
                else mode = MODE_START;
                rebuild();
            }
        });
        go.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        if (!can) go.setAlpha(0.5f);
        root.addView(go, ui.lpMatchWrap());
    }

    // ---------------- configuração rápida ----------------

    private void buildSetup(LinearLayout root) {
        TextView title = centered(ui.tv(L.m("Configuração rápida", "Quick setup", "Configuración r\u00e1pida"), 23f, ui.text, true));
        title.setPadding(0, ui.dp(8), 0, 0);
        root.addView(title, ui.lpMatchWrap());

        TextView sub = centered(ui.tv(L.m("Deixe o Mini Chrome pronto em poucos passos.", "Get Mini Chrome ready in a few steps.", "Deja Mini Chrome listo en pocos pasos."), 12.5f, ui.dim, false));
        sub.setPadding(0, ui.dp(6), 0, 0);
        root.addView(sub, ui.lpMatchWrap());

        root.addView(ui.space(16));

        // 1) Sobrepor a outros apps
        LinearLayout c1 = ui.cardBox();
        LinearLayout h1 = ui.hbox();
        h1.addView(ui.tv(L.s("Sobrepor a outros apps"), 15f, ui.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h1.addView(ui.badge(lastPerm ? L.s("Permitido") : L.s("Pendente"), lastPerm ? ui.good : ui.warn));
        c1.addView(h1, ui.lpMatchWrap());
        TextView d1 = ui.tv(L.m("Necessário para a janela do Mini Chrome aparecer por cima de outros apps.",
                "Needed for the Mini Chrome window to show over other apps.",
                "Necesario para que la ventana de Mini Chrome se vea sobre otras apps."), 12f, ui.dim, false);
        d1.setPadding(0, ui.dp(6), 0, 0);
        d1.setLineSpacing(ui.dp(2), 1f);
        c1.addView(d1, ui.lpMatchWrap());
        if (!lastPerm) {
            TextView b1 = ui.button(L.s("Permitir sobreposição"), true, new View.OnClickListener() {
                @Override public void onClick(View v) { openOverlaySettings(); }
            });
            LinearLayout.LayoutParams blp = ui.lpMatchWrap();
            blp.topMargin = ui.dp(10);
            c1.addView(b1, blp);
        }
        LinearLayout.LayoutParams c1lp = ui.lpMatchWrap();
        c1lp.bottomMargin = ui.dp(12);
        root.addView(c1, c1lp);

        // 2) Notificações
        LinearLayout c2 = ui.cardBox();
        LinearLayout h2 = ui.hbox();
        h2.addView(ui.tv(L.m("Notificações", "Notifications", "Notificaciones"), 15f, ui.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h2.addView(ui.badge(lastNotif ? L.s("Permitido") : L.s("Pendente"), lastNotif ? ui.good : ui.warn));
        c2.addView(h2, ui.lpMatchWrap());
        TextView d2 = ui.tv(Build.VERSION.SDK_INT >= 33
                        ? L.m("Avisa quando o Mini Chrome está aberto e deixa voltar para a janela.",
                        "Tells you when Mini Chrome is open and lets you return to the window.",
                        "Avisa cuando Mini Chrome est\u00e1 abierto y permite volver a la ventana.")
                        : L.m("Não precisa neste Android.", "Not needed on this Android version.", "No es necesario en este Android."),
                12f, ui.dim, false);
        d2.setPadding(0, ui.dp(6), 0, 0);
        d2.setLineSpacing(ui.dp(2), 1f);
        c2.addView(d2, ui.lpMatchWrap());
        if (Build.VERSION.SDK_INT >= 33 && !lastNotif) {
            TextView b2 = ui.button(L.m("Permitir notificações", "Allow notifications", "Permitir notificaciones"), false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
                }
            });
            LinearLayout.LayoutParams blp = ui.lpMatchWrap();
            blp.topMargin = ui.dp(10);
            c2.addView(b2, blp);
        }
        LinearLayout.LayoutParams c2lp = ui.lpMatchWrap();
        c2lp.bottomMargin = ui.dp(12);
        root.addView(c2, c2lp);

        // 3) Página inicial
        LinearLayout c3 = ui.cardBox();
        c3.addView(ui.tv(L.s("Página inicial"), 15f, ui.text, true), ui.lpMatchWrap());
        TextView d3 = ui.tv(L.m("Página que abre na janela do Mini Chrome (botão Iniciar, início e novas abas).",
                "Page that opens in the Mini Chrome window (Start button, home button and new tabs).",
                "Página que abre en la ventana de Mini Chrome (botón Iniciar, inicio y nuevas pestañas)."), 12f, ui.dim, false);
        d3.setPadding(0, ui.dp(6), 0, 0);
        d3.setLineSpacing(ui.dp(2), 1f);
        c3.addView(d3, ui.lpMatchWrap());
        String cur = settings.homePage();
        for (int r = 0; r < 2; r++) {
            LinearLayout row = ui.hbox();
            row.setPadding(0, ui.dp(r == 0 ? 10 : 8), 0, 0);
            for (int k = 0; k < 2; k++) {
                final int idx = r * 2 + k;
                String url = HOME_OPTIONS[idx][1];
                String label = idx == 0 ? L.m("Google (padrão)", "Google (default)", "Google (predeterminado)") : HOME_OPTIONS[idx][0];
                boolean sel = sameHome(cur, url);
                TextView chip = ui.chip(label, sel, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        settings.setHomePage(HOME_OPTIONS[idx][1]);
                        rebuild();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (k > 0) lp.leftMargin = ui.dp(8);
                row.addView(chip, lp);
            }
            c3.addView(row, ui.lpMatchWrap());
        }
        LinearLayout.LayoutParams c3lp = ui.lpMatchWrap();
        c3lp.bottomMargin = ui.dp(12);
        root.addView(c3, c3lp);

        // 4) Acessibilidade (opcional) — atalho externo para abrir/minimizar a janela
        LinearLayout c4 = ui.cardBox();
        LinearLayout h4 = ui.hbox();
        h4.addView(ui.tv(L.s("Acessibilidade (opcional)"), 15f, ui.text, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h4.addView(ui.badge(lastA11y ? L.s("Ativado") : L.s("Desativado"), lastA11y ? ui.good : ui.dim));
        c4.addView(h4, ui.lpMatchWrap());
        TextView d4 = ui.tv(L.m("Permite abrir ou minimizar a janela do Mini Chrome por atalhos externos, mesmo com ela minimizada.",
                "Lets external shortcuts open or minimize the Mini Chrome window, even while it's minimized.",
                "Permite abrir o minimizar la ventana de Mini Chrome con atajos externos, incluso minimizada."), 12f, ui.dim, false);
        d4.setPadding(0, ui.dp(6), 0, 0);
        d4.setLineSpacing(ui.dp(2), 1f);
        c4.addView(d4, ui.lpMatchWrap());
        if (!lastA11y) {
            TextView b4 = ui.button(L.s("Ativar acessibilidade"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { openA11ySettings(); }
            });
            LinearLayout.LayoutParams blp = ui.lpMatchWrap();
            blp.topMargin = ui.dp(10);
            c4.addView(b4, blp);
        } else {
            TextView b4 = ui.button(L.s("Abrir ajustes de acessibilidade"), false, new View.OnClickListener() {
                @Override public void onClick(View v) { openA11ySettings(); }
            });
            LinearLayout.LayoutParams blp = ui.lpMatchWrap();
            blp.topMargin = ui.dp(10);
            c4.addView(b4, blp);
        }
        LinearLayout.LayoutParams c4lp = ui.lpMatchWrap();
        c4lp.bottomMargin = ui.dp(4);
        root.addView(c4, c4lp);

        root.addView(ui.space(16));

        TextView done = ui.button(L.m("Concluir", "Finish", "Finalizar"), true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                settings.setOnboarded(true);
                setupFromStart = false;
                menuOpen = false;
                mode = MODE_START;
                if (pendingUrl != null && canDrawOverlays()) {
                    String u = pendingUrl;
                    pendingUrl = null;
                    autoLaunching = true;
                    onIniciarWithUrl(u);
                    return;
                }
                rebuild();
            }
        });
        done.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        root.addView(done, ui.lpMatchWrap());
    }

    private static boolean sameHome(String a, String b) {
        return norm(a).equals(norm(b));
    }

    private static String norm(String u) {
        if (u == null) return "";
        String s = u.trim().toLowerCase();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    // ---------------- ações ----------------

    private boolean canDrawOverlays() {
        return android.provider.Settings.canDrawOverlays(this);
    }

    private boolean notifGranted() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean a11yOn() {
        return KeyAccessibilityService.isEnabled(this);
    }

    private void openOverlaySettings() {
        Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
        try {
            startActivity(i);
        } catch (Exception e) {
            try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
            catch (Exception e2) { toast(L.s("Abra Configurações > Apps > Acesso especial > Sobrepor a outros apps.")); }
        }
    }

    private void openA11ySettings() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) {
            toast(L.m("Abra Configurações > Acessibilidade.", "Open Settings > Accessibility.", "Abre Ajustes > Accesibilidad."));
        }
    }

    /** Botão Iniciar: abre a janela do Mini Chrome na página inicial e vai para a home do Android. */
    private void onIniciar() {
        onIniciarWithUrl(null);
    }

    /** Abre a janela do Mini Chrome (com a URL, se houver) e vai para a home do Android. */
    private void onIniciarWithUrl(String url) { openWindow(url, false); }
    /** Abre mais uma janela flutuante, sem fechar as que já estão abertas. */
    private void onNewWindow() { openWindow(null, true); }
    private void openWindow(String url, boolean newWindow) {
        if (!canDrawOverlays()) {
            toast(L.m("Permita \"Sobrepor a outros apps\" para iniciar.", "To start, allow \"Display over other apps\".", "Para iniciar, permite \"Superponer sobre otras apps\"."));
            openOverlaySettings();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !notifGranted()) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        Intent i = new Intent(this, OverlayService.class).setAction(OverlayService.ACTION_OPEN_BROWSER);
        if (url != null && !url.trim().isEmpty()) i.putExtra(OverlayService.EXTRA_URL, url.trim());
        if (newWindow) i.putExtra(OverlayService.EXTRA_NEW_WINDOW, true);
        try {
            startForegroundService(i);
        } catch (Exception e) {
            toast(L.m("Não foi possível abrir o navegador: ", "Couldn't open the browser: ", "No se pudo abrir el navegador: ") + e.getMessage());
            return;
        }
        handler.postDelayed(new Runnable() {
            @Override public void run() { goHome(); }
        }, 180);
    }

    /** Vai para a tela inicial (home) do Android; a janela do Mini Chrome fica por cima dela. */
    private void goHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
        } catch (Exception e) {
            try { moveTaskToBack(true); } catch (Exception ignored) {}
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
