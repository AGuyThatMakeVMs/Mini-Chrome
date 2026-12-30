import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.TextView;

import com.thedarkone.minichrome.AddressBar;
import com.thedarkone.minichrome.BrowserWindow;
import com.thedarkone.minichrome.ConfirmDialog;
import com.thedarkone.minichrome.FileChooserActivity;
import com.thedarkone.minichrome.FileChooserBridge;
import com.thedarkone.minichrome.FileChooserHelper;
import com.thedarkone.minichrome.FileChooserSpec;
import com.thedarkone.minichrome.FileStore;
import com.thedarkone.minichrome.Downloads;
import com.thedarkone.minichrome.DownloadsManager;
import com.thedarkone.minichrome.IconView;
import com.thedarkone.minichrome.KeyAccessibilityService;
import com.thedarkone.minichrome.L;
import com.thedarkone.minichrome.MiniBar;
import com.thedarkone.minichrome.MiniFilesProvider;
import com.thedarkone.minichrome.OverlayService;
import com.thedarkone.minichrome.PermissionActivity;
import com.thedarkone.minichrome.PermissionBridge;
import com.thedarkone.minichrome.PermissionHelper;
import com.thedarkone.minichrome.Settings;
import com.thedarkone.minichrome.StartActivity;
import com.thedarkone.minichrome.Ui;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowSettings;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowToast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Testes de fumaça com Robolectric do Mini Chrome 2.0: tela Iniciar, janela do navegador e serviço. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, manifest = Config.NONE)
@ConscryptMode(ConscryptMode.Mode.OFF)
public class UiSmokeTest {

    private Context app;

    @Before public void setUp() throws Exception {
        app = RuntimeEnvironment.getApplication();
        L.set("pt");
        OverlayService.running = false;
        OverlayService.browserOpen = false;
        OverlayService.browserMinimized = false;
        Settings.reload();
        Settings st = Settings.get(app);
        st.clearBookmarks();
        st.clearBrowserSession();
        st.setLanguage("pt");
        st.setHomePage("");
        st.setOnboarded(true);
        L.set("pt");
    }

    private static void collectTexts(View v, List<String> out) {
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0) out.add(cs.toString());
            CharSequence h = ((TextView) v).getHint();
            if (h != null && h.length() > 0) out.add(h.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    private static void collectViews(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectViews(g.getChildAt(i), out);
        }
    }

    private static boolean hasTextContaining(List<String> texts, String part) {
        for (String t : texts) if (t.contains(part)) return true;
        return false;
    }

    private void layout(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
    }

    private View findClickable(View root, String text) {
        List<View> all = new ArrayList<>();
        collectViews(root, all);
        for (View v : all) {
            if (v instanceof TextView && v.isClickable()) {
                CharSequence t = ((TextView) v).getText();
                if (t != null && text.equals(t.toString())) return v;
            }
        }
        return null;
    }

    private static BrowserWindow.Callbacks callbacks(final List<String> events) {
        return new BrowserWindow.Callbacks() {
            @Override public void onDrag(int dx, int dy) { events.add("drag:" + dx + "," + dy); }
            @Override public void onDragEnd() { events.add("dragEnd"); }
            @Override public void onResizeEdge(int edge, int dx, int dy) { events.add("resize:" + edge + ":" + dx + "," + dy); }
            @Override public void onResizeEnd() { events.add("resizeEnd"); }
            @Override public void onMinimize() { events.add("min"); }
            @Override public void onMaximizeToggle() { events.add("max"); }
            @Override public void onCloseRequested() { events.add("close"); }
            @Override public void onTabsChanged() { events.add("tabs"); }
            @Override public void onToast(String message) { events.add("toast:" + message); }
            @Override public void onExternalUrl(String url) { events.add("ext:" + url); }
            @Override public void onAddressFocused() { events.add("address"); }
        };
    }

    /** Evento de analógico (joystick) com os eixos RX/RY, como o de um controle de verdade. */
    private static MotionEvent joystick(long time, float rx, float ry) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[1];
        props[0] = new MotionEvent.PointerProperties();
        props[0].id = 0;
        props[0].toolType = MotionEvent.TOOL_TYPE_UNKNOWN;
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        coords[0] = new MotionEvent.PointerCoords();
        coords[0].setAxisValue(MotionEvent.AXIS_RX, rx);
        coords[0].setAxisValue(MotionEvent.AXIS_RY, ry);
        return MotionEvent.obtain(time, time, MotionEvent.ACTION_MOVE, 1, props, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_JOYSTICK, 0);
    }

    private BrowserWindow newBrowser(final List<String> events) {
        BrowserWindow w;
        try {
            w = new BrowserWindow(app, callbacks(events));
        } catch (Throwable t) {
            Assume.assumeNoException("WebView indisponível no Robolectric: " + t, t);
            return null;
        }
        layout(w, 1000, 1400);
        return w;
    }

    // ---------------- idiomas ----------------

    @Test public void languageDictionaryCoversAllKeys() {
        assertTrue("dicionário pequeno: " + L.size(), L.size() >= 60);
        for (String k : L.keys()) {
            assertTrue("EN ausente: " + k, L.hasAll(k));
            String en = L.forLang("en", k);
            String es = L.forLang("es", k);
            assertNotNull("EN nulo: " + k, en);
            assertNotNull("ES nulo: " + k, es);
            assertFalse("EN vazio: " + k, en.trim().isEmpty());
            assertFalse("ES vazio: " + k, es.trim().isEmpty());
        }
        // chaves da confirmação de fechar nos 3 idiomas
        assertEquals("Do you really want to close?", L.forLang("en", "Você quer mesmo fechar?"));
        assertEquals("¿De verdad quieres cerrar?", L.forLang("es", "Você quer mesmo fechar?"));
        assertEquals("Close", L.forLang("en", "Fechar"));
        assertEquals("Cerrar", L.forLang("es", "Fechar"));
        assertEquals("Cancel", L.forLang("en", "Cancelar"));
        assertEquals("Accessibility (optional)", L.forLang("en", "Acessibilidade (opcional)"));
        assertEquals("Search or type URL", L.forLang("en", "Pesquisar ou digitar endereço"));
        // normalização de códigos
        assertEquals("pt", L.normalize("pt-BR"));
        assertEquals("en", L.normalize("en_US"));
        assertEquals("es", L.normalize("ES"));
        assertEquals("pt", L.normalize(""));
        assertEquals("pt", L.normalize(null));
        assertEquals(0, L.index("pt"));
        assertEquals(1, L.index("en"));
        assertEquals(2, L.index("es"));
        assertEquals("Português (Brasil)", L.NATIVE[0]);
        assertEquals("English", L.NATIVE[1]);
        assertEquals("Español", L.NATIVE[2]);
    }

    @Test public void languageSwitchesUiTexts() {
        Settings st = Settings.get(app);
        L.set("pt");
        Ui pt = new Ui(app, st);
        assertEquals("Sobrepor a outros apps", pt.tv("Sobrepor a outros apps", 13f, pt.text, false).getText().toString());
        assertEquals("NAVEGADOR", pt.section("Navegador").getText().toString());
        assertEquals("Pesquisar ou digitar endereço", pt.edit("Pesquisar ou digitar endereço").getHint().toString());
        L.set("en");
        Ui en = new Ui(app, st);
        assertEquals("Display over other apps", en.tv("Sobrepor a outros apps", 13f, en.text, false).getText().toString());
        assertEquals("Home page", en.tv("Página inicial", 13f, en.text, false).getText().toString());
        assertEquals("Do you really want to close?", en.tv("Você quer mesmo fechar?", 13f, en.text, false).getText().toString());
        assertEquals("BROWSER", en.section("Navegador").getText().toString());
        assertEquals("Search or type URL", en.edit("Pesquisar ou digitar endereço").getHint().toString());
        L.set("es");
        Ui es = new Ui(app, st);
        assertEquals("Superponer sobre otras apps", es.tv("Sobrepor a outros apps", 13f, es.text, false).getText().toString());
        assertEquals("¿De verdad quieres cerrar?", es.tv("Você quer mesmo fechar?", 13f, es.text, false).getText().toString());
        assertEquals("Página de inicio", es.tv("Página inicial", 13f, es.text, false).getText().toString());
        // texto já em espanhol não é traduzido de novo
        assertEquals("¿De verdad quieres cerrar?", es.tv("¿De verdad quieres cerrar?", 13f, es.text, false).getText().toString());
        L.set("pt");
        assertEquals("Página inicial", new Ui(app, st).tv("Página inicial", 13f, 0, false).getText().toString());
    }

    @Test public void settingsLanguageOnboardingAndHomePage() {
        Settings st = Settings.get(app);
        st.setLanguage("en-US");
        assertEquals("en", st.language());
        L.init(app);
        assertEquals("en", L.get());
        st.setLanguage("es");
        assertEquals("es", st.language());
        st.setOnboarded(true);
        assertTrue(st.onboarded());
        // padrão: Google
        assertEquals("https://www.google.com/", AddressBar.HOME);
        assertEquals("https://www.google.com/", st.homePage());
        st.setHomePage("https://www.youtube.com/");
        assertEquals("https://www.youtube.com/", st.homePage());
        st.setHomePage("");
        assertEquals(AddressBar.HOME, st.homePage());
        st.setHomePage(null);
        assertEquals(AddressBar.HOME, st.homePage());
        // opções de página inicial: Google é a primeira (padrão)
        assertEquals(4, StartActivity.HOME_OPTIONS.length);
        assertEquals("Google", StartActivity.HOME_OPTIONS[0][0]);
        assertEquals("https://www.google.com/", StartActivity.HOME_OPTIONS[0][1]);
        assertEquals("https://www.youtube.com/", StartActivity.HOME_OPTIONS[1][1]);
        assertEquals("https://www.roblox.com/", StartActivity.HOME_OPTIONS[2][1]);
        assertEquals("https://www.wikipedia.org/", StartActivity.HOME_OPTIONS[3][1]);
        // favoritos (estrela da barra de endereço)
        st.clearBookmarks();
        assertTrue(st.bookmarks().isEmpty());
        assertFalse(st.isBookmarked("https://www.google.com/"));
        assertTrue(st.toggleBookmark("Google", "https://www.google.com/"));
        assertTrue(st.isBookmarked("https://www.google.com/"));
        assertEquals(1, st.bookmarks().size());
        assertEquals("Google", st.bookmarks().get(0)[0]);
        assertEquals("https://www.google.com/", st.bookmarks().get(0)[1]);
        // a barra ignora a barra final ao comparar
        assertTrue(st.isBookmarked("https://www.google.com"));
        // segundo toque na estrela remove
        assertFalse(st.toggleBookmark("Google", "https://www.google.com/"));
        assertFalse(st.isBookmarked("https://www.google.com/"));
        st.toggleBookmark("YouTube", "https://www.youtube.com/");
        st.toggleBookmark("", "https://www.roblox.com/");
        assertEquals(2, st.bookmarks().size());
        assertEquals("roblox.com", st.bookmarks().get(1)[0]);
        st.removeBookmark("https://www.youtube.com/");
        assertEquals(1, st.bookmarks().size());
        st.clearBookmarks();
        assertTrue(st.bookmarks().isEmpty());
    }

    // ---------------- tela Iniciar ----------------

    @Test public void startActivityFirstRunAsksLanguage() {
        app.getSharedPreferences("mini_chrome", Context.MODE_PRIVATE).edit().clear().commit();
        Settings.reload();
        Settings st = Settings.get(app);
        assertEquals("", st.language());
        assertFalse(st.onboarded());
        StartActivity act = Robolectric.buildActivity(StartActivity.class).setup().get();
        List<String> texts = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), texts);
        assertTrue(hasTextContaining(texts, "Escolha o seu idioma"));
        assertTrue(hasTextContaining(texts, "Português (Brasil)"));
        assertTrue(hasTextContaining(texts, "English"));
        assertTrue(hasTextContaining(texts, "Español"));
        assertTrue(hasTextContaining(texts, "Continuar"));
        assertFalse(hasTextContaining(texts, "Iniciar"));
    }

    @Test public void startActivitySetupThenStart() {
        Settings st = Settings.get(app);
        st.setLanguage("en");
        st.setOnboarded(false);
        L.set("en");
        StartActivity act = Robolectric.buildActivity(StartActivity.class).setup().get();
        List<String> texts = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), texts);
        assertTrue(hasTextContaining(texts, "Quick setup"));
        assertTrue(hasTextContaining(texts, "Display over other apps"));
        assertTrue(hasTextContaining(texts, "Notifications"));
        assertTrue(hasTextContaining(texts, "Home page"));
        assertTrue(hasTextContaining(texts, "Google (default)"));
        assertTrue(hasTextContaining(texts, "YouTube"));
        assertTrue(hasTextContaining(texts, "Roblox"));
        assertTrue(hasTextContaining(texts, "Wikipedia"));
        assertTrue(hasTextContaining(texts, "Accessibility (optional)"));
        assertFalse(hasTextContaining(texts, "DarkValues"));
        View finish = findClickable(act.getWindow().getDecorView(), "Finish");
        assertNotNull(finish);
        finish.performClick();
        List<String> after = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), after);
        assertTrue(hasTextContaining(after, "Start"));
        assertTrue(hasTextContaining(after, "More options"));
        assertTrue(hasTextContaining(after, "Mini Chrome 2.3"));
        assertFalse(hasTextContaining(after, "Valores"));
        assertFalse(hasTextContaining(after, "Trade"));
        assertFalse(hasTextContaining(after, "Miras"));
        st.setLanguage("pt");
        L.set("pt");
    }

    @Test public void startActivityMenuHasLanguageAndSetup() {
        Settings st = Settings.get(app);
        st.setLanguage("pt");
        st.setOnboarded(true);
        L.set("pt");
        StartActivity act = Robolectric.buildActivity(StartActivity.class).setup().get();
        List<String> texts = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), texts);
        assertTrue(hasTextContaining(texts, "Iniciar"));
        assertFalse(hasTextContaining(texts, "Valores"));
        assertFalse(hasTextContaining(texts, "DarkValues"));
        View more = null;
        List<View> all = new ArrayList<>();
        collectViews(act.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v instanceof TextView && ((TextView) v).getText() != null
                    && ((TextView) v).getText().toString().contains("Mais opções")) { more = v; break; }
        }
        assertNotNull(more);
        more.performClick();
        List<String> menu = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), menu);
        assertTrue(hasTextContaining(menu, "Idioma"));
        assertTrue(hasTextContaining(menu, "Refazer configuração"));
        assertTrue(hasTextContaining(menu, "Acessibilidade (opcional)"));
        assertFalse(hasTextContaining(menu, "Valores"));
        assertFalse(hasTextContaining(menu, "Trade"));
        assertFalse(hasTextContaining(menu, "Miras"));
        assertFalse(hasTextContaining(menu, "DarkValues"));
        assertFalse(hasTextContaining(menu, "gamepad"));
        assertFalse(hasTextContaining(menu, "controle"));
    }

    @Test public void startButtonOpensBrowserAndGoesHome() {
        ShadowSettings.setCanDrawOverlays(true);
        Settings st = Settings.get(app);
        st.setLanguage("pt");
        st.setOnboarded(true);
        st.setHomePage("https://www.youtube.com/");
        L.set("pt");
        StartActivity act = Robolectric.buildActivity(StartActivity.class).setup().get();
        View start = findClickable(act.getWindow().getDecorView(), "Iniciar");
        assertNotNull(start);
        start.performClick();
        // o serviço é iniciado com a ação de abrir o navegador (sem URL: usa a página inicial)
        Intent svc = Shadows.shadowOf(act).getNextStartedService();
        assertNotNull(svc);
        assertEquals(OverlayService.class.getName(), svc.getComponent().getClassName());
        assertEquals(OverlayService.ACTION_OPEN_BROWSER, svc.getAction());
        assertNull(svc.getStringExtra(OverlayService.EXTRA_URL));
        // depois de um instante, o app vai para a home do Android
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        Intent home = Shadows.shadowOf(act).getNextStartedActivity();
        assertNotNull(home);
        assertEquals(Intent.ACTION_MAIN, home.getAction());
        assertTrue(home.hasCategory(Intent.CATEGORY_HOME));
        assertTrue((home.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
    }

    @Test public void startActivityViewIntentOpensUrl() {
        ShadowSettings.setCanDrawOverlays(true);
        Settings st = Settings.get(app);
        st.setLanguage("pt");
        st.setOnboarded(true);
        L.set("pt");
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/pagina?x=1"));
        view.setClass(app, StartActivity.class);
        StartActivity act = Robolectric.buildActivity(StartActivity.class, view).setup().get();
        Intent svc = Shadows.shadowOf(act).getNextStartedService();
        assertNotNull(svc);
        assertEquals(OverlayService.class.getName(), svc.getComponent().getClassName());
        assertEquals(OverlayService.ACTION_OPEN_BROWSER, svc.getAction());
        assertEquals("https://example.com/pagina?x=1", svc.getStringExtra(OverlayService.EXTRA_URL));
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        Intent home = Shadows.shadowOf(act).getNextStartedActivity();
        assertNotNull(home);
        assertEquals(Intent.ACTION_MAIN, home.getAction());
    }

    @Test public void startActivityViewIntentBeforeSetupKeepsUrl() {
        ShadowSettings.setCanDrawOverlays(true);
        Settings st = Settings.get(app);
        st.setLanguage("pt");
        st.setOnboarded(false);
        L.set("pt");
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.org/"));
        view.setClass(app, StartActivity.class);
        StartActivity act = Robolectric.buildActivity(StartActivity.class, view).setup().get();
        // ainda não configurado: mostra a configuração e guarda o link
        assertNull(Shadows.shadowOf(act).getNextStartedService());
        List<String> texts = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), texts);
        assertTrue(hasTextContaining(texts, "Configuração rápida"));
        View finish = findClickable(act.getWindow().getDecorView(), "Concluir");
        assertNotNull(finish);
        finish.performClick();
        Intent svc = Shadows.shadowOf(act).getNextStartedService();
        assertNotNull(svc);
        assertEquals(OverlayService.ACTION_OPEN_BROWSER, svc.getAction());
        assertEquals("http://example.org/", svc.getStringExtra(OverlayService.EXTRA_URL));
        // esquema não web é ignorado
        assertNull(StartActivity.urlFromIntent(new Intent(Intent.ACTION_VIEW, Uri.parse("mailto:a@b.com"))));
        assertNull(StartActivity.urlFromIntent(new Intent(Intent.ACTION_MAIN)));
    }

    // ---------------- confirmação e barrinha ----------------

    @Test public void confirmDialogTextsInAllLanguages() {
        final List<String> ev = new ArrayList<>();
        ConfirmDialog.Listener l = new ConfirmDialog.Listener() {
            @Override public void onCancel() { ev.add("cancel"); }
            @Override public void onConfirm() { ev.add("confirm"); }
        };
        L.set("pt");
        ConfirmDialog pt = new ConfirmDialog(app, l);
        layout(pt, 1080, 1920);
        assertEquals("Você quer mesmo fechar?", pt.titleText());
        assertEquals("Cancelar", pt.cancelText());
        assertEquals("Fechar", pt.confirmText());
        pt.cancelButton().performClick();
        assertEquals("cancel", ev.get(0));
        pt.confirmButton().performClick();
        assertEquals("confirm", ev.get(1));
        // Voltar cancela
        pt.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK));
        assertEquals("cancel", ev.get(2));

        L.set("en");
        ConfirmDialog en = new ConfirmDialog(app, l);
        layout(en, 1080, 1920);
        assertEquals("Do you really want to close?", en.titleText());
        assertEquals("Cancel", en.cancelText());
        assertEquals("Close", en.confirmText());

        L.set("es");
        ConfirmDialog es = new ConfirmDialog(app, l);
        layout(es, 1080, 1920);
        assertEquals("¿De verdad quieres cerrar?", es.titleText());
        assertEquals("Cancelar", es.cancelText());
        assertEquals("Cerrar", es.confirmText());
        L.set("pt");
    }

    @Test public void miniBarBuildsAndNotifies() {
        final List<String> events = new ArrayList<>();
        L.set("pt");
        MiniBar bar = new MiniBar(app, new MiniBar.Listener() {
            @Override public void onRestore() { events.add("restore"); }
            @Override public void onCloseRequested() { events.add("closeRequested"); }
            @Override public void onDrag(int dx, int dy) { events.add("drag"); }
            @Override public void onDragEnd() { events.add("dragEnd"); }
        });
        bar.setTabCount(3);
        layout(bar, 600, 130);
        assertTrue(bar.getChildCount() >= 3);
        assertEquals(3, bar.tabCount());
        List<View> all = new ArrayList<>();
        collectViews(bar, all);
        View close = null;
        for (View v : all) {
            if (v instanceof IconView && "Fechar navegador".equals(String.valueOf(v.getContentDescription()))) {
                close = v;
                break;
            }
        }
        assertNotNull(close);
        close.performClick();
        assertTrue(events.contains("closeRequested"));
    }

    // ---------------- janela do navegador ----------------

    @Test public void browserSettingsGeometryAndSessionRoundTrip() {
        Settings st = Settings.get(app);
        st.clearBrowserSession();
        assertFalse(st.hasBrowserGeometry());
        assertNull(st.loadBrowserSession());
        st.saveBrowserGeometry(120, 340, 900, 1100, true);
        assertTrue(st.hasBrowserGeometry());
        assertEquals(120, st.browserX());
        assertEquals(340, st.browserY());
        assertEquals(900, st.browserW());
        assertEquals(1100, st.browserH());
        assertTrue(st.browserMaximized());
        st.saveBrowserGeometry(10, 20, 300, 400, false);
        assertFalse(st.browserMaximized());
        assertEquals(10, st.browserX());
        st.setMiniPos(33, 44);
        assertEquals(33, st.miniX());
        assertEquals(44, st.miniY());
        List<String> urls = new ArrayList<>();
        urls.add(AddressBar.HOME);
        urls.add("https://www.youtube.com/");
        urls.add("https://www.google.com/");
        st.saveBrowserSession(urls, 2);
        String[] sess = st.loadBrowserSession();
        assertNotNull(sess);
        assertEquals(4, sess.length);
        assertEquals("2", sess[0]);
        assertEquals(AddressBar.HOME, sess[1]);
        assertEquals("https://www.youtube.com/", sess[2]);
        assertEquals("https://www.google.com/", sess[3]);
        st.clearBrowserSession();
        assertNull(st.loadBrowserSession());
    }

    @Test public void browserWindowTabsAndControls() {
        final List<String> events = new ArrayList<>();
        Settings st = Settings.get(app);
        st.setHomePage("https://www.youtube.com/");
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        assertEquals(0, w.tabCount());
        assertNotNull(w.addTab(AddressBar.HOME, true));
        assertEquals(1, w.tabCount());
        assertEquals(AddressBar.HOME, w.activeUrl());
        assertEquals("google.com", AddressBar.display(w.activeUrl()));
        assertNotNull(w.addTab("https://www.youtube.com/", true));
        assertEquals(2, w.tabCount());
        assertEquals(1, w.activeIndex());
        assertEquals("https://www.youtube.com/", w.activeUrl());
        w.addTab("https://www.roblox.com/", false);
        w.addTab("https://www.wikipedia.org/", false);
        w.addTab("about:blank", false);
        assertEquals(5, w.tabCount());
        assertNull(w.addTab("https://example.com/", true));
        assertTrue(events.contains("toast:Máximo de 5 abas. Feche uma para abrir outra."));
        assertEquals(5, w.tabCount());
        // trocar de aba
        w.selectTab(0);
        assertEquals(0, w.activeIndex());
        assertEquals(AddressBar.HOME, w.activeUrl());
        // fechar a aba ativa
        w.closeTab(0);
        assertEquals(4, w.tabCount());
        assertEquals(0, w.activeIndex());
        assertEquals("https://www.youtube.com/", w.activeUrl());
        // fechar uma aba que não é a ativa
        w.selectTab(1);
        assertEquals("https://www.roblox.com/", w.activeUrl());
        w.closeTab(0);
        assertEquals(3, w.tabCount());
        assertEquals(0, w.activeIndex());
        assertEquals("https://www.roblox.com/", w.activeUrl());
        // abrir URL: a aba atual não é a página inicial, então abre nova aba
        w.openUrl("https://www.google.com/search?q=mm2");
        assertEquals(4, w.tabCount());
        assertEquals("https://www.google.com/search?q=mm2", w.activeUrl());
        // maximizar / restaurar
        assertFalse(w.isMaximized());
        w.setMaximized(true);
        assertTrue(w.isMaximized());
        w.setMaximized(false);
        assertFalse(w.isMaximized());
        // botão voltar do Android: sem histórico, minimiza
        assertTrue(w.handleBack());
        assertTrue(events.contains("min"));
        // fechar a última aba pede confirmação em vez de fechar direto
        events.remove("close");
        while (w.tabCount() > 1) w.closeTab(0);
        w.closeTab(0);
        assertTrue(events.contains("close"));
        w.destroy();
    }

    @Test public void browserWindowChromeIconsAndFocus() {
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        L.set("pt");
        assertNotNull(w.addTab(AddressBar.HOME, true));
        // campo de endereço com dica do Chrome
        assertEquals("Pesquisar ou digitar endereço", w.addressField().getHint().toString());
        assertTrue(w.addressField().isFocusable());
        assertTrue(w.addressField().isFocusableInTouchMode());
        // WebView configurado para login/cookies/captcha
        WebSettings s = w.activeSettings();
        assertNotNull(s);
        assertTrue(s.getJavaScriptEnabled());
        assertTrue(s.getDomStorageEnabled());
        assertTrue(s.getJavaScriptCanOpenWindowsAutomatically());
        assertTrue(s.getLoadsImagesAutomatically());
        String ua = s.getUserAgentString();
        assertNotNull(ua);
        assertFalse("UA ainda tem ; wv: " + ua, ua.contains("; wv"));
        assertFalse("UA ainda tem Version/4.0: " + ua, ua.contains("Version/4.0 "));
        // foco na barra de endereço (corrige o "não consigo digitar")
        w.focusAddress();
        assertTrue(w.addressHasFocus());
        assertTrue(w.addressText().contains("google.com"));
        assertTrue(events.contains("address"));
        // menu ⋮ e painéis
        assertFalse(w.isMenuOpen());
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
        assertTrue(w.isMenuOpen());
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
        assertFalse(w.isMenuOpen());
        // estrela de favorito na barra de endereço
        Settings st = Settings.get(app);
        st.clearBookmarks();
        assertFalse(st.isBookmarked(w.activeUrl()));
        w.destroy();
    }

    @Test public void browserWindowGamepad() {
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        assertNotNull(w.addTab(AddressBar.HOME, true));
        // START: minimiza (e, pelo serviço, alterna minimizada/aberta)
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_START)));
        assertTrue(events.contains("min"));
        // analógico: aparece o cursor de mouse e ele se move
        assertFalse(w.isCursorVisible());
        long now = SystemClock.uptimeMillis();
        MotionEvent js = joystick(now, 0.9f, -0.5f);
        assertTrue(w.dispatchGenericMotionEvent(js));
        js.recycle();
        assertTrue(w.isCursorVisible());
        float cx = w.cursorX(), cy = w.cursorY();
        MotionEvent js2 = joystick(now + 16, -0.9f, 0.5f);
        assertTrue(w.dispatchGenericMotionEvent(js2));
        js2.recycle();
        assertTrue("cursor deveria ter se movido", w.cursorX() != cx || w.cursorY() != cy);
        // D-pad cima/baixo = Page Up/Page Down; esquerda/direita = voltar/avançar
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
        // A clica no cursor; B volta (sem histórico → minimiza)
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A));
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_A));
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_B));
        int mins = 0;
        for (String e : events) if ("min".equals(e)) mins++;
        assertTrue("B deveria minimizar sem histórico", mins >= 2);
        // X abre o menu; Y abre nova aba
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
        assertTrue(w.isMenuOpen());
        int before = w.tabCount();
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_Y));
        assertEquals(before + 1, w.tabCount());
        w.destroy();
    }

    @Test public void keyAccessibilityStartKey() {
        KeyEvent down = new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_START);
        KeyEvent up = new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_START);
        assertTrue(KeyAccessibilityService.isStartKey(down));
        assertFalse(KeyAccessibilityService.isStartKey(up));
        assertFalse(KeyAccessibilityService.isStartKey(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A)));
        assertFalse(KeyAccessibilityService.isStartKey(null));
        assertFalse(KeyAccessibilityService.isEnabled(app));
    }

    // ---------------- serviço (janela flutuante) ----------------

    @Test public void overlayServiceFlow() {
        ShadowSettings.setCanDrawOverlays(true);
        OverlayService svc;
        try {
            svc = Robolectric.buildService(OverlayService.class).create().get();
        } catch (android.content.res.Resources.NotFoundException e) {
            // Config.NONE não tem tabela de recursos compilada: getString(R.string...) não resolve aqui.
            Assume.assumeNoException("Sem tabela de recursos no Robolectric (Config.NONE)", e);
            return;
        }
        Intent open = new Intent(svc, OverlayService.class).setAction(OverlayService.ACTION_OPEN_BROWSER)
                .putExtra(OverlayService.EXTRA_URL, "https://www.youtube.com/");
        svc.onStartCommand(open, 0, 1);
        assertTrue(OverlayService.running);
        assertTrue(OverlayService.browserOpen);
        assertFalse(OverlayService.browserMinimized);
        assertEquals("https://www.youtube.com/", svc.browserWindow().activeUrl());
        // janela focável e com ajuste de teclado (é o que corrige o "não consigo digitar")
        assertEquals(0, svc.browserParams().flags & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        assertEquals(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
                svc.browserParams().softInputMode & android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST);
        // tocar na barra de endereço mantém o foco nela (a janela não rouba o foco de volta)
        svc.browserWindow().focusAddress();
        ShadowLooper.idleMainLooper(200, TimeUnit.MILLISECONDS);
        assertTrue("o campo de endereço deveria continuar focado", svc.browserWindow().addressHasFocus());
        // START: minimiza → barrinha
        Intent tb = new Intent(svc, OverlayService.class).setAction(OverlayService.ACTION_TOGGLE_BROWSER);
        svc.onStartCommand(tb, 0, 2);
        assertFalse(OverlayService.browserOpen);
        assertTrue(OverlayService.browserMinimized);
        assertNotNull(svc.miniBarView());
        // START de novo: restaura
        svc.onStartCommand(tb, 0, 3);
        assertTrue(OverlayService.browserOpen);
        assertFalse(OverlayService.browserMinimized);
        assertNull(svc.miniBarView());
        // X da janela: pede confirmação no idioma escolhido
        L.set("pt");
        svc.requestCloseWithConfirm();
        assertTrue(svc.isConfirmShowing());
        assertNotNull(svc.currentDialog());
        assertEquals("Você quer mesmo fechar?", svc.currentDialog().titleText());
        // cancelar mantém tudo aberto
        svc.currentDialog().cancelButton().performClick();
        assertFalse(svc.isConfirmShowing());
        assertTrue(OverlayService.running);
        assertTrue(OverlayService.browserOpen);
        // confirmar fecha a janela e desliga o serviço
        svc.requestCloseWithConfirm();
        svc.currentDialog().confirmButton().performClick();
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
        assertFalse(OverlayService.browserOpen);
        assertFalse(OverlayService.browserMinimized);
        assertFalse(OverlayService.running);
        assertNull(svc.browserWindow());
        // desligar pela notificação
        OverlayService svc2 = Robolectric.buildService(OverlayService.class).create().get();
        svc2.onStartCommand(new Intent(svc2, OverlayService.class).setAction(OverlayService.ACTION_OPEN_BROWSER), 0, 4);
        assertTrue(OverlayService.running);
        svc2.onStartCommand(new Intent(svc2, OverlayService.class).setAction(OverlayService.ACTION_STOP), 0, 5);
        assertFalse(OverlayService.running);
        assertNull(svc2.browserWindow());
    }

    // ---------------- v2.1: auxiliares ----------------

    private static WebView findWebView(View root) {
        List<View> all = new ArrayList<>();
        collectViews(root, all);
        for (View v : all) if (v instanceof WebView) return (WebView) v;
        return null;
    }

    private static WebChromeClient.FileChooserParams chooserParams(final int mode, final String[] accept, final boolean capture) {
        return new WebChromeClient.FileChooserParams() {
            @Override public int getMode() { return mode; }
            @Override public String[] getAcceptTypes() { return accept; }
            @Override public boolean isCaptureEnabled() { return capture; }
            @Override public CharSequence getTitle() { return null; }
            @Override public String getFilenameHint() { return null; }
            @Override public Intent createIntent() { return new Intent(Intent.ACTION_GET_CONTENT); }
        };
    }

    private static final class FakePermissionRequest extends PermissionRequest {
        final String[] resources;
        int grants;
        int lastGrantCount;
        boolean denied;
        FakePermissionRequest(String... resources) { this.resources = resources; }
        @Override public Uri getOrigin() { return Uri.parse("https://chatgpt.com/"); }
        @Override public String[] getResources() { return resources; }
        @Override public void grant(String[] r) { grants++; lastGrantCount = r == null ? 0 : r.length; }
        @Override public void deny() { denied = true; }
    }

    /** Evento de analógico só com os eixos Z/RZ (comum em controles de gatilho). */
    private static MotionEvent triggers(long time, float z, float rz) {
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[1];
        props[0] = new MotionEvent.PointerProperties();
        props[0].id = 0;
        props[0].toolType = MotionEvent.TOOL_TYPE_UNKNOWN;
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        coords[0] = new MotionEvent.PointerCoords();
        coords[0].setAxisValue(MotionEvent.AXIS_Z, z);
        coords[0].setAxisValue(MotionEvent.AXIS_RZ, rz);
        return MotionEvent.obtain(time, time, MotionEvent.ACTION_MOVE, 1, props, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_JOYSTICK, 0);
    }

    private OverlayService newOverlay(String url) {
        ShadowSettings.setCanDrawOverlays(true);
        OverlayService svc;
        try {
            svc = Robolectric.buildService(OverlayService.class).create().get();
        } catch (android.content.res.Resources.NotFoundException e) {
            Assume.assumeNoException("Sem tabela de recursos no Robolectric (Config.NONE)", e);
            return null;
        }
        Intent open = new Intent(svc, OverlayService.class).setAction(OverlayService.ACTION_OPEN_BROWSER);
        if (url != null) open.putExtra(OverlayService.EXTRA_URL, url);
        svc.onStartCommand(open, 0, 1);
        return svc;
    }

    private static void stopOverlay(OverlayService svc) {
        if (svc == null) return;
        try {
            svc.onStartCommand(new Intent(svc, OverlayService.class).setAction(OverlayService.ACTION_STOP), 0, 99);
        } catch (Throwable ignored) {}
    }

    private static String clipText(Context ctx) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) return null;
        CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
        return cs == null ? null : cs.toString();
    }

    // ---------------- v2.1: seletor de arquivos (input type=file) ----------------

    @Test public void browserWindowFileChooserReturnsCallback() {
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        assertNotNull(w.addTab(AddressBar.HOME, true));
        WebSettings s = w.activeSettings();
        assertTrue("setAllowContentAccess deveria estar ligado", s.getAllowContentAccess());
        assertTrue("setAllowFileAccess deveria estar ligado", s.getAllowFileAccess());
        WebView web = findWebView(w);
        assertNotNull("WebView da aba não encontrado", web);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        assertNotNull(cc);
        // sem serviço (callback padrão): o pedido é concluído com null para o site não ficar travado
        final List<Uri[]> got = new ArrayList<>();
        ValueCallback<Uri[]> cb = new ValueCallback<Uri[]>() {
            @Override public void onReceiveValue(Uri[] v) { got.add(v); }
        };
        assertTrue(cc.onShowFileChooser(web, cb,
                chooserParams(WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE, new String[]{"image/*"}, true)));
        assertEquals(1, got.size());
        assertNull(got.get(0));
        assertTrue(events.contains("toast:Não foi possível abrir o seletor de arquivos."));
        w.destroy();
    }

    @Test public void browserWindowFileChooserDelegatesToHost() {
        final List<String> events = new ArrayList<>();
        final Object[] captured = new Object[4];
        BrowserWindow w;
        try {
            w = new BrowserWindow(app, new BrowserWindow.Callbacks() {
                @Override public void onDrag(int dx, int dy) { }
                @Override public void onDragEnd() { }
                @Override public void onResizeEdge(int edge, int dx, int dy) { }
                @Override public void onResizeEnd() { }
                @Override public void onMinimize() { events.add("min"); }
                @Override public void onMaximizeToggle() { }
                @Override public void onCloseRequested() { }
                @Override public void onTabsChanged() { }
                @Override public void onToast(String message) { events.add("toast:" + message); }
                @Override public void onExternalUrl(String url) { }
                @Override public void onAddressFocused() { }
                @Override public boolean onFileChooserRequested(ValueCallback<Uri[]> cb, String[] accept, boolean multiple, boolean capture) {
                    captured[0] = cb; captured[1] = accept; captured[2] = multiple; captured[3] = capture;
                    return true;
                }
            });
        } catch (Throwable t) {
            Assume.assumeNoException("WebView indisponível no Robolectric: " + t, t);
            return;
        }
        layout(w, 1000, 1400);
        assertNotNull(w.addTab(AddressBar.HOME, true));
        WebView web = findWebView(w);
        assertNotNull(web);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        ValueCallback<Uri[]> cb = new ValueCallback<Uri[]>() {
            @Override public void onReceiveValue(Uri[] v) { }
        };
        assertTrue(cc.onShowFileChooser(web, cb,
                chooserParams(WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE, new String[]{"image/*", "application/pdf"}, true)));
        assertSame(cb, captured[0]);
        assertArrayEquals(new String[]{"image/*", "application/pdf"}, (String[]) captured[1]);
        assertEquals(Boolean.TRUE, captured[2]);
        assertEquals(Boolean.TRUE, captured[3]);
        assertFalse("não deveria mostrar toast de erro quando o host trata", events.contains("toast:Não foi possível abrir o seletor de arquivos."));
        w.destroy();
    }

    @Test public void browserWindowSitePermissionCallbacks() {
        // padrão: nega (sem travar)
        final List<String> events = new ArrayList<>();
        BrowserWindow d = newBrowser(events);
        if (d == null) return;
        assertNotNull(d.addTab(AddressBar.HOME, true));
        WebView webD = findWebView(d);
        assertNotNull(webD);
        FakePermissionRequest prD = new FakePermissionRequest(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
        Shadows.shadowOf(webD).getWebChromeClient().onPermissionRequest(prD);
        assertTrue("callback padrão deveria negar", prD.denied);
        d.destroy();
        // com host: repassa pedido e cancelamento
        final List<String> calls = new ArrayList<>();
        BrowserWindow w;
        try {
            w = new BrowserWindow(app, new BrowserWindow.Callbacks() {
                @Override public void onDrag(int dx, int dy) { }
                @Override public void onDragEnd() { }
                @Override public void onResizeEdge(int edge, int dx, int dy) { }
                @Override public void onResizeEnd() { }
                @Override public void onMinimize() { }
                @Override public void onMaximizeToggle() { }
                @Override public void onCloseRequested() { }
                @Override public void onTabsChanged() { }
                @Override public void onToast(String message) { }
                @Override public void onExternalUrl(String url) { }
                @Override public void onAddressFocused() { }
                @Override public void onPermissionRequested(PermissionRequest request) {
                    calls.add("req:" + request.getResources().length);
                    request.deny();
                }
                @Override public void onPermissionCancelled(PermissionRequest request) { calls.add("cancel"); }
            });
        } catch (Throwable t) {
            Assume.assumeNoException("WebView indisponível no Robolectric: " + t, t);
            return;
        }
        layout(w, 1000, 1400);
        assertNotNull(w.addTab(AddressBar.HOME, true));
        WebView web = findWebView(w);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        FakePermissionRequest pr = new FakePermissionRequest(PermissionRequest.RESOURCE_AUDIO_CAPTURE, PermissionRequest.RESOURCE_VIDEO_CAPTURE);
        cc.onPermissionRequest(pr);
        assertEquals("req:2", calls.get(0));
        assertTrue(pr.denied);
        cc.onPermissionRequestCanceled(pr);
        assertEquals("cancel", calls.get(1));
        w.destroy();
    }

    @Test public void fileChooserHelperBuildsPickerIntent() {
        Intent one = FileChooserHelper.buildPickerIntent(FileChooserSpec.parse(new String[]{"image/*"}, false, false));
        assertEquals(Intent.ACTION_GET_CONTENT, one.getAction());
        assertTrue(one.hasCategory(Intent.CATEGORY_OPENABLE));
        assertEquals("image/*", one.getType());
        assertNull("um só tipo não precisa de EXTRA_MIME_TYPES", one.getStringArrayExtra(Intent.EXTRA_MIME_TYPES));
        assertFalse(one.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
        Intent many = FileChooserHelper.buildPickerIntent(FileChooserSpec.parse(new String[]{"image/*,application/pdf"}, true, false));
        assertEquals("*/*", many.getType());
        String[] m = many.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        assertNotNull(m);
        assertEquals(2, m.length);
        assertEquals("image/*", m[0]);
        assertEquals("application/pdf", m[1]);
        assertTrue(many.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
    }

    @Test public void fileChooserBridgeCancelsPreviousRequest() {
        FileChooserBridge.cancelPending();
        final List<Uri[]> a = new ArrayList<>();
        final List<Uri[]> b = new ArrayList<>();
        final List<Uri[]> c = new ArrayList<>();
        ValueCallback<Uri[]> cbA = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { a.add(v); } };
        ValueCallback<Uri[]> cbB = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { b.add(v); } };
        ValueCallback<Uri[]> cbC = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { c.add(v); } };
        int id1 = FileChooserBridge.register(cbA, null);
        int id2 = FileChooserBridge.register(cbB, null);
        assertNotEquals(id1, id2);
        assertEquals("o pedido anterior é concluído com null", 1, a.size());
        assertNull(a.get(0));
        assertTrue(FileChooserBridge.hasPending());
        assertEquals(id2, FileChooserBridge.pendingId());
        // id vencido é ignorado
        FileChooserBridge.deliver(id1, new Uri[]{Uri.parse("content://x/velho")});
        assertEquals(0, b.size());
        FileChooserBridge.deliver(id2, new Uri[]{Uri.parse("content://y/novo")});
        assertEquals(1, b.size());
        assertEquals(1, b.get(0).length);
        assertFalse(FileChooserBridge.hasPending());
        // fechar a janela cancela o que estiver pendente
        FileChooserBridge.register(cbC, null);
        FileChooserBridge.cancelPending();
        assertEquals(1, c.size());
        assertNull(c.get(0));
        assertFalse(FileChooserBridge.hasPending());
    }

    @Test public void overlayServiceFileChooserReturnsUris() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        BrowserWindow w = svc.browserWindow();
        assertNotNull(w);
        WebView web = findWebView(w);
        assertNotNull(web);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        final List<Uri[]> got = new ArrayList<>();
        ValueCallback<Uri[]> cb = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { got.add(v); } };
        boolean handled = cc.onShowFileChooser(web, cb,
                chooserParams(WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE, new String[]{"image/*", "application/pdf"}, false));
        assertTrue(handled);
        // janela escondida e sem toque/foco enquanto o seletor está na frente
        assertTrue(svc.isBrowserHiddenForSystemUi());
        assertEquals(View.INVISIBLE, w.getVisibility());
        assertTrue((svc.browserParams().flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        assertTrue((svc.browserParams().flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
        // Activity transparente iniciada
        Intent started = Shadows.shadowOf(svc).getNextStartedActivity();
        assertNotNull(started);
        assertEquals(FileChooserActivity.class.getName(), started.getComponent().getClassName());
        assertArrayEquals(new String[]{"image/*", "application/pdf"}, started.getStringArrayExtra(FileChooserActivity.EXTRA_ACCEPT));
        assertTrue(started.getBooleanExtra(FileChooserActivity.EXTRA_MULTIPLE, false));
        assertFalse(started.getBooleanExtra(FileChooserActivity.EXTRA_CAPTURE, true));
        assertTrue((started.getFlags() & Intent.FLAG_ACTIVITY_NEW_TASK) != 0);
        // a Activity abre o seletor do sistema
        FileChooserActivity act = Robolectric.buildActivity(FileChooserActivity.class, started).create().get();
        ShadowActivity.IntentForResult pick = Shadows.shadowOf(act).getNextStartedActivityForResult();
        assertNotNull(pick);
        assertEquals(Intent.ACTION_GET_CONTENT, pick.intent.getAction());
        assertTrue(pick.intent.hasCategory(Intent.CATEGORY_OPENABLE));
        assertEquals("*/*", pick.intent.getType());
        String[] mimes = pick.intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES);
        assertNotNull(mimes);
        assertEquals(2, mimes.length);
        assertTrue(pick.intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false));
        assertEquals(FileChooserActivity.REQ_PICK, pick.requestCode);
        // usuário escolhe 2 arquivos (ClipData)
        Uri u1 = Uri.parse("content://downloads/a.png");
        Uri u2 = Uri.parse("content://downloads/b.pdf");
        Intent result = new Intent();
        ClipData clip = ClipData.newRawUri("", u1);
        clip.addItem(new ClipData.Item(u2));
        result.setClipData(clip);
        act.onActivityResult(FileChooserActivity.REQ_PICK, Activity.RESULT_OK, result);
        assertEquals(1, got.size());
        assertNotNull(got.get(0));
        assertEquals(2, got.get(0).length);
        assertEquals(u1, got.get(0)[0]);
        assertEquals(u2, got.get(0)[1]);
        // janela volta a aparecer e aceita toque/foco
        assertFalse(svc.isBrowserHiddenForSystemUi());
        assertEquals(View.VISIBLE, w.getVisibility());
        assertEquals(0, svc.browserParams().flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        assertEquals(0, svc.browserParams().flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        assertFalse(FileChooserBridge.hasPending());
        stopOverlay(svc);
    }

    @Test public void overlayServiceFileChooserCancelledReturnsNull() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        BrowserWindow w = svc.browserWindow();
        WebView web = findWebView(w);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        final List<Uri[]> got = new ArrayList<>();
        ValueCallback<Uri[]> cb = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { got.add(v); } };
        assertTrue(cc.onShowFileChooser(web, cb, chooserParams(WebChromeClient.FileChooserParams.MODE_OPEN, new String[]{"image/*"}, false)));
        Intent started = Shadows.shadowOf(svc).getNextStartedActivity();
        FileChooserActivity act = Robolectric.buildActivity(FileChooserActivity.class, started).create().get();
        ShadowActivity.IntentForResult pick = Shadows.shadowOf(act).getNextStartedActivityForResult();
        assertEquals("image/*", pick.intent.getType());
        // usuário cancelou o seletor
        act.onActivityResult(FileChooserActivity.REQ_PICK, Activity.RESULT_CANCELED, null);
        assertEquals(1, got.size());
        assertNull(got.get(0));
        assertEquals(View.VISIBLE, w.getVisibility());
        assertFalse(svc.isBrowserHiddenForSystemUi());
        // fechar o serviço com pedido pendente também conclui com null (site não fica travado)
        final List<Uri[]> got2 = new ArrayList<>();
        ValueCallback<Uri[]> cb2 = new ValueCallback<Uri[]>() { @Override public void onReceiveValue(Uri[] v) { got2.add(v); } };
        cc.onShowFileChooser(web, cb2, chooserParams(WebChromeClient.FileChooserParams.MODE_OPEN, new String[]{"image/*"}, false));
        assertTrue(FileChooserBridge.hasPending());
        stopOverlay(svc);
        assertFalse(FileChooserBridge.hasPending());
        assertEquals(1, got2.size());
        assertNull(got2.get(0));
    }

    // ---------------- v2.1: câmera/microfone pedidos por sites ----------------

    @Test public void overlayServiceSitePermissionGrantedAndDenied() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        BrowserWindow w = svc.browserWindow();
        WebView web = findWebView(w);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        // pedido de microfone + câmera sem permissão do Android → diálogo do sistema
        FakePermissionRequest pr = new FakePermissionRequest(PermissionRequest.RESOURCE_AUDIO_CAPTURE, PermissionRequest.RESOURCE_VIDEO_CAPTURE);
        cc.onPermissionRequest(pr);
        assertTrue(svc.isBrowserHiddenForSystemUi());
        assertEquals(View.INVISIBLE, w.getVisibility());
        Intent permIntent = Shadows.shadowOf(svc).getNextStartedActivity();
        assertNotNull(permIntent);
        assertEquals(PermissionActivity.class.getName(), permIntent.getComponent().getClassName());
        String[] perms = permIntent.getStringArrayExtra(PermissionActivity.EXTRA_PERMISSIONS);
        assertArrayEquals(new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}, perms);
        PermissionActivity pa = Robolectric.buildActivity(PermissionActivity.class, permIntent).create().get();
        ShadowActivity.PermissionsRequest req = Shadows.shadowOf(pa).getLastRequestedPermission();
        assertNotNull(req);
        assertEquals(PermissionActivity.REQ_PERM, req.requestCode);
        assertArrayEquals(perms, req.requestedPermissions);
        // usuário concede → site liberado, janela volta
        pa.onRequestPermissionsResult(PermissionActivity.REQ_PERM, perms, new int[]{PackageManager.PERMISSION_GRANTED, PackageManager.PERMISSION_GRANTED});
        assertEquals(1, pr.grants);
        assertEquals(2, pr.lastGrantCount);
        assertFalse(pr.denied);
        assertFalse(svc.isBrowserHiddenForSystemUi());
        assertEquals(View.VISIBLE, w.getVisibility());
        // pedido de microfone negado → site negado + aviso
        ShadowToast.reset();
        FakePermissionRequest pr2 = new FakePermissionRequest(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
        cc.onPermissionRequest(pr2);
        Intent permIntent2 = Shadows.shadowOf(svc).getNextStartedActivity();
        String[] perms2 = permIntent2.getStringArrayExtra(PermissionActivity.EXTRA_PERMISSIONS);
        assertArrayEquals(new String[]{Manifest.permission.RECORD_AUDIO}, perms2);
        PermissionActivity pa2 = Robolectric.buildActivity(PermissionActivity.class, permIntent2).create().get();
        pa2.onRequestPermissionsResult(PermissionActivity.REQ_PERM, perms2, new int[]{PackageManager.PERMISSION_DENIED});
        assertTrue(pr2.denied);
        assertEquals(0, pr2.grants);
        ShadowLooper.idleMainLooper();
        assertEquals("O site pediu acesso ao microfone, mas a permissão foi negada.", ShadowToast.getTextOfLatestToast());
        assertEquals(View.VISIBLE, w.getVisibility());
        stopOverlay(svc);
    }

    @Test public void overlayServiceSitePermissionAlreadyGrantedAndUnsupported() {
        Shadows.shadowOf((android.app.Application) app).grantPermissions(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA);
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        BrowserWindow w = svc.browserWindow();
        WebView web = findWebView(w);
        WebChromeClient cc = Shadows.shadowOf(web).getWebChromeClient();
        FakePermissionRequest pr = new FakePermissionRequest(PermissionRequest.RESOURCE_AUDIO_CAPTURE, PermissionRequest.RESOURCE_VIDEO_CAPTURE);
        cc.onPermissionRequest(pr);
        assertEquals("já concedido: libera na hora", 1, pr.grants);
        assertEquals(2, pr.lastGrantCount);
        assertNull("não precisa abrir Activity", Shadows.shadowOf(svc).getNextStartedActivity());
        assertFalse(svc.isBrowserHiddenForSystemUi());
        assertEquals(View.VISIBLE, w.getVisibility());
        // recurso que o app não suporta (ex.: captura de tela) → nega sem pedir nada
        FakePermissionRequest pr2 = new FakePermissionRequest("android.webkit.resource.PROTECTED_MEDIA_ID");
        cc.onPermissionRequest(pr2);
        assertTrue(pr2.denied);
        assertEquals(0, pr2.grants);
        assertNull(Shadows.shadowOf(svc).getNextStartedActivity());
        // pedido nulo / sem recursos não quebra
        cc.onPermissionRequest(new FakePermissionRequest());
        assertNull(Shadows.shadowOf(svc).getNextStartedActivity());
        // cancelamento do WebView: libera a janela e conclui o pedido pendente
        final List<boolean[]> pend = new ArrayList<>();
        PermissionHelper.request(svc, new String[]{Manifest.permission.RECORD_AUDIO},
                new ValueCallback<boolean[]>() { @Override public void onReceiveValue(boolean[] v) { pend.add(v); } }, null);
        assertTrue(PermissionBridge.hasPending());
        cc.onPermissionRequestCanceled(pr);
        assertFalse(PermissionBridge.hasPending());
        assertEquals(1, pend.size());
        assertEquals(0, pend.get(0).length);
        stopOverlay(svc);
    }

    // ---------------- v2.1: seleção e cópia de texto ----------------

    @Test public void browserWindowSelectionCopyAndAddressBar() {
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        assertNotNull(w.addTab(AddressBar.HOME, true));
        assertFalse(w.isSelectionBarVisible());
        // texto selecionado na página (resultado do JS) → barra própria
        w.handleJsSelectionResult("\"hello world\"");
        assertTrue(w.isSelectionBarVisible());
        assertEquals("hello world", w.selectedText());
        View copy = findClickable(w, "Copiar");
        assertNotNull("botão Copiar da barra de seleção", copy);
        assertEquals(View.VISIBLE, copy.getVisibility());
        copy.performClick();
        assertEquals("hello world", clipText(app));
        assertFalse(w.isSelectionBarVisible());
        assertNull(w.selectedText());
        assertTrue(events.contains("toast:Copiado"));
        // sem seleção → esconde a barra
        w.handleJsSelectionResult("\"algum texto\"");
        assertTrue(w.isSelectionBarVisible());
        w.handleJsSelectionResult("null");
        assertFalse(w.isSelectionBarVisible());
        // "Selecionar tudo" na página não quebra
        w.handleJsSelectionResult("\"abc\"");
        View all = findClickable(w, "Selecionar tudo");
        assertNotNull(all);
        all.performClick();
        assertNull("Selecionar tudo na página limpa o texto guardado", w.selectedText());
        assertTrue("a barra continua à mão para copiar o que foi selecionado", w.isSelectionBarVisible());
        // Voltar com a barra aberta só esconde a barra (não minimiza)
        events.clear();
        w.handleJsSelectionResult("\"texto\"");
        assertTrue(w.isSelectionBarVisible());
        assertTrue(w.handleBack());
        assertFalse(w.isSelectionBarVisible());
        assertFalse("Voltar não deveria minimizar com a barra aberta", events.contains("min"));
        // barra do campo de endereço: long-press mostra Copiar / Colar / Selecionar tudo
        assertTrue(w.addressField().performLongClick());
        assertTrue(w.isSelectionBarVisible());
        View paste = findClickable(w, "Colar");
        assertNotNull(paste);
        assertEquals(View.VISIBLE, paste.getVisibility());
        ClipboardManager cm = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("url", "https://example.com/colado"));
        paste.performClick();
        assertTrue("endereço deveria conter o texto colado: " + w.addressText(), w.addressText().contains("https://example.com/colado"));
        assertFalse(w.isSelectionBarVisible());
        // na página, o botão Colar fica escondido
        w.handleJsSelectionResult("\"abc\"");
        View paste2 = findClickable(w, "Colar");
        assertNotNull(paste2);
        assertEquals(View.GONE, paste2.getVisibility());
        // botão ✕ esconde a barra
        View close = findClickable(w, "✕");
        assertNotNull(close);
        close.performClick();
        assertFalse(w.isSelectionBarVisible());
        // fechar aba / destruir com seleção aberta não quebra
        w.handleJsSelectionResult("\"abc\"");
        w.addTab("https://www.youtube.com/", true);
        w.handleJsSelectionResult("\"xyz\"");
        w.closeTab(1);
        assertFalse(w.isSelectionBarVisible());
        w.handleJsSelectionResult("\"abc\"");
        w.destroy();
    }

    // ---------------- v2.1: controle (janela + acessibilidade + diagnóstico) ----------------

    @Test public void browserWindowGamepadExtras() {
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        assertNotNull(w.addTab(AddressBar.HOME, true));
        // SELECT foca a barra de endereço
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_SELECT));
        assertTrue("SELECT deveria focar o endereço", w.addressHasFocus());
        // eixos Z/RZ também movem o cursor
        assertFalse(w.isCursorVisible());
        long now = SystemClock.uptimeMillis();
        MotionEvent t1 = triggers(now, 0.9f, -0.5f);
        assertTrue(w.dispatchGenericMotionEvent(t1));
        t1.recycle();
        assertTrue(w.isCursorVisible());
        float cx = w.cursorX(), cy = w.cursorY();
        MotionEvent t2 = triggers(now + 16, -0.9f, 0.5f);
        assertTrue(w.dispatchGenericMotionEvent(t2));
        t2.recycle();
        assertTrue("cursor deveria ter se movido com Z/RZ", w.cursorX() != cx || w.cursorY() != cy);
        // L1/R1 e PAGE_UP/PAGE_DOWN são aceitos sem quebrar
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_L1)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_R1)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PAGE_UP)));
        assertTrue(w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PAGE_DOWN)));
        w.destroy();
    }

    @Test public void keyAccessibilityGamepadButtonDetection() {
        // botões exclusivos de controle são reconhecidos mesmo sem a origem informada
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_B)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_Y)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_SELECT)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_L1)));
        assertTrue(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_R1)));
        // D-pad sem origem de controle é teclado: não interfere no app de baixo
        assertFalse(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)));
        assertFalse(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)));
        // D-pad com origem SOURCE_GAMEPAD é do controle
        KeyEvent padDown = new KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 0, 0, -1, 0, 0, InputDevice.SOURCE_GAMEPAD);
        assertTrue(KeyAccessibilityService.isGamepadButton(padDown));
        assertFalse(KeyAccessibilityService.isGamepadButton(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP)));
        assertFalse(KeyAccessibilityService.isGamepadButton(null));
        // botões do controle não fazem nada com o serviço desligado
        assertFalse(OverlayService.onGamepadKeyFromAccessibility(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 1L));
        assertFalse(OverlayService.onGamepadKeyFromAccessibility(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.ACTION_DOWN, 2L));
    }

    @Test public void overlayServiceGamepadTogglesWindowAndDeduplicates() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        assertTrue(OverlayService.running);
        assertTrue(OverlayService.browserOpen);
        // START: minimiza (vindo da janela)
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 1000L, "janela"));
        assertFalse(OverlayService.browserOpen);
        assertTrue(OverlayService.browserMinimized);
        // mesmo evento repetido (dedup): não alterna de novo
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 1000L, "janela"));
        assertTrue(OverlayService.browserMinimized);
        // botões comuns são ignorados com a janela minimizada
        assertFalse(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.ACTION_DOWN, 1010L, "janela"));
        // soltar o START é consumido
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_UP, 1001L, "janela"));
        // START de novo (pela acessibilidade, tempo novo): restaura
        assertTrue(OverlayService.onGamepadKeyFromAccessibility(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 2000L));
        assertTrue(OverlayService.browserOpen);
        assertFalse(OverlayService.browserMinimized);
        // SELECT pela acessibilidade foca o endereço
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.ACTION_DOWN, 3000L, "acessibilidade"));
        assertTrue(svc.browserWindow().addressHasFocus());
        // botão tratado pela janela
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_X, KeyEvent.ACTION_DOWN, 4000L, "janela"));
        assertTrue(svc.browserWindow().isMenuOpen());
        svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_X, KeyEvent.ACTION_DOWN, 4100L, "janela");
        assertFalse(svc.browserWindow().isMenuOpen());
        // tecla que não é do controle é ignorada
        assertFalse(svc.onGamepadKey(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.ACTION_DOWN, 5000L, "janela"));
        // soltar botão comum é consumido quando a janela está aberta
        assertTrue(svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.ACTION_UP, 5100L, "janela"));
        stopOverlay(svc);
        assertFalse(OverlayService.running);
        assertFalse(OverlayService.onGamepadKeyFromAccessibility(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 6000L));
    }

    @Test public void overlayServiceDiagnosticPanel() {
        Settings st = Settings.get(app);
        st.setDiagGamepad(true);
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        assertNotNull("painel de diagnóstico deveria aparecer", svc.diagPanelView());
        assertTrue(svc.diagPanelView() instanceof TextView);
        svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_X, KeyEvent.ACTION_DOWN, 777L, "janela");
        List<String> texts = new ArrayList<>();
        collectTexts(svc.diagPanelView(), texts);
        assertTrue("painel deveria mostrar o evento: " + texts, hasTextContaining(texts, "controle[janela]"));
        assertTrue("painel deveria registrar a ação e o tempo: " + texts, hasTextContaining(texts, "action=") && hasTextContaining(texts, "t=777"));
        assertTrue(hasTextContaining(texts, "Diagnostico do controle"));
        // desligar nos ajustes esconde o painel
        st.setDiagGamepad(false);
        svc.onSettingsChanged();
        ShadowLooper.idleMainLooper();
        assertNull(svc.diagPanelView());
        // e não registra mais nada
        svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_X, KeyEvent.ACTION_DOWN, 778L, "janela");
        assertNull(svc.diagPanelView());
        stopOverlay(svc);
        st.setDiagGamepad(false);
    }

    @Test public void startActivityVersionTapTogglesDiagnostic() {
        Settings st = Settings.get(app);
        st.setDiagGamepad(false);
        StartActivity act = Robolectric.buildActivity(StartActivity.class).setup().get();
        View ver = findClickable(act.getWindow().getDecorView(), "Mini Chrome 2.3");
        assertNotNull(ver);
        for (int i = 0; i < 6; i++) ver.performClick();
        assertFalse("6 toques ainda não ativam", st.diagGamepad());
        ver.performClick();
        assertTrue("7 toques ativam o diagnóstico oculto", st.diagGamepad());
        for (int i = 0; i < 7; i++) ver.performClick();
        assertFalse("mais 7 toques desativam", st.diagGamepad());
        // o menu continua sem falar de controle
        List<String> texts = new ArrayList<>();
        collectTexts(act.getWindow().getDecorView(), texts);
        assertFalse(hasTextContaining(texts, "controle"));
    }

    // ============================ v2.2 ============================


    /** v2.2: acha um TextView pelo texto exato e clica no ancestral clicável (linhas do menu). */
    private static boolean clickText(View root, String text) {
        java.util.List<TextView> all = new java.util.ArrayList<>();
        collectTvs(root, all);
        for (TextView tv : all) {
            if (!tv.getText().toString().equals(text)) continue;
            View v = tv;
            for (int i = 0; i < 5 && v != null; i++) {
                if (v.isClickable()) { v.performClick(); return true; }
                v = (v.getParent() instanceof View) ? (View) v.getParent() : null;
            }
        }
        return false;
    }
    private static void collectTvs(View v, java.util.List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTvs(g.getChildAt(i), out);
        }
    }
    @Test public void overlayNewWindowMenuAndLimit() {
        Settings st = Settings.get(app);
        st.clearWindowSessions();
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        try {
            assertEquals(1, svc.windowCount());
            BrowserWindow w1 = svc.browserWindow();
            assertNotNull(w1);
            // menu ⋮ → "Nova janela"
            w1.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
            assertTrue("menu aberto", w1.isMenuOpen());
            assertTrue("item Nova janela no menu", clickText(w1, "Nova janela"));
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertEquals("deveria haver 2 janelas", 2, svc.windowCount());
            assertNotSame(w1, svc.browserWindow());
            assertNotNull("segunda janela na hierarquia", svc.browserWindow().getParent());
            // mais duas até o limite de 4
            svc.openNewWindow(null);
            svc.openNewWindow(null);
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertEquals(OverlayService.MAX_WINDOWS, svc.windowCount());
            svc.openNewWindow(null);
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertEquals("não passa do limite", OverlayService.MAX_WINDOWS, svc.windowCount());
        } finally {
            stopOverlay(svc);
        }
    }

    @Test public void overlayCloseOneWindowKeepsOthers() {
        Settings st = Settings.get(app);
        st.clearWindowSessions();
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        try {
            svc.openNewWindow(null);
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertEquals(2, svc.windowCount());
            BrowserWindow first = svc.windowAt(0);
            BrowserWindow second = svc.windowAt(1);
            assertNotNull(first);
            assertNotNull(second);
            // pedir para fechar a janela ativa (segunda) mostra a confirmação
            svc.requestCloseWithConfirm();
            assertTrue(svc.isConfirmShowing());
            ConfirmDialog dlg = svc.currentDialog();
            assertNotNull(dlg);
            dlg.confirmButton().performClick();
            ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS);
            assertEquals("fechar uma não fecha a outra", 1, svc.windowCount());
            assertSame("a primeira janela continua", first, svc.windowAt(0));
            assertNull("a segunda foi removida", second.getParent());
            assertTrue(OverlayService.browserOpen);
            assertFalse(OverlayService.browserMinimized);
        } finally {
            stopOverlay(svc);
        }
    }

    @Test public void overlayMinimizeOneWindowKeepsOtherVisible() {
        Settings st = Settings.get(app);
        st.clearWindowSessions();
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        try {
            svc.openNewWindow(null);
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertEquals(2, svc.windowCount());
            // START minimiza a janela ativa (segunda)
            svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 500L, "janela");
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertTrue(svc.windowMinimized(1));
            assertFalse(svc.windowMinimized(0));
            assertTrue("ainda há janela visível", OverlayService.browserOpen);
            assertTrue("há janela minimizada", OverlayService.browserMinimized);
            assertNotNull("barrinha da janela minimizada", svc.miniBarAt(1));
            // START de novo restaura a janela ativa
            svc.onGamepadKey(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.ACTION_DOWN, 2000L, "janela");
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS);
            assertFalse(svc.windowMinimized(1));
        } finally {
            stopOverlay(svc);
        }
    }

    @Test public void overlayRotationKeepsWindowUsable() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        try {
            BrowserWindow w = svc.browserWindow();
            assertNotNull(w);
            assertNotNull(w.getParent());
            WindowManager.LayoutParams lp0 = svc.browserParams();
            assertTrue(lp0.width > 0 && lp0.height > 0);
            // gira para paisagem
            RuntimeEnvironment.setQualifiers("+land");
            svc.onConfigurationChanged(new android.content.res.Configuration());
            ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
            WindowManager.LayoutParams lp = svc.browserParams();
            assertNotNull(lp);
            assertTrue("janela continua com tamanho", lp.width > 0 && lp.height > 0);
            assertTrue("x dentro da tela", lp.x >= 0);
            assertTrue("y dentro da tela", lp.y >= 0);
            assertSame("a mesma janela (página não recriada)", w, svc.browserWindow());
            assertNotNull(w.getParent());
            assertEquals(View.VISIBLE, w.getVisibility());
            assertTrue(OverlayService.browserOpen);
            // volta para retrato
            RuntimeEnvironment.setQualifiers("+port");
            svc.onConfigurationChanged(new android.content.res.Configuration());
            ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
            WindowManager.LayoutParams lp2 = svc.browserParams();
            assertTrue(lp2.width > 0 && lp2.height > 0 && lp2.x >= 0 && lp2.y >= 0);
            assertSame(w, svc.browserWindow());
        } finally {
            stopOverlay(svc);
        }
    }

    @Test public void browserSuggestionsFromHistoryAndRemote() {
        Settings st = Settings.get(app);
        st.clearSearchHistory();
        st.addSearchHistory("mm2 valores");
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        w.focusAddress();
        w.showSuggestions("mm2");
        assertTrue("lista de sugestões deveria abrir", w.isSuggestOpen());
        assertTrue(w.suggestionItems().contains("mm2 valores"));
        w.applyRemoteSuggestions("mm2", java.util.Arrays.asList("mm2 trade", "mm2 valores", "mm2 wiki"));
        assertTrue(w.suggestionItems().contains("mm2 trade"));
        assertTrue(w.suggestionItems().contains("mm2 wiki"));
        assertEquals("sem repetir", 3, w.suggestionItems().size());
        // escolher uma sugestão pesquisa no Google
        w.chooseSuggestion("mm2 trade");
        assertFalse("a lista fecha depois de escolher", w.isSuggestOpen());
        assertTrue("barra mostra a busca: " + w.addressText(), w.addressText().contains("mm2"));
        assertNotNull(w.activeUrl());
        assertTrue("vira busca no Google", w.activeUrl().contains("google.com/search"));
        // endereço não abre sugestões de pesquisa
        w.showSuggestions("darkvalues-mm2.pages.dev");
        assertFalse(w.isSuggestOpen());
        // limpar histórico
        w.showSuggestions("mm2");
        assertTrue(w.isSuggestOpen());
        st.clearSearchHistory();
        w.showSuggestions("mm2");
        assertTrue(w.suggestionItems().isEmpty());
    }

    @Test public void browserTransfersPanelShowsDownloads() {
        Settings st = Settings.get(app);
        st.clearDownloads();
        List<com.thedarkone.minichrome.Downloads.Entry> list = new ArrayList<>();
        com.thedarkone.minichrome.Downloads.Entry e = new com.thedarkone.minichrome.Downloads.Entry(5L, "foto.png", "https://exemplo.com/foto.png", "image/png", 1700000000000L);
        e.total = 2048; e.done = 2048; e.status = com.thedarkone.minichrome.Downloads.STATUS_DONE;
        list.add(e);
        st.saveDownloads(list);
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
        assertTrue("menu aberto", w.isMenuOpen());
        assertTrue("item Transferências no menu", clickText(w, "Transferências"));
        assertTrue(w.isTransfersOpen());
        List<String> texts = new ArrayList<>();
        collectTexts(w, texts);
        assertTrue("mostra o nome do arquivo: " + texts, hasTextContaining(texts, "foto.png"));
        assertTrue("mostra concluído e tamanho: " + texts, hasTextContaining(texts, "Concluído") && hasTextContaining(texts, "2,0 KB"));
        assertTrue("botão Abrir", clickText(w, "Abrir"));
        assertTrue("botão Remover", clickText(w, "Remover"));
        assertTrue("lista vazia depois de remover", st.downloads().isEmpty());
        ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS);
        List<String> texts2 = new ArrayList<>();
        collectTexts(w, texts2);
        assertTrue("painel vazio: " + texts2, hasTextContaining(texts2, "Nenhuma transferência."));
        w.setTransfersOpen(false);
        assertFalse(w.isTransfersOpen());
    }

    @Test public void passwordsSaveFillAndRemove() {
        com.thedarkone.minichrome.PasswordStore ps = com.thedarkone.minichrome.PasswordStore.get(app);
        ps.clear();
        ps.save("https://exemplo.com/login", "ana@exemplo.com", "segredo123");
        com.thedarkone.minichrome.PasswordStore.Entry saved = ps.find("exemplo.com");
        assertNotNull("senha salva encontrada pelo host", saved);
        assertEquals("ana@exemplo.com", saved.user);
        assertEquals("segredo123", saved.pass);
        assertEquals("criptografada (não guarda texto puro no arquivo)", false, app.getSharedPreferences("mc_passwords", Context.MODE_PRIVATE).getAll().toString().contains("segredo123"));
        final List<String> events = new ArrayList<>();
        BrowserWindow w = newBrowser(events);
        if (w == null) return;
        w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X));
        assertTrue("menu aberto", w.isMenuOpen());
        assertTrue("item Senhas salvas", clickText(w, "Senhas salvas"));
        assertTrue(w.isPasswordsOpen());
        List<String> texts = new ArrayList<>();
        collectTexts(w, texts);
        assertTrue(hasTextContaining(texts, "exemplo.com"));
        assertTrue(hasTextContaining(texts, "ana@exemplo.com"));
        assertFalse("a senha não aparece escrita: " + texts, hasTextContaining(texts, "segredo123"));
        assertTrue(clickText(w, "Remover"));
        assertNull("senha removida", ps.find("exemplo.com"));
        ps.clear();
    }

    @Test public void fileStoreSanitizesAndCopies() throws Exception {
        assertEquals("foto.png", com.thedarkone.minichrome.FileStore.sanitizeName("../../foto.png"));
        assertEquals("image/png", com.thedarkone.minichrome.FileStore.mimeForName("FOTO.PNG"));
        assertTrue(com.thedarkone.minichrome.FileStore.sanitizeName("a b:c*d?.jpg").indexOf(':') < 0);
        java.io.File dir = new java.io.File(app.getCacheDir(), "uploads_test_" + System.nanoTime());
        assertTrue(dir.mkdirs());
        String n1 = com.thedarkone.minichrome.FileStore.uniqueName(dir, "doc.pdf");
        assertEquals("doc.pdf", n1);
        assertTrue(new java.io.File(dir, n1).createNewFile());
        assertEquals("doc_1.pdf", com.thedarkone.minichrome.FileStore.uniqueName(dir, "doc.pdf"));
    }

    // ---------------- v2.3: otimizações ----------------

    @Test public void transfersPanelUpdatesRowInPlaceAndPollOnlyWhileRunning() {
        Settings st = Settings.get(app);
        st.clearDownloads();
        List<Downloads.Entry> list = new ArrayList<>();
        Downloads.Entry run = new Downloads.Entry(7L, "video.mp4", "https://exemplo.com/video.mp4", "video/mp4", 1700000000000L);
        run.total = 1000; run.done = 200; run.status = Downloads.STATUS_RUNNING;
        Downloads.Entry done = new Downloads.Entry(8L, "foto.png", "https://exemplo.com/foto.png", "image/png", 1700000001000L);
        done.total = 2048; done.done = 2048; done.status = Downloads.STATUS_DONE;
        list.add(run);
        list.add(done);
        st.saveDownloads(list);
        BrowserWindow w = newBrowser(new ArrayList<String>());
        if (w == null) return;
        w.setTransfersOpen(true);
        assertTrue("com download em andamento o polling fica ativo", w.isTransfersPolling());
        assertEquals("duas linhas montadas", 2, w.transferRowCount());
        List<TextView> tvs = new ArrayList<>();
        collectTvs(w, tvs);
        TextView detail = null;
        for (TextView t : tvs) {
            if (t.getText() != null && t.getText().toString().contains("Baixando")) { detail = t; break; }
        }
        assertNotNull("linha 'Baixando…' presente", detail);
        assertTrue("mostra 20%: " + detail.getText(), detail.getText().toString().contains("20%"));
        // só o progresso mudou (mesmo status): a linha é atualizada no lugar, sem recriar views
        run.done = 600;
        st.saveDownloads(list);
        w.updateTransfersPanel();
        assertEquals("não recria linhas", 2, w.transferRowCount());
        assertTrue("mesma TextView atualizada: " + detail.getText(), detail.getText().toString().contains("60%"));
        int baixando = 0;
        List<TextView> tvs2 = new ArrayList<>();
        collectTvs(w, tvs2);
        for (TextView t : tvs2) if (t.getText() != null && t.getText().toString().contains("Baixando")) baixando++;
        assertEquals("continua existindo uma única linha de progresso", 1, baixando);
        // status mudou (terminou): aí sim a lista é refeita
        run.done = run.total; run.status = Downloads.STATUS_DONE;
        st.saveDownloads(list);
        w.updateTransfersPanel();
        assertEquals(2, w.transferRowCount());
        List<String> texts = new ArrayList<>();
        collectTexts(w, texts);
        assertFalse("não mostra mais Baixando: " + texts, hasTextContaining(texts, "Baixando"));
        // sem download em andamento, o polling para
        w.setTransfersOpen(false);
        w.setTransfersOpen(true);
        assertFalse("sem download ativo não há polling", w.isTransfersPolling());
        // o listener do DownloadsManager atualiza o painel sozinho (sem polling)
        DownloadsManager.clear(app);
        List<String> texts3 = new ArrayList<>();
        collectTexts(w, texts3);
        assertTrue("painel vazio pelo listener: " + texts3, hasTextContaining(texts3, "Nenhuma transferência."));
        w.setTransfersOpen(false);
    }

    @Test public void screenOffStopsRotationFallbackAndScreenOnResumes() {
        OverlayService svc = newOverlay(null);
        if (svc == null) return;
        try {
            assertTrue("fallback agendado com janela e tela ligada", svc.isRotateFallbackScheduled());
            assertTrue(svc.isScreenOn());
            app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_OFF));
            ShadowLooper.idleMainLooper();
            assertFalse("tela apagada", svc.isScreenOn());
            assertFalse("sem fallback com tela apagada", svc.isRotateFallbackScheduled());
            app.sendBroadcast(new Intent(Intent.ACTION_SCREEN_ON));
            ShadowLooper.idleMainLooper();
            assertTrue("tela ligada de novo", svc.isScreenOn());
            assertTrue("fallback volta com tela ligada", svc.isRotateFallbackScheduled());
        } finally {
            stopOverlay(svc);
        }
    }

    @Test public void fileStoreCopiesLargeFileInBackgroundWithProgress() throws Exception {
        java.io.File src = new java.io.File(app.getCacheDir(), "grande_" + System.nanoTime() + ".bin");
        byte[] data = new byte[300 * 1024];
        new java.util.Random(42).nextBytes(data);
        java.io.FileOutputStream fos = new java.io.FileOutputStream(src);
        fos.write(data);
        fos.close();
        final List<String> progressEvents = new ArrayList<>();
        final Uri[] doneUri = {null};
        final boolean[] done = {false};
        FileStore.CopyTask task = FileStore.copyToUploadsMaybeAsync(app, Uri.fromFile(src),
                new FileStore.Progress() {
                    @Override public void onProgress(long d, long total) { progressEvents.add(d + "/" + total); }
                },
                new FileStore.Done() {
                    @Override public void onDone(Uri uri) { done[0] = true; doneUri[0] = uri; }
                });
        assertTrue("arquivo grande continua em segundo plano", task.pending);
        long waitUntil = System.currentTimeMillis() + 8000;
        while (!done[0] && System.currentTimeMillis() < waitUntil) {
            Thread.sleep(25);
            ShadowLooper.idleMainLooper();
        }
        assertTrue("conclusão chamada na thread principal", done[0]);
        assertNotNull("uri do provider", doneUri[0]);
        assertEquals(MiniFilesProvider.AUTHORITY, doneUri[0].getAuthority());
        java.io.File out = new java.io.File(FileStore.uploadsDir(app), doneUri[0].getLastPathSegment());
        assertEquals("tamanho copiado", data.length, out.length());
        byte[] copied = new byte[data.length];
        java.io.FileInputStream fis = new java.io.FileInputStream(out);
        int read = 0;
        while (read < copied.length) {
            int n = fis.read(copied, read, copied.length - read);
            if (n <= 0) break;
            read += n;
        }
        fis.close();
        assertEquals("bytes copiados", read, data.length);
        assertTrue("conteúdo idêntico", java.util.Arrays.equals(data, copied));
        assertFalse("houve progresso reportado", progressEvents.isEmpty());
        // arquivo pequeno: resolvido na hora (síncrono), como na v2.2
        java.io.File small = new java.io.File(app.getCacheDir(), "pequeno_" + System.nanoTime() + ".txt");
        java.io.FileOutputStream f2 = new java.io.FileOutputStream(small);
        f2.write("abc".getBytes());
        f2.close();
        final boolean[] called = {false};
        FileStore.CopyTask t2 = FileStore.copyToUploadsMaybeAsync(app, Uri.fromFile(small), null,
                new FileStore.Done() { @Override public void onDone(Uri uri) { called[0] = true; } });
        assertFalse(t2.pending);
        assertNotNull("pequeno pronto na hora", t2.uri);
        assertFalse("pequeno não usa callback assíncrono", called[0]);
        // limpeza de uploads antigos
        java.io.File old = new java.io.File(FileStore.uploadsDir(app), "velho.bin");
        old.createNewFile();
        old.setLastModified(System.currentTimeMillis() - 48L * 3600 * 1000);
        FileStore.prune(app, 24L * 3600 * 1000, 200L * 1024 * 1024);
        assertFalse("arquivo com mais de 24 h removido", old.exists());
        assertTrue("arquivo novo preservado", out.exists());
    }
}
