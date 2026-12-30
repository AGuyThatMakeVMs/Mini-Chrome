package com.thedarkone.minichrome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Serviço em primeiro plano que desenha SOMENTE a janela flutuante do Mini Chrome (navegador)
 * por cima dos outros apps, e a barrinha que a substitui quando ela é minimizada.
 * Não há bolinha, painel, valores, trade nem miras.
 */
public class OverlayService extends Service implements Settings.Listener {
    public static final String ACTION_START = "com.thedarkone.minichrome.action.START";
    public static final String ACTION_STOP = "com.thedarkone.minichrome.action.STOP";
    public static final String ACTION_OPEN_BROWSER = "com.thedarkone.minichrome.action.OPEN_BROWSER";
    public static final String ACTION_SHOW_BROWSER = "com.thedarkone.minichrome.action.SHOW_BROWSER";
    public static final String ACTION_TOGGLE_BROWSER = "com.thedarkone.minichrome.action.TOGGLE_BROWSER";
    public static final String ACTION_CLOSE_BROWSER = "com.thedarkone.minichrome.action.CLOSE_BROWSER";
    public static final String EXTRA_URL = "url";
    private static final String CHANNEL_ID = "mc_overlay";
    private static final int NOTIF_ID = 2001;

    public static volatile boolean running = false;
    /** Janela do navegador aberta (visível). */
    public static volatile boolean browserOpen = false;
    /** Navegador minimizado na barrinha. */
    public static volatile boolean browserMinimized = false;

    /** Instância ativa (usada pela acessibilidade para entregar botões do controle). */
    private static volatile OverlayService instance;

    private WindowManager wm;
    private Settings settings;
    private Ui ui;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int screenW = 1080, screenH = 1920;
    private int insetTop = 0, insetBottom = 0;
    private boolean foregroundStarted = false;

    // ---- navegador ----
    private BrowserWindow browser;
    private WindowManager.LayoutParams browserLp;
    private final BrowserGeometry geo = new BrowserGeometry();
    private MiniBar miniBar;
    private WindowManager.LayoutParams miniLp;
    private boolean restoringSession = false;
    private boolean closing = false;

    // ---- confirmação de fechar ----
    private ConfirmDialog confirmDialog;
    private WindowManager.LayoutParams confirmLp;

    /** Runnable pendente de animação (remoção da janela depois de minimizar/fechar). */
    private Runnable pendingDetach;

    // ---- v2.1: seletor de arquivos / permissões de sites / controle ----
    /** Janela escondida temporariamente porque uma Activity do sistema (seletor de arquivos, permissões) está na frente. */
    private boolean hiddenForSystemUi = false;
    private int lastGpCode = 0;
    private long lastGpTime = -1;
    private TextView diagView;
    private WindowManager.LayoutParams diagLp;
    private final List<String> diagLines = new ArrayList<>();

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        settings = Settings.get(this);
        L.init(this);
        L.set(settings.language());
        ui = new Ui(this, settings);
        updateScreenSize();
        createChannel();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null && intent.getAction() != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            shutdown();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!android.provider.Settings.canDrawOverlays(this)) {
            toast(L.s("Permita \"Sobrepor a outros apps\" para usar a janela do Mini Chrome."));
            stopSelf();
            return START_NOT_STICKY;
        }
        ensureForeground();
        settings.addListener(this);
        if (!running) startOverlay();
        if (settings.diagGamepad()) showDiagPanel(); else hideDiagPanel();
        String url = intent != null ? intent.getStringExtra(EXTRA_URL) : null;
        if (ACTION_OPEN_BROWSER.equals(action)) {
            openBrowser(url);
        } else if (ACTION_SHOW_BROWSER.equals(action)) {
            if (browser == null) openBrowser(url);
            else if (browserMinimized) restoreBrowser();
            else bringBrowserToFront();
        } else if (ACTION_TOGGLE_BROWSER.equals(action)) {
            toggleBrowser();
        } else if (ACTION_CLOSE_BROWSER.equals(action)) {
            closeBrowser();
        }
        return START_STICKY;
    }

    private void ensureForeground() {
        if (foregroundStarted) return;
        Notification n = buildNotification();
        startForeground(NOTIF_ID, n);
        foregroundStarted = true;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, L.s("Mini Chrome"), NotificationManager.IMPORTANCE_LOW);
            ch.setDescription(L.s("Mantém a janela do Mini Chrome aberta por cima dos outros apps."));
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, StartActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, OverlayService.class).setAction(ACTION_STOP);
        PendingIntent sp = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent web = new Intent(this, OverlayService.class).setAction(ACTION_SHOW_BROWSER);
        PendingIntent wp = PendingIntent.getService(this, 2, web,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String text = browserMinimized && !browserOpen
                ? L.s("Mini Chrome minimizado.")
                : L.s("Janela do Mini Chrome aberta.");
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL_ID);
        else b = new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_dv)
                .setContentTitle(L.s("Mini Chrome ativo"))
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setColor(ui != null ? ui.accent : 0xFF35E0C2)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,
                        L.s("Desligar"), sp).build())
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_view,
                        L.s("Navegador"), wp).build());
        return b.build();
    }

    private void updateNotification() {
        if (!foregroundStarted) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification());
        } catch (Throwable ignored) {}
    }

    // ---------------- ciclo de vida da sobreposição ----------------

    private void startOverlay() {
        running = true;
        updateScreenSize();
        ui = new Ui(this, settings);
    }

    private void updateScreenSize() {
        if (Build.VERSION.SDK_INT >= 30) {
            android.util.DisplayMetrics m = getResources().getDisplayMetrics();
            screenW = m.widthPixels;
            screenH = m.heightPixels;
            insetTop = statusBarHeight();
            insetBottom = navBarHeight();
            try {
                android.view.WindowMetrics wmetrics = wm.getCurrentWindowMetrics();
                Rect b = wmetrics.getBounds();
                screenW = b.width();
                screenH = b.height();
                WindowInsets wi = wmetrics.getWindowInsets();
                android.graphics.Insets bars = wi.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
                android.graphics.Insets cut = wi.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout());
                insetTop = Math.max(bars.top, cut.top);
                insetBottom = bars.bottom;
            } catch (Throwable ignored) {}
        } else {
            android.util.DisplayMetrics m = new android.util.DisplayMetrics();
            wm.getDefaultDisplay().getRealMetrics(m);
            screenW = m.widthPixels;
            screenH = m.heightPixels;
            insetTop = statusBarHeight();
            insetBottom = navBarHeight();
        }
        geo.setScreen(screenW, screenH, insetTop, insetBottom);
        geo.setMinSize(BrowserGeometry.minWidthPx(getResources().getDisplayMetrics().density),
                BrowserGeometry.minHeightPx(getResources().getDisplayMetrics().density));
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private int navBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    // ---------------- janela do navegador ----------------

    private final BrowserWindow.Callbacks browserCb = new BrowserWindow.Callbacks() {
        @Override public void onDrag(int dx, int dy) {
            geo.moveBy(dx, dy);
            applyBrowserLayout();
        }
        @Override public void onDragEnd() { saveBrowserGeometry(); }
        @Override public void onResizeEdge(int edge, int dx, int dy) {
            geo.resizeByEdge(edge, dx, dy);
            applyBrowserLayout();
        }
        @Override public void onResizeEnd() { saveBrowserGeometry(); }
        @Override public void onMinimize() { minimizeBrowser(); }
        @Override public void onMaximizeToggle() {
            geo.toggleMaximized();
            applyBrowserLayout();
            saveBrowserGeometry();
        }
        @Override public void onCloseRequested() { requestCloseWithConfirm(); }
        @Override public void onTabsChanged() {
            if (restoringSession || browser == null) return;
            settings.saveBrowserSession(browser.tabUrls(), browser.activeIndex());
            if (miniBar != null) miniBar.setTabCount(Math.max(1, browser.tabCount()));
        }
        @Override public void onToast(String message) { toast(message); }
        @Override public void onExternalUrl(String url) { openExternal(url); }
        @Override public void onAddressFocused() { ensureBrowserFocus(); }
        @Override public boolean onFileChooserRequested(ValueCallback<Uri[]> callback, String[] acceptTypes,
                                                        boolean multiple, boolean capture) {
            return handleFileChooser(callback, acceptTypes, multiple, capture);
        }
        @Override public void onPermissionRequested(PermissionRequest request) { handleSitePermission(request); }
        @Override public void onPermissionCancelled(PermissionRequest request) {
            PermissionBridge.cancelPending();
            showAfterSystemUi();
        }
        @Override public boolean onGamepadKey(int keyCode, int action, long eventTime) {
            return OverlayService.this.onGamepadKey(keyCode, action, eventTime, "janela");
        }
        @Override public void onGamepadMotion(float ax, float ay) {
            diag("eixos: x=" + fmt(ax) + " y=" + fmt(ay));
        }
        @Override public void onVoicePermissionRequested() { requestVoicePermission(); }
    };

    private void initGeometry() {
        if (settings.hasBrowserGeometry()) {
            geo.restore(settings.browserX(), settings.browserY(), settings.browserW(), settings.browserH(),
                    settings.browserMaximized());
        } else {
            geo.placeDefault();
        }
    }

    /** Abre a janela do navegador (ou restaura, se estiver minimizada) e carrega a URL, se houver. */
    private void openBrowser(String url) {
        if (!running || closing) return;
        if (browser == null) {
            if (!createBrowserWindow()) return;
        }
        if (browserMinimized) restoreBrowser();
        if (url != null && !url.trim().isEmpty()) browser.openUrl(url.trim());
        bringBrowserToFront();
    }

    private boolean createBrowserWindow() {
        initGeometry();
        browser = new BrowserWindow(this, browserCb);
        browserLp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        browserLp.gravity = Gravity.TOP | Gravity.START;
        // Janela focável + ajuste de teclado: indispensável para digitar na barra de endereço.
        browserLp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED;
        if (Build.VERSION.SDK_INT >= 28) {
            browserLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        applyBrowserLayoutToParams();
        browser.setAlpha(0f);
        browser.setScaleX(0.86f);
        browser.setScaleY(0.86f);
        try {
            wm.addView(browser, browserLp);
        } catch (Throwable e) {
            toast(L.s("Não foi possível abrir a janela do navegador."));
            try { browser.destroy(); } catch (Throwable ignored) {}
            browser = null;
            browserLp = null;
            return false;
        }
        browserOpen = true;
        browserMinimized = false;
        closing = false;
        restoreOrStartTabs();
        browser.setWindowInsets(insetTop, insetBottom);
        browser.setMaximized(geo.maximized());
        // Animação de abrir: surge do centro com fade + leve zoom.
        try {
            browser.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
        } catch (Throwable ignored) {}
        settleLater(browser);
        try { browser.requestFocus(); } catch (Throwable ignored) {}
        updateNotification();
        return true;
    }

    /** Garante que a janela termina a animação visível mesmo se o animador for interrompido. */
    private void settleLater(final BrowserWindow w) {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (browser != w) return;
                try {
                    if (w.getAlpha() < 1f) w.setAlpha(1f);
                    if (w.getScaleX() < 1f) { w.setScaleX(1f); w.setScaleY(1f); }
                } catch (Throwable ignored) {}
            }
        }, 240);
    }

    private void restoreOrStartTabs() {
        String[] sess = settings.loadBrowserSession();
        restoringSession = true;
        try {
            boolean restored = false;
            if (sess != null && sess.length >= 2) {
                int active = 0;
                try { active = Integer.parseInt(sess[0].trim()); } catch (Exception ignored) {}
                for (int i = 1; i < sess.length && i <= BrowserWindow.MAX_TABS; i++) {
                    String u = sess[i];
                    if (u == null || u.isEmpty()) continue;
                    if (browser.addTab(u, false) != null) restored = true;
                }
                if (restored) {
                    browser.selectTab(clamp(active, 0, Math.max(0, browser.tabCount() - 1)));
                }
            }
            if (!restored) browser.addTab(settings.homePage(), true);
        } catch (Throwable ignored) {
        } finally {
            restoringSession = false;
        }
    }

    private void applyBrowserLayoutToParams() {
        BrowserGeometry.Rect r = geo.current();
        browserLp.x = r.x;
        browserLp.y = r.y;
        browserLp.width = r.w;
        browserLp.height = r.h;
        if (geo.maximized()) {
            browserLp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        } else {
            browserLp.flags &= ~(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        }
    }

    private void applyBrowserLayout() {
        if (browser == null || browserLp == null) return;
        applyBrowserLayoutToParams();
        browser.setWindowInsets(insetTop, insetBottom);
        browser.setMaximized(geo.maximized());
        try { wm.updateViewLayout(browser, browserLp); } catch (Exception ignored) {}
    }

    /**
     * Reaplica o layout da janela quando o campo de endereço é focado, para o gerenciador de janelas
     * reconhecer a janela como focável e abrir o teclado. Não chama requestFocus() na raiz: isso
     * tiraria o foco do próprio campo de endereço e fecharia o teclado.
     */
    private void ensureBrowserFocus() {
        if (browser == null || browserLp == null) return;
        handler.post(new Runnable() {
            @Override public void run() {
                if (browser == null || browserLp == null) return;
                try {
                    if (browser.getParent() != null) wm.updateViewLayout(browser, browserLp);
                } catch (Throwable ignored) {}
            }
        });
    }

    /** Traz a janela para a frente da pilha de sobreposições (sem recriar). */
    private void bringBrowserToFront() {
        if (browser == null || browserLp == null || closing) return;
        try {
            if (browser.getParent() != null) wm.updateViewLayout(browser, browserLp);
        } catch (Exception ignored) {}
    }

    private void saveBrowserGeometry() {
        if (browser == null) return;
        settings.saveBrowserGeometry(geo.x(), geo.y(), geo.w(), geo.h(), geo.maximized());
    }

    private void cancelPendingDetach() {
        if (pendingDetach != null) {
            handler.removeCallbacks(pendingDetach);
            pendingDetach = null;
        }
    }

    /** Minimiza: a janela some com fade/zoom e a barrinha aparece no lugar. */
    private void minimizeBrowser() {
        if (browser == null || closing) return;
        hiddenForSystemUi = false;
        if (geo.maximized()) saveBrowserGeometry();
        try { browser.hideKeyboardNow(); } catch (Throwable ignored) {}
        cancelPendingDetach();
        browserOpen = false;
        browserMinimized = true;
        final BrowserWindow w = browser;
        try {
            w.animate().alpha(0f).scaleX(0.82f).scaleY(0.82f)
                    .setDuration(150).setInterpolator(new DecelerateInterpolator()).start();
        } catch (Throwable ignored) {}
        pendingDetach = new Runnable() {
            @Override public void run() {
                pendingDetach = null;
                try { if (w.getParent() != null) wm.removeView(w); } catch (Exception ignored) {}
                try {
                    w.setAlpha(1f);
                    w.setScaleX(1f);
                    w.setScaleY(1f);
                    w.pause();
                } catch (Throwable ignored) {}
            }
        };
        handler.postDelayed(pendingDetach, 160);
        showMiniBar();
        updateNotification();
    }

    /** Restaura a janela minimizada com animação de abrir. */
    private void restoreBrowser() {
        if (browser == null || closing) return;
        cancelPendingDetach();
        removeMiniBar();
        try {
            if (browser.getParent() == null) {
                browser.setAlpha(0f);
                browser.setScaleX(0.85f);
                browser.setScaleY(0.85f);
                wm.addView(browser, browserLp);
            }
        } catch (Throwable e) {
            toast(L.s("Não foi possível restaurar a janela do navegador."));
            showMiniBar();
            return;
        }
        applyBrowserLayout();
        try { browser.resume(); } catch (Throwable ignored) {}
        browserOpen = true;
        browserMinimized = false;
        try {
            browser.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
        } catch (Throwable ignored) {}
        settleLater(browser);
        try { browser.requestFocus(); } catch (Throwable ignored) {}
        updateNotification();
    }

    private void toggleBrowser() {
        if (browser == null) openBrowser(null);
        else if (browserMinimized) restoreBrowser();
        else minimizeBrowser();
    }

    /** Fecha a janela de vez: animação de fechar, limpa a sessão e desliga o serviço. */
    private void closeBrowser() {
        hideConfirm();
        removeMiniBar();
        browserOpen = false;
        browserMinimized = false;
        cancelPendingDetach();
        final BrowserWindow w = browser;
        if (w == null) {
            finishClose();
            return;
        }
        closing = true;
        try { w.hideKeyboardNow(); } catch (Throwable ignored) {}
        try {
            w.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f)
                    .setDuration(140).setInterpolator(new DecelerateInterpolator()).start();
        } catch (Throwable ignored) {}
        pendingDetach = new Runnable() {
            @Override public void run() {
                pendingDetach = null;
                closing = false;
                destroyBrowser(true);
                shutdown();
                stopSelf();
            }
        };
        handler.postDelayed(pendingDetach, 150);
    }

    private void finishClose() {
        closing = false;
        settings.clearBrowserSession();
        shutdown();
        stopSelf();
    }

    /** Fecha e destrói a janela; clearSession=true quando o usuário fechou de vez. */
    private void destroyBrowser(boolean clearSession) {
        if (browser != null) {
            try { if (browser.getParent() != null) wm.removeView(browser); } catch (Exception ignored) {}
            try { browser.destroy(); } catch (Throwable ignored) {}
        }
        browser = null;
        browserLp = null;
        browserOpen = false;
        browserMinimized = false;
        hiddenForSystemUi = false;
        if (clearSession) settings.clearBrowserSession();
    }

    // ---------------- barrinha (janela minimizada) ----------------

    private int miniBarW() { return ui.dp(212); }
    private int miniBarH() { return ui.dp(46); }

    private void showMiniBar() {
        removeMiniBar();
        miniBar = new MiniBar(this, new MiniBar.Listener() {
            @Override public void onRestore() { restoreBrowser(); }
            @Override public void onCloseRequested() { requestCloseWithConfirm(); }
            @Override public void onDrag(int dx, int dy) { dragMiniBar(dx, dy); }
            @Override public void onDragEnd() {
                if (miniLp != null) settings.setMiniPos(miniLp.x, miniLp.y);
            }
        });
        miniBar.setTabCount(Math.max(1, browser != null ? browser.tabCount() : 1));
        int w = miniBarW(), h = miniBarH();
        int x = settings.miniX(), y = settings.miniY();
        if (x < 0 || y < 0) {
            x = Math.round((screenW - w) / 2f);
            y = Math.max(insetTop, screenH - insetBottom - h - ui.dp(88));
        }
        x = clamp(x, 0, Math.max(0, screenW - w));
        y = clamp(y, insetTop, Math.max(insetTop, screenH - insetBottom - h));
        miniLp = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        miniLp.gravity = Gravity.TOP | Gravity.START;
        miniLp.x = x;
        miniLp.y = y;
        try {
            wm.addView(miniBar, miniLp);
        } catch (Throwable e) {
            miniBar = null;
            miniLp = null;
            toast(L.s("Não foi possível mostrar a barrinha do navegador."));
            return;
        }
        // Animação de entrada da barrinha.
        try {
            miniBar.setAlpha(0f);
            miniBar.setScaleX(0.8f);
            miniBar.setScaleY(0.8f);
            miniBar.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(170).setInterpolator(new DecelerateInterpolator()).start();
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (miniBar == null) return;
                    try { miniBar.setAlpha(1f); miniBar.setScaleX(1f); miniBar.setScaleY(1f); } catch (Throwable ignored) {}
                }
            }, 200);
        } catch (Throwable ignored) {}
    }

    private void removeMiniBar() {
        if (miniBar != null) {
            try { if (miniBar.getParent() != null) wm.removeView(miniBar); } catch (Exception ignored) {}
        }
        miniBar = null;
        miniLp = null;
    }

    private void dragMiniBar(int dx, int dy) {
        if (miniLp == null || miniBar == null) return;
        miniLp.x = clamp(miniLp.x + dx, 0, Math.max(0, screenW - miniLp.width));
        miniLp.y = clamp(miniLp.y + dy, insetTop, Math.max(insetTop, screenH - insetBottom - miniLp.height));
        try { wm.updateViewLayout(miniBar, miniLp); } catch (Exception ignored) {}
    }

    // ---------------- confirmação "Você quer mesmo fechar?" ----------------

    public void requestCloseWithConfirm() {
        if (confirmDialog != null) return;
        confirmDialog = new ConfirmDialog(this, new ConfirmDialog.Listener() {
            @Override public void onCancel() { hideConfirm(); }
            @Override public void onConfirm() {
                hideConfirm();
                closeBrowser();
            }
        });
        confirmLp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        confirmLp.gravity = Gravity.TOP | Gravity.START;
        confirmLp.dimAmount = 0.45f;
        confirmLp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN;
        if (Build.VERSION.SDK_INT >= 28) {
            confirmLp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        try {
            wm.addView(confirmDialog, confirmLp);
        } catch (Throwable e) {
            confirmDialog = null;
            confirmLp = null;
            return;
        }
        try { confirmDialog.requestFocus(); } catch (Throwable ignored) {}
        confirmDialog.animateIn();
    }

    private void hideConfirm() {
        if (confirmDialog != null) {
            try { if (confirmDialog.getParent() != null) wm.removeView(confirmDialog); } catch (Exception ignored) {}
        }
        confirmDialog = null;
        confirmLp = null;
    }

    // ---- acesso para testes ----
    public ConfirmDialog currentDialog() { return confirmDialog; }
    public boolean isConfirmShowing() { return confirmDialog != null; }
    public BrowserWindow browserWindow() { return browser; }
    public MiniBar miniBarView() { return miniBar; }
    public WindowManager.LayoutParams browserParams() { return browserLp; }
    public boolean isBrowserHiddenForSystemUi() { return hiddenForSystemUi; }
    public View diagPanelView() { return diagView; }

    // ---------------- v2.1: seletor de arquivos (input type=file) ----------------

    /**
     * O site pediu para escolher arquivo(s): esconde a janela, abre o seletor do Android numa Activity
     * transparente e devolve o(s) Uri(s) ao WebView quando ela termina (ou null se cancelar).
     */
    private boolean handleFileChooser(final ValueCallback<Uri[]> callback, String[] acceptTypes,
                                      boolean multiple, boolean capture) {
        if (!running || closing || callback == null) return false;
        diag("arquivo: site pediu seletor (multiplos=" + multiple + " camera=" + capture + ")");
        hideBrowserForSystemUi();
        int id = FileChooserHelper.open(this, acceptTypes, multiple, capture, callback, new FileChooserBridge.OnDone() {
            @Override public void onDone() { showAfterSystemUi(); }
        });
        if (id == 0) toast(L.s("Não foi possível abrir o seletor de arquivos."));
        return true;
    }

    /** Esconde a janela do navegador enquanto uma Activity do sistema (seletor, permissões) está na frente. */
    private void hideBrowserForSystemUi() {
        if (browser == null || browserLp == null || browserMinimized || closing) return;
        try {
            hiddenForSystemUi = true;
            browserLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            browser.setVisibility(View.INVISIBLE);
            if (browser.getParent() != null) wm.updateViewLayout(browser, browserLp);
        } catch (Throwable ignored) {}
    }

    /** Mostra de novo a janela depois que a Activity do sistema terminou. */
    private void showAfterSystemUi() {
        if (!hiddenForSystemUi) return;
        hiddenForSystemUi = false;
        if (browser == null || browserLp == null || browserMinimized || closing) return;
        try {
            browserLp.flags &= ~(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            browser.setVisibility(View.VISIBLE);
            if (browser.getParent() != null) wm.updateViewLayout(browser, browserLp);
            browser.requestFocus();
        } catch (Throwable ignored) {}
    }

    // ---------------- v2.1: câmera/microfone pedidos por sites ----------------

    /**
     * Site pediu câmera e/ou microfone (ex.: voz do ChatGPT). Se a permissão do Android já foi
     * concedida, libera na hora; senão mostra o diálogo do sistema e responde conforme a escolha.
     */
    private void handleSitePermission(final PermissionRequest request) {
        if (request == null) return;
        String[] res;
        try { res = request.getResources(); } catch (Throwable t) { res = null; }
        if (res == null || res.length == 0) {
            try { request.deny(); } catch (Throwable ignored) {}
            return;
        }
        final List<String> needed = new ArrayList<>();
        boolean wantsAudio = false, wantsVideo = false;
        for (String r : res) {
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) {
                wantsAudio = true;
                if (!needed.contains(Manifest.permission.RECORD_AUDIO)) needed.add(Manifest.permission.RECORD_AUDIO);
            } else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) {
                wantsVideo = true;
                if (!needed.contains(Manifest.permission.CAMERA)) needed.add(Manifest.permission.CAMERA);
            }
        }
        if (needed.isEmpty()) {
            // recurso não suportado (ex.: captura de tela do site)
            try { request.deny(); } catch (Throwable ignored) {}
            return;
        }
        diag("site pediu permissao: " + (wantsAudio ? "microfone " : "") + (wantsVideo ? "camera" : ""));
        final List<String> missing = new ArrayList<>();
        for (String p : needed) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) missing.add(p);
        }
        if (missing.isEmpty()) {
            try { request.grant(res); } catch (Throwable ignored) {}
            return;
        }
        final boolean fAudio = wantsAudio, fVideo = wantsVideo;
        final String[] resources = res;
        hideBrowserForSystemUi();
        PermissionHelper.request(this, missing.toArray(new String[0]), new ValueCallback<boolean[]>() {
            @Override public void onReceiveValue(boolean[] granted) {
                boolean ok = granted != null && granted.length > 0;
                if (granted != null) for (boolean g : granted) if (!g) ok = false;
                try {
                    if (ok) request.grant(resources); else request.deny();
                } catch (Throwable ignored) {}
                if (!ok) {
                    if (fAudio && fVideo) toast(L.s("O site pediu acesso à câmera e ao microfone, mas a permissão foi negada."));
                    else if (fVideo) toast(L.s("O site pediu acesso à câmera, mas a permissão foi negada."));
                    else toast(L.s("O site pediu acesso ao microfone, mas a permissão foi negada."));
                }
            }
        }, new PermissionBridge.OnDone() {
            @Override public void onDone() { showAfterSystemUi(); }
        });
    }

    /** Botão de voz da barra de endereço sem permissão de microfone: pede a permissão e depois inicia a voz. */
    private void requestVoicePermission() {
        if (browser == null || browserLp == null || browserMinimized || closing) return;
        hideBrowserForSystemUi();
        PermissionHelper.request(this, new String[]{Manifest.permission.RECORD_AUDIO}, new ValueCallback<boolean[]>() {
            @Override public void onReceiveValue(boolean[] granted) {
                boolean ok = granted != null && granted.length > 0 && granted[0];
                if (ok) {
                    if (browser != null) { try { browser.startVoiceSearchNow(); } catch (Throwable ignored) {} }
                } else {
                    toast(L.s("Permita o microfone para usar a pesquisa por voz."));
                }
            }
        }, new PermissionBridge.OnDone() {
            @Override public void onDone() { showAfterSystemUi(); }
        });
    }

    // ---------------- v2.1: controle (janela + acessibilidade, com deduplicação) ----------------

    /** Ponto único para botões do controle, venham da janela ou do serviço de acessibilidade. */
    public boolean onGamepadKey(int keyCode, int action, long eventTime, String source) {
        diag("controle[" + source + "]: " + KeyEvent.keyCodeToString(keyCode) + " action=" + action + " t=" + eventTime);
        boolean down = action == KeyEvent.ACTION_DOWN;
        if (!down) {
            // soltar: consome se o botão é tratado aqui (não repete a ação)
            if (keyCode == KeyEvent.KEYCODE_BUTTON_START) return true;
            return browser != null && !browserMinimized && !closing && !hiddenForSystemUi;
        }
        if (keyCode == lastGpCode && eventTime == lastGpTime && eventTime != 0) return true; // já tratado pela outra origem
        if (keyCode == KeyEvent.KEYCODE_BUTTON_START) {
            rememberGamepad(keyCode, eventTime);
            if (browser == null || browserMinimized) openBrowser(null);
            else minimizeBrowser();
            return true;
        }
        if (browser == null || browserMinimized || closing || hiddenForSystemUi) return false;
        boolean handled;
        try { handled = browser.handleGamepadKey(keyCode); } catch (Throwable t) { handled = false; }
        if (handled) rememberGamepad(keyCode, eventTime);
        return handled;
    }

    private void rememberGamepad(int keyCode, long eventTime) {
        lastGpCode = keyCode;
        lastGpTime = eventTime;
    }

    /** Chamado pelo KeyAccessibilityService quando um botão do controle chega pela acessibilidade. */
    public static boolean onGamepadKeyFromAccessibility(int keyCode, int action, long eventTime) {
        OverlayService s = instance;
        if (s == null || !running) return false;
        return s.onGamepadKey(keyCode, action, eventTime, "acessibilidade");
    }

    // ---------------- v2.1: diagnóstico oculto do controle ----------------

    private static String fmt(float v) { return String.format(java.util.Locale.US, "%.2f", v); }

    private void diag(String line) {
        try {
            if (settings == null || !settings.diagGamepad()) return;
            diagLines.add(line);
            while (diagLines.size() > 9) diagLines.remove(0);
            showDiagPanel();
        } catch (Throwable ignored) {}
    }

    private void showDiagPanel() {
        if (settings == null || !settings.diagGamepad() || !running) { hideDiagPanel(); return; }
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("Diagnostico do controle\n");
            sb.append("janela: ").append(browserOpen && !browserMinimized ? "aberta" : (browserMinimized ? "minimizada" : "fechada"));
            sb.append(" | foco: ").append(browser != null && browser.hasWindowFocus() ? "sim" : "nao");
            sb.append(" | a11y: ").append(KeyAccessibilityService.isEnabled(this) ? "ligada" : "desligada").append('\n');
            for (String l : diagLines) sb.append(l).append('\n');
            if (diagView == null) {
                TextView tv = new TextView(this);
                tv.setTextColor(0xFFFFFFFF);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
                tv.setTypeface(android.graphics.Typeface.MONOSPACE);
                tv.setBackgroundColor(0xCC101418);
                tv.setPadding(dp(8), dp(6), dp(8), dp(6));
                diagLp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        PixelFormat.TRANSLUCENT);
                diagLp.gravity = Gravity.BOTTOM | Gravity.START;
                diagLp.x = dp(8);
                diagLp.y = dp(96);
                try { wm.addView(tv, diagLp); } catch (Throwable t) { diagLp = null; return; }
                diagView = tv;
            }
            diagView.setText(sb.toString().trim());
        } catch (Throwable ignored) {}
    }

    private void hideDiagPanel() {
        if (diagView != null) {
            try { if (diagView.getParent() != null) wm.removeView(diagView); } catch (Throwable ignored) {}
        }
        diagView = null;
        diagLp = null;
    }

    private void openExternal(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            toast(L.s("Não foi possível abrir este link em outro app."));
        }
    }

    // ---------------- mudanças de configuração ----------------

    @Override public void onSettingsChanged() {
        if (!running) return;
        L.set(settings.language());
        ui = new Ui(this, settings);
        if (miniBar != null) showMiniBar();
        if (settings.diagGamepad()) showDiagPanel(); else hideDiagPanel();
        updateNotification();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!running) return;
        updateScreenSize();
        if (browser != null) {
            geo.setScreen(screenW, screenH, insetTop, insetBottom);
            applyBrowserLayout();
        }
        if (miniBar != null && miniLp != null) {
            int w = miniBarW(), h = miniBarH();
            miniLp.width = w;
            miniLp.height = h;
            miniLp.x = clamp(miniLp.x, 0, Math.max(0, screenW - w));
            miniLp.y = clamp(miniLp.y, insetTop, Math.max(insetTop, screenH - insetBottom - h));
            try { wm.updateViewLayout(miniBar, miniLp); } catch (Exception ignored) {}
        }
        if (confirmDialog != null && confirmLp != null) {
            try { wm.updateViewLayout(confirmDialog, confirmLp); } catch (Exception ignored) {}
        }
    }

    private void shutdown() {
        running = false;
        FileChooserBridge.cancelPending();
        PermissionBridge.cancelPending();
        hiddenForSystemUi = false;
        hideDiagPanel();
        cancelPendingDetach();
        hideConfirm();
        removeMiniBar();
        destroyBrowser(false);
        closing = false;
        settings.removeListener(this);
        try { stopForeground(true); } catch (Exception ignored) {}
    }

    @Override public void onDestroy() {
        if (running) shutdown();
        FileChooserBridge.cancelPending();
        PermissionBridge.cancelPending();
        hideDiagPanel();
        instance = null;
        settings.removeListener(this);
        foregroundStarted = false;
        super.onDestroy();
    }

    private void toast(final String msg) {
        handler.post(new Runnable() {
            @Override public void run() {
                try { Toast.makeText(OverlayService.this, msg, Toast.LENGTH_LONG).show(); } catch (Exception ignored) {}
            }
        });
    }
}
