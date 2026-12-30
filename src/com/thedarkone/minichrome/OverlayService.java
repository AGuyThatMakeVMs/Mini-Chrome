package com.thedarkone.minichrome;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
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
import java.util.Locale;

/**
 * Serviço em primeiro plano que desenha SOMENTE as janelas flutuantes do Mini Chrome (navegador)
 * por cima dos outros apps, e a barrinha que substitui cada uma quando é minimizada.
 * v2.2: até MAX_WINDOWS janelas ao mesmo tempo, cada uma com suas abas, posição, tamanho e barrinha.
 */
public class OverlayService extends Service implements Settings.Listener {
    public static final String ACTION_START = "com.thedarkone.minichrome.action.START";
    public static final String ACTION_STOP = "com.thedarkone.minichrome.action.STOP";
    public static final String ACTION_OPEN_BROWSER = "com.thedarkone.minichrome.action.OPEN_BROWSER";
    public static final String ACTION_SHOW_BROWSER = "com.thedarkone.minichrome.action.SHOW_BROWSER";
    public static final String ACTION_TOGGLE_BROWSER = "com.thedarkone.minichrome.action.TOGGLE_BROWSER";
    public static final String ACTION_CLOSE_BROWSER = "com.thedarkone.minichrome.action.CLOSE_BROWSER";
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_NEW_WINDOW = "new_window";
    public static final int MAX_WINDOWS = 4;
    private static final String CHANNEL_ID = "mc_overlay";
    private static final int NOTIF_ID = 2001;
    private static final long SYSTEM_UI_TIMEOUT_MS = 180000L;

    public static volatile boolean running = false;
    /** Existe pelo menos uma janela do navegador visível. */
    public static volatile boolean browserOpen = false;
    /** Existe pelo menos uma janela minimizada na barrinha. */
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

    // ---- janelas (v2.2: várias) ----
    private final List<Win> wins = new ArrayList<>();
    private Win active;
    private boolean closing = false;

    // ---- confirmação de fechar ----
    private ConfirmDialog confirmDialog;
    private WindowManager.LayoutParams confirmLp;

    // ---- diagnóstico oculto do controle ----
    private TextView diagView;
    private WindowManager.LayoutParams diagLp;
    private final List<String> diagLines = new ArrayList<>();
    private int lastGpCode = -1;
    private long lastGpTime = 0;

    /** v2.3: um interpolador só para todas as animações (sem alocar por abertura/fechamento). */
    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator();
    private DisplayManager displayManager;
    private DisplayManager.DisplayListener displayListener;
    /** v2.3: a rotação é detectada por DisplayListener/onConfigurationChanged; isto é só um reforço raro. */
    static final long ROTATE_FALLBACK_MS = 5000;
    private boolean screenOn = true;
    private boolean screenReceiverRegistered = false;
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            String a = intent != null ? intent.getAction() : null;
            if (Intent.ACTION_SCREEN_OFF.equals(a)) onScreenChanged(false);
            else if (Intent.ACTION_SCREEN_ON.equals(a)) onScreenChanged(true);
        }
    };
    private final Runnable rotateWatch = new Runnable() {
        @Override public void run() {
            if (!running || !screenOn || wins.isEmpty()) return;
            checkDisplayChange();
            if (running && screenOn && !wins.isEmpty()) handler.postDelayed(this, ROTATE_FALLBACK_MS);
        }
    };

    /** Estado de uma janela flutuante do Mini Chrome. */
    private final class Win {
        BrowserWindow w;
        WindowManager.LayoutParams lp;
        final BrowserGeometry geo = new BrowserGeometry();
        MiniBar miniBar;
        WindowManager.LayoutParams miniLp;
        boolean minimized, hidden, closing, restoring;
        /** pausado porque a tela apagou (retoma no ACTION_SCREEN_ON). */
        boolean pausedByScreen;
        Runnable pendingDetach;
        Runnable systemUiTimeout;
        BrowserWindow.Callbacks cb;
    }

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
        String action = intent != null ? intent.getAction() : null;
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
        instance = this;
        if (settings.diagGamepad()) showDiagPanel(); else hideDiagPanel();
        String url = intent != null ? intent.getStringExtra(EXTRA_URL) : null;
        boolean newWin = intent != null && intent.getBooleanExtra(EXTRA_NEW_WINDOW, false);
        if (ACTION_OPEN_BROWSER.equals(action)) {
            if (newWin) openNewWindow(url); else openBrowser(url);
        } else if (ACTION_SHOW_BROWSER.equals(action)) {
            if (wins.isEmpty()) {
                if (settings.windowCount() > 0) restoreWindowsFromSessions(); else openBrowser(url);
            } else {
                ensureActive();
                if (active != null && active.minimized) restoreWindow(active);
                else if (active != null) activateWindow(active);
            }
        } else if (ACTION_TOGGLE_BROWSER.equals(action)) {
            toggleActive();
        } else if (ACTION_CLOSE_BROWSER.equals(action)) {
            ensureActive();
            if (active != null) closeWindow(active);
        } else {
            // ACTION_START ou reinício do serviço (intent nulo): reabre as janelas salvas
            if (wins.isEmpty()) {
                if (settings.windowCount() > 0) restoreWindowsFromSessions(); else openBrowser(url);
            }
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
            if (nm != null) nm.createNotificationChannel(ch);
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
        String text;
        int n = wins.size();
        if (n <= 0) text = L.s("Mini Chrome ativo");
        else if (n == 1) text = browserMinimized && !browserOpen ? L.s("Mini Chrome minimizado.") : L.s("Janela do Mini Chrome aberta.");
        else text = L.s("Janelas abertas: ") + n;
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
        closing = false;
        updateScreenSize();
        ui = new Ui(this, settings);
        try { DownloadsManager.init(this); } catch (Throwable ignored) {}
        startRotateWatch();
        // v2.3: limpa uploads antigos (mais de 24 h ou acima de 200 MB) fora da thread principal
        try {
            final Context app = getApplicationContext();
            Bg.io(new Runnable() {
                @Override public void run() { FileStore.prune(app, 24L * 3600 * 1000, 200L * 1024 * 1024); }
            });
        } catch (Throwable ignored) {}
    }

    private void startRotateWatch() {
        try {
            if (displayManager == null) {
                displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
                displayListener = new DisplayManager.DisplayListener() {
                    @Override public void onDisplayAdded(int displayId) { }
                    @Override public void onDisplayRemoved(int displayId) { }
                    @Override public void onDisplayChanged(int displayId) { checkDisplayChange(); }
                };
                if (displayManager != null) displayManager.registerDisplayListener(displayListener, handler);
            }
        } catch (Throwable ignored) {}
        registerScreenReceiver();
        screenOn = isInteractive();
        handler.removeCallbacks(rotateWatch);
        if (screenOn && !wins.isEmpty()) handler.postDelayed(rotateWatch, ROTATE_FALLBACK_MS);
    }

    private boolean isInteractive() {
        try {
            android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Throwable t) { return true; }
    }

    private void registerScreenReceiver() {
        if (screenReceiverRegistered) return;
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_SCREEN_ON);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(screenReceiver, f);
            screenReceiverRegistered = true;
        } catch (Throwable ignored) {}
    }

    private void unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return;
        try { unregisterReceiver(screenReceiver); } catch (Throwable ignored) {}
        screenReceiverRegistered = false;
    }

    /** (Re)agenda o reforço de rotação só quando há janela e a tela está ligada. */
    private void scheduleRotateFallback() {
        handler.removeCallbacks(rotateWatch);
        if (running && screenOn && !wins.isEmpty()) handler.postDelayed(rotateWatch, ROTATE_FALLBACK_MS);
    }

    /** Tela apagou/ligou: pausa os WebViews e o reforço de rotação (economiza CPU/bateria). */
    private void onScreenChanged(boolean on) {
        if (screenOn == on) return;
        screenOn = on;
        if (!running) return;
        if (!on) {
            handler.removeCallbacks(rotateWatch);
            for (Win win : wins) {
                if (win.closing || win.minimized || win.w == null) continue;
                win.pausedByScreen = true;
                try { win.w.pause(); } catch (Throwable ignored) {}
            }
        } else {
            for (Win win : wins) {
                if (!win.pausedByScreen || win.closing || win.minimized || win.w == null) continue;
                win.pausedByScreen = false;
                try { win.w.resume(); } catch (Throwable ignored) {}
            }
            checkDisplayChange();
            scheduleRotateFallback();
        }
    }

    private void stopRotateWatch() {
        handler.removeCallbacks(rotateWatch);
        try {
            if (displayManager != null && displayListener != null) displayManager.unregisterDisplayListener(displayListener);
        } catch (Throwable ignored) {}
        displayManager = null;
        displayListener = null;
        unregisterScreenReceiver();
        screenOn = true;
    }

    /** Compara o tamanho real da tela com o guardado; se mudou (rotação, multijanela), refaz o layout. */
    private void checkDisplayChange() {
        if (!running || wm == null || !screenOn) return;
        int[] wh = currentScreenSize();
        if (wh[0] <= 0 || wh[1] <= 0) return;
        if (wh[0] != screenW || wh[1] != screenH) {
            updateScreenSize();
            relayoutAll();
        }
    }

    private int[] currentScreenSize() {
        int[] out = new int[]{0, 0};
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Rect b = wm.getCurrentWindowMetrics().getBounds();
                out[0] = b.width();
                out[1] = b.height();
            } else {
                android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                out[0] = m.widthPixels;
                out[1] = m.heightPixels;
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private void updateScreenSize() {
        try {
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
                android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                screenW = m.widthPixels;
                screenH = m.heightPixels;
                insetTop = statusBarHeight();
                insetBottom = navBarHeight();
            }
        } catch (Throwable ignored) {}
        if (screenW <= 0) screenW = 1080;
        if (screenH <= 0) screenH = 1920;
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

    /** Recalcula as flags públicas a partir das janelas existentes. */
    private void refreshFlags() {
        boolean open = false, min = false;
        for (Win w : wins) {
            if (w.closing) continue;
            if (w.minimized) min = true;
            else if (!w.hidden) open = true;
        }
        browserOpen = open;
        browserMinimized = min;
    }

    private void ensureActive() {
        if (active != null && !active.closing && wins.contains(active)) return;
        active = null;
        for (int i = wins.size() - 1; i >= 0; i--) {
            if (!wins.get(i).closing) { active = wins.get(i); break; }
        }
    }

    // ---------------- criação das janelas ----------------
    private BrowserWindow.Callbacks makeCallbacks(final Win win) {
        return new BrowserWindow.Callbacks() {
            @Override public void onDrag(int dx, int dy) {
                win.geo.moveBy(dx, dy);
                applyLayout(win);
            }
            @Override public void onDragEnd() { saveGeometry(win); }
            @Override public void onResizeEdge(int edge, int dx, int dy) {
                win.geo.resizeByEdge(edge, dx, dy);
                applyLayout(win);
            }
            @Override public void onResizeEnd() { saveGeometry(win); }
            @Override public void onMinimize() { minimizeWindow(win); }
            @Override public void onMaximizeToggle() {
                win.geo.toggleMaximized();
                applyLayout(win);
                saveGeometry(win);
            }
            @Override public void onCloseRequested() { requestCloseWithConfirm(win); }
            @Override public void onTabsChanged() {
                if (win.restoring || win.w == null) return;
                saveSessionFor(win);
                if (win.miniBar != null) win.miniBar.setTabCount(Math.max(1, win.w.tabCount()));
            }
            @Override public void onToast(String message) { toast(message); }
            @Override public void onExternalUrl(String url) { openExternal(url); }
            @Override public void onAddressFocused() { activateWindow(win); }
            @Override public boolean onFileChooserRequested(ValueCallback<Uri[]> callback, String[] acceptTypes,
                                                            boolean multiple, boolean capture) {
                return handleFileChooser(win, callback, acceptTypes, multiple, capture);
            }
            @Override public void onPermissionRequested(PermissionRequest request) { handleSitePermission(win, request); }
            @Override public void onPermissionCancelled(PermissionRequest request) {
                PermissionBridge.cancelPending();
                showAfterSystemUi(win);
            }
            @Override public boolean onGamepadKey(int keyCode, int action, long eventTime) {
                return OverlayService.this.onGamepadKey(win, keyCode, action, eventTime, "janela");
            }
            @Override public void onGamepadMotion(float ax, float ay) {
                diag("eixos: x=" + fmt(ax) + " y=" + fmt(ay));
            }
            @Override public void onVoicePermissionRequested() { requestVoicePermission(win); }
            @Override public void onWindowTouched() { activateWindow(win); }
            @Override public void onNewWindowRequested() { openNewWindow(null); }
        };
    }

    private void setupGeometry(Win win, boolean first) {
        win.geo.setScreen(screenW, screenH, insetTop, insetBottom);
        win.geo.setMinSize(BrowserGeometry.minWidthPx(getResources().getDisplayMetrics().density),
                BrowserGeometry.minHeightPx(getResources().getDisplayMetrics().density));
        if (first && settings.hasBrowserGeometry()) {
            win.geo.restore(settings.browserX(), settings.browserY(), settings.browserW(), settings.browserH(),
                    settings.browserMaximized());
            return;
        }
        if (first) { win.geo.placeDefault(); return; }
        // janelas extras: um pouco menores e deslocadas, para não ficarem exatamente uma sobre a outra
        BrowserGeometry base = (active != null) ? active.geo : (wins.isEmpty() ? null : wins.get(wins.size() - 1).geo);
        if (base == null) { win.geo.placeDefault(); return; }
        int off = dp(36) * (1 + (wins.size() % 3));
        int nw = Math.max(win.geo.w(), Math.round(base.w() * 0.9f));
        int nh = Math.max(win.geo.h(), Math.round(base.h() * 0.9f));
        win.geo.restore(base.x() + off, base.y() + off, nw, nh, false);
        if (win.geo.x() + dp(8) >= screenW || win.geo.y() + dp(8) >= screenH) win.geo.placeDefault();
    }

    private WindowManager.LayoutParams newWindowParams(Win win) {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                win.geo.w(), win.geo.h(),
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = win.geo.x();
        lp.y = win.geo.y();
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED;
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        return lp;
    }

    /** Cria uma janela nova (url != null abre essa página; senão restaura a sessão salva em sess). */
    private Win createWindow(String url, int sessionIndex, String[] session) {
        final Win win = new Win();
        setupGeometry(win, wins.isEmpty());
        win.cb = makeCallbacks(win);
        win.lp = newWindowParams(win);
        win.w = new BrowserWindow(this, win.cb);
        win.w.setAlpha(0f);
        win.w.setScaleX(0.86f);
        win.w.setScaleY(0.86f);
        try {
            wm.addView(win.w, win.lp);
        } catch (Throwable t) {
            try { win.w.destroy(); } catch (Throwable ignored) {}
            toast(L.s("Não foi possível abrir a janela do navegador."));
            return null;
        }
        wins.add(win);
        active = win;
        scheduleRotateFallback();
        applyLayout(win);
        restoreOrStartTabs(win, url, session);
        try {
            win.w.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                    .setInterpolator(DECEL).start();
        } catch (Throwable ignored) {}
        settleLater(win);
        try { win.w.requestFocus(); } catch (Throwable ignored) {}
        refreshFlags();
        updateNotification();
        return win;
    }

    private void restoreOrStartTabs(Win win, String url, String[] sess) {
        win.restoring = true;
        try {
            if (url != null && !url.trim().isEmpty()) {
                win.w.addTab(url.trim(), true);
                return;
            }
            boolean restored = false;
            if (sess != null && sess.length >= 2) {
                int act = 0;
                try { act = Integer.parseInt(sess[0].trim()); } catch (Exception ignored) {}
                for (int i = 1; i < sess.length && i <= BrowserWindow.MAX_TABS; i++) {
                    String u = sess[i];
                    if (u == null || u.isEmpty()) continue;
                    if (win.w.addTab(u, false) != null) restored = true;
                }
                if (restored) win.w.selectTab(clamp(act, 0, Math.max(0, win.w.tabCount() - 1)));
            }
            if (!restored) win.w.addTab(settings.homePage(), true);
        } finally {
            win.restoring = false;
        }
    }

    /** Garante que a janela termina a animação visível mesmo se o animador for interrompido. */
    private void settleLater(final Win win) {
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                BrowserWindow w = win.w;
                if (w == null) return;
                try {
                    if (w.getAlpha() < 1f) w.setAlpha(1f);
                    if (w.getScaleX() < 1f) { w.setScaleX(1f); w.setScaleY(1f); }
                } catch (Throwable ignored) {}
            }
        }, 240);
    }

    private void applyLayout(Win win) {
        if (win == null || win.w == null || win.lp == null) return;
        BrowserGeometry.Rect r = win.geo.current();
        win.lp.x = r.x;
        win.lp.y = r.y;
        win.lp.width = r.w;
        win.lp.height = r.h;
        if (win.geo.maximized()) {
            win.lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        } else {
            win.lp.flags &= ~(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        }
        try { win.w.setWindowInsets(win.geo.paddingTop(), win.geo.paddingBottom()); } catch (Throwable ignored) {}
        try { win.w.setMaximized(win.geo.maximized()); } catch (Throwable ignored) {}
        try {
            if (win.w.getParent() != null) wm.updateViewLayout(win.w, win.lp);
        } catch (Exception ignored) {}
    }

    /** Reajusta todas as janelas e barrinhas ao novo tamanho de tela (rotação). */
    private void relayoutAll() {
        for (Win win : wins) {
            win.geo.refit(screenW, screenH, insetTop, insetBottom);
            applyLayout(win);
            if (win.miniBar != null) positionMiniBar(win);
        }
        if (confirmDialog != null && confirmLp != null) {
            try { wm.updateViewLayout(confirmDialog, confirmLp); } catch (Throwable ignored) {}
        }
        if (diagView != null && diagLp != null) {
            diagLp.x = dp(8);
            diagLp.y = Math.max(dp(8), screenH - dp(96) - dp(120));
            try { wm.updateViewLayout(diagView, diagLp); } catch (Throwable ignored) {}
        }
    }

    private void saveGeometry(Win win) {
        if (win == null || win.w == null) return;
        // A geometria salva é a da janela principal (a primeira aberta), para restaurar na próxima vez.
        if (wins.indexOf(win) == 0 || wins.size() == 1) {
            settings.saveBrowserGeometry(win.geo.x(), win.geo.y(), win.geo.w(), win.geo.h(), win.geo.maximized());
        }
    }

    private void saveSessionFor(Win win) {
        int idx = wins.indexOf(win);
        if (idx < 0 || win.w == null) return;
        try { settings.saveWindowSession(idx, win.w.tabUrls(), win.w.activeIndex()); } catch (Throwable ignored) {}
    }

    private void saveAllSessions() {
        List<Win> alive = new ArrayList<>();
        for (Win w : wins) if (!w.closing && w.w != null) alive.add(w);
        settings.clearWindowSessions();
        for (int i = 0; i < alive.size(); i++) {
            Win w = alive.get(i);
            try { settings.saveWindowSession(i, w.w.tabUrls(), w.w.activeIndex()); } catch (Throwable ignored) {}
        }
    }

    private void restoreWindowsFromSessions() {
        int count = Math.min(settings.windowCount(), MAX_WINDOWS);
        int created = 0;
        for (int i = 0; i < count; i++) {
            String[] sess = settings.loadWindowSession(i);
            if (sess == null) continue;
            if (createWindow(null, i, sess) != null) created++;
        }
        if (created == 0) openBrowser(null);
        else ensureActive();
    }

    // ---------------- abrir / ativar / minimizar / fechar ----------------
    /** Abre o navegador (ou traz a janela ativa de volta). */
    private void openBrowser(String url) {
        if (closing) return;
        ensureActive();
        if (active != null) {
            if (active.minimized) restoreWindow(active);
            else activateWindow(active);
            if (url != null && !url.trim().isEmpty()) active.w.addTab(url.trim(), true);
            return;
        }
        if (settings.windowCount() > 0 && wins.isEmpty()) {
            restoreWindowsFromSessions();
            if (!wins.isEmpty() && url != null && !url.trim().isEmpty()) {
                ensureActive();
                if (active != null) active.w.addTab(url.trim(), true);
            }
            return;
        }
        openNewWindow(url);
    }

    /** Abre mais uma janela flutuante (até MAX_WINDOWS). */
    public void openNewWindow(String url) {
        if (closing) return;
        if (wins.size() >= MAX_WINDOWS) {
            toast(L.s("Limite de 4 janelas abertas. Feche uma para abrir outra."));
            return;
        }
        createWindow(url, wins.size(), null);
    }

    /** Traz a janela para a frente (z-order) e dá foco a ela. */
    private void activateWindow(Win win) {
        if (win == null || win.closing || win.w == null) return;
        boolean changed = false;
        boolean topmost = !wins.isEmpty() && wins.get(wins.size() - 1) == win;
        if (active != win) { active = win; changed = true; }
        if (!topmost && win.w.getParent() != null) {
            try {
                wm.removeView(win.w);
                wm.addView(win.w, win.lp);
                changed = true;
            } catch (Throwable ignored) {}
        }
        if (changed) refreshFlags();
        // só pede foco para a janela se o foco não estiver em nenhum campo dela (ex.: barra de endereço)
        try { if (!win.w.hasFocus()) win.w.requestFocus(); } catch (Throwable ignored) {}
    }

    private void minimizeWindow(Win win) {
        if (win == null || win.closing || win.minimized || win.w == null) return;
        win.hidden = false;
        if (win.geo.maximized()) saveGeometry(win);
        try { win.w.hideKeyboardNow(); } catch (Throwable ignored) {}
        cancelDetach(win);
        win.minimized = true;
        showMiniBar(win);
        final BrowserWindow w = win.w;
        try {
            w.animate().alpha(0f).scaleX(0.82f).scaleY(0.82f)
                    .setDuration(150).setInterpolator(DECEL).start();
        } catch (Throwable ignored) {}
        win.pendingDetach = new Runnable() {
            @Override public void run() {
                win.pendingDetach = null;
                if (!win.minimized || win.closing) return;
                try {
                    if (w.getParent() != null) wm.removeView(w);
                } catch (Throwable ignored) {}
                win.pausedByScreen = false;
                try { w.setAlpha(1f); w.setScaleX(1f); w.setScaleY(1f); w.pause(); } catch (Throwable ignored) {}
            }
        };
        handler.postDelayed(win.pendingDetach, 160);
        refreshFlags();
        updateNotification();
    }

    private void restoreWindow(Win win) {
        if (win == null || win.closing || win.w == null) return;
        cancelDetach(win);
        removeMiniBar(win);
        if (win.w.getParent() == null) {
            try {
                win.w.setAlpha(0f);
                win.w.setScaleX(0.85f);
                win.w.setScaleY(0.85f);
                win.lp.flags &= ~(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                win.lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
                wm.addView(win.w, win.lp);
            } catch (Throwable ignored) {}
        }
        win.minimized = false;
        win.hidden = false;
        active = win;
        applyLayout(win);
        if (screenOn) {
            win.pausedByScreen = false;
            try { win.w.resume(); } catch (Throwable ignored) {}
        } else {
            win.pausedByScreen = true;
        }
        try {
            win.w.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                    .setInterpolator(DECEL).start();
        } catch (Throwable ignored) {}
        settleLater(win);
        try { win.w.requestFocus(); } catch (Throwable ignored) {}
        refreshFlags();
        updateNotification();
    }

    private void toggleActive() {
        ensureActive();
        if (active == null) {
            if (settings.windowCount() > 0) restoreWindowsFromSessions(); else openBrowser(null);
            return;
        }
        boolean anyVisible = false;
        for (Win w : wins) if (!w.closing && !w.minimized) anyVisible = true;
        if (!anyVisible || active.minimized) restoreWindow(active);
        else minimizeWindow(active);
    }

    private void cancelDetach(Win win) {
        if (win.pendingDetach != null) {
            handler.removeCallbacks(win.pendingDetach);
            win.pendingDetach = null;
        }
    }

    /** Pede confirmação ("Quer mesmo fechar?") antes de fechar a janela. */
    public void requestCloseWithConfirm() { requestCloseWithConfirm(active); }

    private void requestCloseWithConfirm(final Win win) {
        if (win == null || win.closing || confirmDialog != null) return;
        confirmDialog = new ConfirmDialog(this, new ConfirmDialog.Listener() {
            @Override public void onCancel() { hideConfirm(); }
            @Override public void onConfirm() {
                hideConfirm();
                closeWindow(win);
            }
        });
        confirmLp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_DIM_BEHIND | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        confirmLp.dimAmount = 0.45f;
        confirmLp.gravity = Gravity.CENTER;
        try {
            wm.addView(confirmDialog, confirmLp);
            confirmDialog.animateIn();
        } catch (Throwable t) {
            confirmDialog = null;
            confirmLp = null;
        }
    }

    private void hideConfirm() {
        if (confirmDialog != null) {
            try { wm.removeView(confirmDialog); } catch (Throwable ignored) {}
        }
        confirmDialog = null;
        confirmLp = null;
    }

    /** Fecha a janela (com animação) sem afetar as outras. */
    private void closeWindow(final Win win) {
        if (win == null || win.closing) return;
        win.closing = true;
        hideConfirm();
        removeMiniBar(win);
        cancelDetach(win);
        cancelSystemUiTimeout(win);
        win.hidden = false;
        final BrowserWindow w = win.w;
        try {
            if (w != null && w.getParent() != null) {
                w.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(140)
                        .setInterpolator(DECEL).start();
            }
        } catch (Throwable ignored) {}
        win.pendingDetach = new Runnable() {
            @Override public void run() {
                win.pendingDetach = null;
                destroyWindow(win);
                if (wins.isEmpty()) {
                    settings.clearWindowSessions();
                    shutdown();
                    stopSelf();
                } else {
                    saveAllSessions();
                    ensureActive();
                    refreshFlags();
                    updateNotification();
                }
            }
        };
        handler.postDelayed(win.pendingDetach, 150);
        refreshFlags();
    }

    private void destroyWindow(Win win) {
        cancelDetach(win);
        cancelSystemUiTimeout(win);
        BrowserWindow w = win.w;
        if (w != null) {
            try { if (w.getParent() != null) wm.removeView(w); } catch (Throwable ignored) {}
            try { w.destroy(); } catch (Throwable ignored) {}
        }
        removeMiniBar(win);
        wins.remove(win);
        if (active == win) active = null;
        win.w = null;
    }

    // ---------------- barrinhas (modo minimizado) ----------------
    private void showMiniBar(final Win win) {
        if (win.miniBar == null) {
            MiniBar bar = new MiniBar(this, new MiniBar.Listener() {
                @Override public void onRestore() { restoreWindow(win); }
                @Override public void onCloseRequested() { requestCloseWithConfirm(win); }
                @Override public void onDrag(int dx, int dy) {
                    if (win.miniLp == null) return;
                    win.miniLp.x += dx;
                    win.miniLp.y += dy;
                    try { wm.updateViewLayout(win.miniBar, win.miniLp); } catch (Throwable ignored) {}
                }
                @Override public void onDragEnd() {
                    if (win.miniLp == null) return;
                    positionMiniBar(win);
                    int idx = wins.indexOf(win);
                    settings.setMiniPos(Math.max(0, idx), win.miniLp.x, win.miniLp.y);
                }
            });
            win.miniBar = bar;
            bar.setTabCount(win.w != null ? Math.max(1, win.w.tabCount()) : 1);
            int wd = ui != null ? ui.dp(212) : dp(212);
            int ht = ui != null ? ui.dp(46) : dp(46);
            win.miniLp = new WindowManager.LayoutParams(wd, ht,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            win.miniLp.gravity = Gravity.TOP | Gravity.START;
            positionMiniBar(win);
            try {
                bar.setAlpha(0f);
                bar.setScaleX(0.85f);
                bar.setScaleY(0.85f);
                wm.addView(bar, win.miniLp);
                bar.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160)
                        .setInterpolator(DECEL).start();
            } catch (Throwable ignored) {}
        } else {
            positionMiniBar(win);
            try {
                if (win.miniBar.getParent() == null) wm.addView(win.miniBar, win.miniLp);
                else wm.updateViewLayout(win.miniBar, win.miniLp);
            } catch (Throwable ignored) {}
            win.miniBar.setVisibility(View.VISIBLE);
        }
    }

    /** Mantém a barrinha dentro da tela (e empilhada se houver várias minimizadas). */
    private void positionMiniBar(Win win) {
        if (win.miniBar == null || win.miniLp == null) return;
        int idx = Math.max(0, wins.indexOf(win));
        int w = win.miniLp.width > 0 ? win.miniLp.width : dp(212);
        int h = win.miniLp.height > 0 ? win.miniLp.height : dp(46);
        int x = settings.miniX(idx);
        int y = settings.miniY(idx);
        if (x < 0 || y < 0) {
            x = Math.round((screenW - w) / 2f);
            y = screenH - insetBottom - h - dp(24) - dp(54) * idx;
        }
        x = clamp(x, 0, Math.max(0, screenW - w));
        y = clamp(y, insetTop, Math.max(insetTop, screenH - insetBottom - h));
        win.miniLp.x = x;
        win.miniLp.y = y;
        try {
            if (win.miniBar.getParent() != null) wm.updateViewLayout(win.miniBar, win.miniLp);
        } catch (Throwable ignored) {}
    }

    private void removeMiniBar(Win win) {
        if (win.miniBar != null) {
            try { if (win.miniBar.getParent() != null) wm.removeView(win.miniBar); } catch (Throwable ignored) {}
            win.miniBar = null;
            win.miniLp = null;
        }
    }

    // ---------------- seletor de arquivos / permissões de sites ----------------
    private void cancelSystemUiTimeout(Win win) {
        if (win.systemUiTimeout != null) {
            handler.removeCallbacks(win.systemUiTimeout);
            win.systemUiTimeout = null;
        }
    }

    /** Esconde SÓ esta janela enquanto o seletor de arquivos / pedido de permissão aparece por cima. */
    private void hideBrowserForSystemUi(Win win) {
        if (win == null || win.w == null || win.lp == null || win.minimized || win.closing) return;
        win.hidden = true;
        win.lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        try { win.w.setVisibility(View.INVISIBLE); } catch (Throwable ignored) {}
        try { if (win.w.getParent() != null) wm.updateViewLayout(win.w, win.lp); } catch (Throwable ignored) {}
        refreshFlags();
    }

    /** Volta a mostrar e focar a janela depois que o seletor/permissão terminou. */
    private void showAfterSystemUi(Win win) {
        if (win == null) return;
        cancelSystemUiTimeout(win);
        if (win.w == null || win.closing) return;
        win.hidden = false;
        if (win.lp != null) {
            win.lp.flags &= ~(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            win.lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        }
        try { win.w.setVisibility(View.VISIBLE); } catch (Throwable ignored) {}
        try {
            if (win.w.getParent() != null && win.lp != null) wm.updateViewLayout(win.w, win.lp);
        } catch (Throwable ignored) {}
        if (!win.minimized) {
            try { win.w.requestFocus(); } catch (Throwable ignored) {}
        }
        refreshFlags();
    }

    private boolean handleFileChooser(final Win win, final ValueCallback<Uri[]> callback, String[] acceptTypes,
                                      boolean multiple, boolean capture) {
        if (!running || closing || win == null || win.closing || callback == null) return false;
        diag("seletor de arquivos aberto");
        hideBrowserForSystemUi(win);
        final int id = FileChooserHelper.open(this, acceptTypes, multiple, capture, callback, new FileChooserBridge.OnDone() {
            @Override public void onDone() {
                diag("seletor de arquivos fechado");
                showAfterSystemUi(win);
            }
        });
        if (id == 0) {
            showAfterSystemUi(win);
            toast(L.s("Não foi possível abrir o seletor de arquivos."));
            return false;
        }
        // segurança: se o resultado nunca chegar, a janela volta a aparecer sozinha
        cancelSystemUiTimeout(win);
        win.systemUiTimeout = new Runnable() {
            @Override public void run() {
                win.systemUiTimeout = null;
                if (win.hidden) showAfterSystemUi(win);
            }
        };
        handler.postDelayed(win.systemUiTimeout, SYSTEM_UI_TIMEOUT_MS);
        return true;
    }

    private void handleSitePermission(final Win win, final PermissionRequest request) {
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
        hideBrowserForSystemUi(win);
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
            @Override public void onDone() { showAfterSystemUi(win); }
        });
    }

    /** Botão de voz da barra de endereço sem permissão de microfone: pede a permissão e depois inicia a voz. */
    private void requestVoicePermission(final Win win) {
        if (win == null || win.w == null || win.lp == null || win.minimized || win.closing) return;
        hideBrowserForSystemUi(win);
        PermissionHelper.request(this, new String[]{Manifest.permission.RECORD_AUDIO}, new ValueCallback<boolean[]>() {
            @Override public void onReceiveValue(boolean[] granted) {
                boolean ok = granted != null && granted.length > 0 && granted[0];
                if (ok) {
                    if (win.w != null) { try { win.w.startVoiceSearchNow(); } catch (Throwable ignored) {} }
                } else {
                    toast(L.s("Permita o microfone para usar a pesquisa por voz."));
                }
            }
        }, new PermissionBridge.OnDone() {
            @Override public void onDone() { showAfterSystemUi(win); }
        });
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

    // ---------------- controle (gamepad) e diagnóstico oculto ----------------
    private static String fmt(float v) { return String.format(Locale.US, "%.2f", v); }

    private void diag(String line) {
        if (!settings.diagGamepad()) return;
        diagLines.add(line);
        while (diagLines.size() > 12) diagLines.remove(0);
        updateDiagText();
    }

    private void updateDiagText() {
        if (diagView == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append("Diagnostico do controle\n");
        sb.append("janela: ").append(browserOpen ? "aberta" : (browserMinimized ? "minimizada" : "fechada"));
        sb.append(" | janelas: ").append(wins.size());
        sb.append(" | foco: ").append(active != null && active.w != null && active.w.hasWindowFocus() ? "sim" : "nao");
        sb.append(" | a11y: ").append(KeyAccessibilityService.isEnabled(this) ? "sim" : "nao");
        for (String l : diagLines) sb.append('\n').append(l);
        diagView.setText(sb.toString());
    }

    private void showDiagPanel() {
        if (!running) return;
        if (diagView == null) {
            TextView tv = new TextView(this);
            tv.setTextColor(0xFFE6EDF3);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            tv.setTypeface(Typeface.MONOSPACE);
            tv.setBackgroundColor(0xCC101418);
            int p = dp(8);
            tv.setPadding(p, p, p, p);
            diagView = tv;
            diagLp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            diagLp.gravity = Gravity.BOTTOM | Gravity.START;
            diagLp.x = dp(8);
            diagLp.y = Math.max(dp(8), screenH - dp(96) - dp(120));
            try { wm.addView(diagView, diagLp); } catch (Throwable t) { diagView = null; diagLp = null; return; }
        }
        updateDiagText();
    }

    private void hideDiagPanel() {
        if (diagView != null) {
            try { wm.removeView(diagView); } catch (Throwable ignored) {}
        }
        diagView = null;
        diagLp = null;
    }

    public boolean onGamepadKey(int keyCode, int action, long eventTime, String source) {
        return onGamepadKey(active, keyCode, action, eventTime, source);
    }

    private boolean onGamepadKey(Win win, int keyCode, int action, long eventTime, String source) {
        diag("controle[" + source + "]: " + KeyEvent.keyCodeToString(keyCode) + " action=" + action + " t=" + eventTime);
        if (action == KeyEvent.ACTION_UP) {
            if (keyCode == KeyEvent.KEYCODE_BUTTON_START) return true;
            return win != null && win.w != null && !win.minimized && !win.closing && !win.hidden;
        }
        if (keyCode == lastGpCode && Math.abs(eventTime - lastGpTime) < 30) return true;
        lastGpCode = keyCode;
        lastGpTime = eventTime;
        if (keyCode == KeyEvent.KEYCODE_BUTTON_START) {
            if (win == null || win.closing) {
                if (wins.isEmpty()) { if (settings.windowCount() > 0) restoreWindowsFromSessions(); else openBrowser(null); }
                return true;
            }
            if (win.minimized || win.hidden) restoreWindow(win);
            else minimizeWindow(win);
            return true;
        }
        if (win == null || win.w == null || win.closing || win.minimized || win.hidden) return false;
        try { return win.w.handleGamepadKey(keyCode); } catch (Throwable t) { return false; }
    }

    /** Chamado pela acessibilidade (quando o app do jogo engole os botões do controle). */
    public static boolean onGamepadKeyFromAccessibility(int keyCode, int action, long eventTime) {
        OverlayService s = instance;
        if (s == null || !running) return false;
        return s.onGamepadKey(s.active, keyCode, action, eventTime, "acessibilidade");
    }

    // ---------------- configuração / rotação ----------------
    @Override public void onSettingsChanged() {
        if (!running) return;
        L.set(settings.language());
        ui = new Ui(this, settings);
        for (Win win : wins) {
            if (win.miniBar != null) { removeMiniBar(win); showMiniBar(win); }
        }
        if (settings.diagGamepad()) showDiagPanel(); else hideDiagPanel();
        updateNotification();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!running) return;
        updateScreenSize();
        relayoutAll();
        scheduleRotateFallback();
    }

    // ---------------- encerramento ----------------
    public void shutdown() {
        if (!running && wins.isEmpty()) return;
        running = false;
        closing = false;
        try { FileChooserBridge.cancelPending(); } catch (Throwable ignored) {}
        try { PermissionBridge.cancelPending(); } catch (Throwable ignored) {}
        stopRotateWatch();
        hideDiagPanel();
        hideConfirm();
        for (Win win : new ArrayList<>(wins)) destroyWindow(win);
        wins.clear();
        active = null;
        try { settings.removeListener(this); } catch (Throwable ignored) {}
        try { DownloadsManager.shutdown(this); } catch (Throwable ignored) {}
        try { stopForeground(true); } catch (Throwable ignored) {}
        refreshFlags();
        updateNotification();
    }

    @Override public void onDestroy() {
        if (running) shutdown();
        try { FileChooserBridge.cancelPending(); } catch (Throwable ignored) {}
        try { PermissionBridge.cancelPending(); } catch (Throwable ignored) {}
        hideDiagPanel();
        instance = null;
        try { settings.removeListener(this); } catch (Throwable ignored) {}
        foregroundStarted = false;
        super.onDestroy();
    }

    private void toast(final String msg) {
        handler.post(new Runnable() {
            @Override public void run() {
                try { Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
            }
        });
    }

    // ---------------- acessores para testes / outras classes ----------------
    public BrowserWindow browserWindow() {
        ensureActive();
        if (active != null) return active.w;
        return wins.isEmpty() ? null : wins.get(0).w;
    }
    public int windowCount() { return wins.size(); }
    public BrowserWindow windowAt(int i) { return (i >= 0 && i < wins.size()) ? wins.get(i).w : null; }
    public int activeWindowIndex() { ensureActive(); return active == null ? -1 : wins.indexOf(active); }
    public WindowManager.LayoutParams windowParams(int i) { return (i >= 0 && i < wins.size()) ? wins.get(i).lp : null; }
    public boolean windowMinimized(int i) { return i >= 0 && i < wins.size() && wins.get(i).minimized; }
    public WindowManager.LayoutParams browserParams() {
        ensureActive();
        return active != null ? active.lp : (wins.isEmpty() ? null : wins.get(0).lp);
    }
    public MiniBar miniBarView() {
        ensureActive();
        return active != null ? active.miniBar : (wins.isEmpty() ? null : wins.get(0).miniBar);
    }
    public MiniBar miniBarAt(int i) { return (i >= 0 && i < wins.size()) ? wins.get(i).miniBar : null; }
    public boolean isBrowserHiddenForSystemUi() { ensureActive(); return active != null && active.hidden; }
    public boolean isConfirmShowing() { return confirmDialog != null; }
    public ConfirmDialog currentDialog() { return confirmDialog; }
    public TextView diagPanelView() { return diagView; }
    /** Para testes: o reforço de rotação só deve ficar agendado com janela aberta e tela ligada. */
    public boolean isRotateFallbackScheduled() { return handler.hasCallbacks(rotateWatch); }
    public boolean isScreenOn() { return screenOn; }
}
