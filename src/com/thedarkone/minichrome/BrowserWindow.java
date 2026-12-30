package com.thedarkone.minichrome;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.text.TextUtils;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.UnsupportedEncodingException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Janela do Mini Chrome (v2): janela flutuante estilo Chrome com barra de título (arrastar,
 * minimizar, maximizar, fechar), abas, barra de endereço com ícones do Chrome (cadeado, lupa,
 * microfone, câmera/Lens, estrela de favoritos), casinha, abas, menu ⋮ e o WebView da aba ativa.
 * Também trata bordas de redimensionar e o controle (START, D-pad, analógico com cursor, A/B/X/Y).
 */
public class BrowserWindow extends FrameLayout {

    public interface Callbacks {
        void onDrag(int dx, int dy);
        void onDragEnd();
        void onResizeEdge(int edge, int dx, int dy);
        void onResizeEnd();
        void onMinimize();
        void onMaximizeToggle();
        void onCloseRequested();
        void onTabsChanged();
        void onToast(String message);
        void onExternalUrl(String url);
        void onAddressFocused();
        /** Site pediu para escolher arquivo(s) (input type=file). Retorne true se o serviço vai abrir o seletor. */
        default boolean onFileChooserRequested(android.webkit.ValueCallback<Uri[]> callback, String[] acceptTypes,
                                               boolean multiple, boolean capture) { return false; }
        /** Site pediu câmera/microfone (ex.: voz do ChatGPT). */
        default void onPermissionRequested(PermissionRequest request) { try { request.deny(); } catch (Throwable ignored) {} }
        default void onPermissionCancelled(PermissionRequest request) { }
        /** Botão do controle; retorne true se o serviço já tratou (inclusive para evitar repetição). */
        default boolean onGamepadKey(int keyCode, int action, long eventTime) { return false; }
        default void onGamepadMotion(float ax, float ay) { }
        /** Botão de microfone tocado sem permissão do Android: o serviço pede a permissão e chama startVoiceSearchNow(). */
        default void onVoicePermissionRequested() { }
        /** v2.2: usuário tocou nesta janela (o serviço a torna ativa e traz para a frente). */
        default void onWindowTouched() { }
        /** v2.2: menu "Nova janela". */
        default void onNewWindowRequested() { }
    }

    public static final int MAX_TABS = 5;
    public static final int CURSOR_SIZE_DP = 28;
    private static final long CURSOR_HIDE_MS = 3500;

    // Paleta estilo Chrome (tema escuro)
    public static final int C_FRAME = 0xFF1B1C1E;
    public static final int C_TOOLBAR = 0xFF2B2D31;
    public static final int C_FIELD = 0xFF17181A;
    public static final int C_LINE = 0xFF44474D;
    public static final int C_TEXT = 0xFFE8EAED;
    public static final int C_DIM = 0xFF9AA0A6;
    public static final int C_ACCENT = 0xFF8AB4F8;
    public static final int C_PAGE = 0xFF202124;
    public static final int C_CLOSE = 0xFFC5221F;
    public static final int C_CLOSE_PRESSED = 0xFFE5484D;

    /** Uma aba: o WebView, a URL, o título e o favicon. */
    public static final class BrowserTab {
        public WebView web;
        public String url;
        public String title;
        public Bitmap favicon;
        public boolean hasTitle;
        public boolean loading;
        public int progress;
        public boolean canGoBack;
        public boolean canGoForward;
    }

    private final Callbacks cb;
    private final float density;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout column;
    private LinearLayout titleBar;
    private LinearLayout tabStrip;
    private LinearLayout tabsRow;
    private IconView newTabBtn;
    private LinearLayout toolbar;
    private IconView backBtn, homeBtn, tabsBtn, menuBtn;
    private LinearLayout omnibox;
    private EditText address;
    private IconView lockIcon, micBtn, lensBtn, starBtn;
    private LinearLayout menuPanel;
    private LinearLayout bookmarksPanel;
    private LinearLayout switcherPanel;
    private ProgressLine progressLine;
    private FrameLayout content;
    private LinearLayout errorView;
    private TextView errorTitle, errorDetail;
    private ResizeGrip grip;
    private IconView maxBtn;
    private View leftEdge, rightEdge, topEdge, bottomEdge;
    private MouseCursorView cursor;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private final List<TabView> tabViews = new ArrayList<>();
    private final List<WebView> popupWebViews = new ArrayList<>();
    private int active = -1;
    private boolean loading = false;
    private boolean menuOpen = false;
    private boolean bookmarksOpen = false;
    private boolean switcherOpen = false;
    private boolean maximized = false;
    private int insetTop = 0, insetBottom = 0;
    private boolean resumed = true;

    // cursor do analógico
    private float cursorX = 0f, cursorY = 0f;
    private boolean cursorVisible = false;
    private long lastJoyTime = 0;
    private long lastMotionDiag = 0;

    // ---- v2.2: sugestões de pesquisa ----
    private LinearLayout suggestPanel;
    private LinearLayout suggestList;
    private final List<String> suggestItems = new ArrayList<>();
    private int suggestSelected = -1;
    private boolean suppressSuggest = false;
    private boolean suggestOpen = false;
    private int suggestSeq = 0;
    private Runnable pendingSuggestFetch;
    private String suggestQuery = "";
    /** Desligado nos testes para não abrir conexão de rede de verdade. */
    public static volatile boolean remoteSuggestEnabled = true;

    // ---- v2.2: seleção de texto (modo "toque no texto") ----
    private boolean selectingTextMode = false;
    private boolean selWantToast = false;

    // ---- v2.2: transferências e senhas ----
    private LinearLayout transfersPanel;
    private LinearLayout transfersList;
    private boolean transfersOpen = false;
    private Runnable transfersPoll;
    /** v2.3: atualização parcial das linhas (só o texto que mudou é reescrito). */
    static final long TRANSFERS_POLL_MS = 1000;
    private final List<TransferRow> transferRows = new ArrayList<>();
    private String renderedTransfersSig = null;
    private boolean updatingTransfers = false;
    private static final class TransferRow {
        long id; String name; int status; TextView detail; String detailText;
    }
    private LinearLayout passwordsPanel;
    private LinearLayout passwordsList;
    private boolean passwordsOpen = false;
    private LinearLayout autofillBar;
    private TextView autofillText, autofillPrimary, autofillSecondary;
    private int autofillMode = 0; // 0 nenhum, 1 preencher, 2 salvar
    private String autofillSite = "", autofillUser = "", autofillPass = "";
    private final Runnable downloadsChanged = new Runnable() {
        @Override public void run() {
            if (!transfersOpen) return;
            updateTransfersPanel();
            updateTransfersPoll();
        }
    };

    private SpeechRecognizer recognizer;

    // seleção e cópia de texto (barra própria, pois o menu nativo não aparece em janela de serviço)
    private LinearLayout selectionBar;
    private TextView selCopyBtn, selAllBtn, selPasteBtn, selCloseBtn;
    private boolean selectionBarForAddress = false;
    private WebView selectionWeb;
    private String selectionText;
    private boolean selLongPressFired = false;
    private float selDownX = 0f, selDownY = 0f;
    private long selLastExtend = 0;
    private int selTouchSlop = 0;
    private final Runnable selLongPressRunnable = new Runnable() {
        @Override public void run() { fireSelectionLongPress(); }
    };

    private final Runnable hideCursorRunnable = new Runnable() {
        @Override public void run() {
            cursorVisible = false;
            if (cursor != null) cursor.setVisibility(INVISIBLE);
        }
    };

    public BrowserWindow(Context c, Callbacks cb) {
        super(c);
        this.cb = cb;
        this.density = c.getResources().getDisplayMetrics().density;
        setBackground(makeFrameBg());
        setClipToOutline(true);
        setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(true);
        build();
        try { DownloadsManager.addListener(downloadsChanged); } catch (Throwable ignored) {}
    }

    private int dp(float v) { return Math.round(v * density); }

    private GradientDrawable makeFrameBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(C_FRAME);
        g.setCornerRadius(dp(12));
        g.setStroke(Math.max(1, dp(1)), C_LINE);
        return g;
    }

    private GradientDrawable round(float radiusDp, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable roundTop(float radiusDp, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        float r = dp(radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    private StateListDrawable pressBg(float radiusDp, int normal, int pressed) {
        StateListDrawable sd = new StateListDrawable();
        sd.addState(new int[]{android.R.attr.state_pressed}, round(radiusDp, pressed));
        sd.addState(new int[]{}, round(radiusDp, normal));
        return sd;
    }

    // ------------------------------------------------------------------ montagem

    private void build() {
        column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        buildTitleBar();
        buildTabStrip();
        buildToolbar();
        buildMenu();
        buildBookmarksPanel();
        buildSwitcherPanel();
        buildTransfersPanel();
        buildPasswordsPanel();
        buildProgressAndContent();

        // bordas para redimensionar (ficam por cima do conteúdo, finas)
        leftEdge = makeEdge(BrowserGeometry.EDGE_LEFT);
        rightEdge = makeEdge(BrowserGeometry.EDGE_RIGHT);
        topEdge = makeEdge(BrowserGeometry.EDGE_TOP);
        bottomEdge = makeEdge(BrowserGeometry.EDGE_BOTTOM);
        int edgeW = dp(7), topH = dp(34), bottomH = dp(8);
        LayoutParams llp = new LayoutParams(edgeW, LayoutParams.MATCH_PARENT, Gravity.START);
        llp.topMargin = topH;
        addView(leftEdge, llp);
        LayoutParams rlp = new LayoutParams(edgeW, LayoutParams.MATCH_PARENT, Gravity.END);
        rlp.topMargin = topH;
        addView(rightEdge, rlp);
        LayoutParams tlp = new LayoutParams(LayoutParams.MATCH_PARENT, dp(6), Gravity.TOP);
        tlp.topMargin = topH;
        addView(topEdge, tlp);
        LayoutParams blp = new LayoutParams(LayoutParams.MATCH_PARENT, bottomH, Gravity.BOTTOM);
        addView(bottomEdge, blp);

        // alça de redimensionar no canto inferior direito
        grip = new ResizeGrip(getContext());
        LayoutParams glp = new LayoutParams(dp(30), dp(30), Gravity.BOTTOM | Gravity.END);
        glp.bottomMargin = dp(2);
        glp.rightMargin = dp(2);
        addView(grip, glp);
        grip.setOnTouchListener(new ResizeTouch(BrowserGeometry.EDGE_RIGHT | BrowserGeometry.EDGE_BOTTOM, grip));

        // cursor do analógico (topo de tudo, não intercepta toques)
        cursor = new MouseCursorView(getContext());
        LayoutParams clp = new LayoutParams(dp(CURSOR_SIZE_DP), dp(CURSOR_SIZE_DP), Gravity.TOP | Gravity.START);
        addView(cursor, clp);
        cursor.setVisibility(INVISIBLE);
    }

    private View makeEdge(int edge) {
        View v = new View(getContext());
        v.setBackgroundColor(Color.TRANSPARENT);
        v.setOnTouchListener(new ResizeTouch(edge, null));
        return v;
    }

    private void buildTitleBar() {
        titleBar = new LinearLayout(getContext());
        titleBar.setOrientation(LinearLayout.HORIZONTAL);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setBackgroundColor(C_FRAME);
        titleBar.setPadding(dp(9), 0, dp(4), 0);

        ChromeLogoView logo = new ChromeLogoView(getContext());
        titleBar.addView(logo, new LinearLayout.LayoutParams(dp(16), dp(16)));

        TextView title = new TextView(getContext());
        title.setText("Mini Chrome");
        title.setTextColor(C_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setIncludeFontPadding(false);
        title.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(7);
        titleBar.addView(title, tlp);

        View spacer = new View(getContext());
        titleBar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        // botões estilo Windows: minimizar, maximizar/restaurar, fechar (pede confirmação)
        IconView minBtn = winButton(IconView.MIN, C_TEXT, pressBg(5, Color.TRANSPARENT, 0x33FFFFFF));
        minBtn.setContentDescription(L.s("Minimizar"));
        minBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cb.onMinimize(); }
        });
        titleBar.addView(minBtn, winBtnLp());

        maxBtn = winButton(IconView.MAX, C_TEXT, pressBg(5, Color.TRANSPARENT, 0x33FFFFFF));
        maxBtn.setContentDescription(L.s("Maximizar ou restaurar"));
        maxBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cb.onMaximizeToggle(); }
        });
        titleBar.addView(maxBtn, winBtnLp());

        IconView closeBtn = winButton(IconView.CLOSE, 0xFFFFFFFF, pressBg(5, C_CLOSE, C_CLOSE_PRESSED));
        closeBtn.setContentDescription(L.s("Fechar janela"));
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cb.onCloseRequested(); }
        });
        LinearLayout.LayoutParams clp = winBtnLp();
        clp.leftMargin = dp(6);
        titleBar.addView(closeBtn, clp);

        DragTouch drag = new DragTouch();
        titleBar.setOnTouchListener(drag);
        logo.setOnTouchListener(drag);
        title.setOnTouchListener(drag);

        column.addView(titleBar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));
    }

    private LinearLayout.LayoutParams winBtnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(26));
        lp.leftMargin = dp(3);
        return lp;
    }

    private IconView winButton(int kind, int color, android.graphics.drawable.Drawable bg) {
        IconView v = new IconView(getContext(), kind, color);
        v.setBackground(bg);
        v.setClickable(true);
        v.setFocusable(false);
        return v;
    }

    private void buildTabStrip() {
        tabStrip = new LinearLayout(getContext());
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setGravity(Gravity.BOTTOM);
        tabStrip.setBackgroundColor(C_FRAME);
        tabStrip.setPadding(dp(6), 0, dp(4), 0);

        tabsRow = new LinearLayout(getContext());
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        tabStrip.addView(tabsRow, rlp);

        newTabBtn = new IconView(getContext(), IconView.PLUS, C_TEXT);
        newTabBtn.setBackground(pressBg(8, Color.TRANSPARENT, 0x33FFFFFF));
        newTabBtn.setClickable(true);
        newTabBtn.setContentDescription(L.s("Nova aba"));
        newTabBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { addTab(homeUrl(), true); }
        });
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(dp(30), dp(30));
        nlp.leftMargin = dp(3);
        nlp.bottomMargin = dp(2);
        tabStrip.addView(newTabBtn, nlp);

        column.addView(tabStrip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)));
    }

    private void buildToolbar() {
        toolbar = new LinearLayout(getContext());
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(C_TOOLBAR);
        toolbar.setPadding(dp(2), dp(5), dp(2), dp(5));

        backBtn = navButton(IconView.BACK, "Voltar", new OnClickListener() {
            @Override public void onClick(View v) { goBack(); }
        });
        homeBtn = navButton(IconView.HOME, "Página inicial", new OnClickListener() {
            @Override public void onClick(View v) { goHome(); }
        });

        // pílula estilo Chrome: [cadeado/lupa] endereço [microfone] [câmera/Lens] [estrela]
        omnibox = new LinearLayout(getContext());
        omnibox.setOrientation(LinearLayout.HORIZONTAL);
        omnibox.setGravity(Gravity.CENTER_VERTICAL);
        omnibox.setBackground(round(20, C_FIELD));
        omnibox.setPadding(dp(9), 0, dp(2), 0);

        lockIcon = new IconView(getContext(), IconView.SEARCH, C_DIM);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(15), dp(15));
        llp.rightMargin = dp(4);
        omnibox.addView(lockIcon, llp);

        address = new EditText(getContext());
        address.setBackground(null);
        address.setTextColor(C_TEXT);
        address.setHintTextColor(C_DIM);
        address.setHint(L.s("Pesquisar ou digitar endereço"));
        address.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setSelectAllOnFocus(true);
        address.setPadding(dp(2), 0, dp(2), 0);
        address.setIncludeFontPadding(false);
        address.setFocusable(true);
        address.setFocusableInTouchMode(true);
        address.setShowSoftInputOnFocus(true);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        omnibox.addView(address, alp);

        micBtn = inlineIcon(IconView.MIC, "Pesquisar por voz", new OnClickListener() {
            @Override public void onClick(View v) { startVoiceSearch(); }
        });
        omnibox.addView(micBtn, inlineLp());

        lensBtn = inlineIcon(IconView.LENS, "Pesquisar com a câmera (Lens)", new OnClickListener() {
            @Override public void onClick(View v) { addTab("https://lens.google.com/", true); }
        });
        omnibox.addView(lensBtn, inlineLp());

        starBtn = inlineIcon(IconView.STAR, "Adicionar aos favoritos", new OnClickListener() {
            @Override public void onClick(View v) { toggleBookmark(); }
        });
        omnibox.addView(starBtn, inlineLp());

        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        olp.leftMargin = dp(1);
        olp.rightMargin = dp(1);
        toolbar.addView(omnibox, olp);

        tabsBtn = navButton(IconView.TABS, "Abas", new OnClickListener() {
            @Override public void onClick(View v) { setSwitcherOpen(!switcherOpen); }
        });
        menuBtn = navButton(IconView.MENU, "Menu", new OnClickListener() {
            @Override public void onClick(View v) { setMenuOpen(!menuOpen); }
        });

        address.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { focusAddress(); }
        });
        address.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                // barra própria (Copiar / Colar / Selecionar tudo): o menu nativo não aparece na janela flutuante
                try { address.requestFocus(); } catch (Throwable ignored) {}
                showSelectionBar(true);
                return true;
            }
        });
        address.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                BrowserTab t = activeTab();
                if (t == null) return;
                if (hasFocus) {
                    suppressSuggest = true;
                    address.setText(t.url != null ? t.url : "");
                    suppressSuggest = false;
                    address.setSelection(address.getText().length());
                    showKeyboard(address);
                    if (cb != null) cb.onAddressFocused();
                } else {
                    hideSuggestions();
                    suppressSuggest = true;
                    address.setText(t.url != null ? AddressBar.display(t.url) : "");
                    suppressSuggest = false;
                }
            }
        });
        address.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    if (suggestOpen && suggestSelected >= 0 && suggestSelected < suggestItems.size()) {
                        chooseSuggestion(suggestItems.get(suggestSelected));
                    } else {
                        navigateFromAddress();
                    }
                    return true;
                }
                return false;
            }
        });
        // v2.2: sugestões de pesquisa estilo Chrome (histórico + Google Suggest)
        address.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressSuggest || !address.hasFocus()) return;
                onAddressTyped(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        address.setOnKeyListener(new OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event == null || event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (!suggestOpen) return false;
                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) { moveSuggestion(1); return true; }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) { moveSuggestion(-1); return true; }
                if (keyCode == KeyEvent.KEYCODE_ESCAPE) { hideSuggestions(); return true; }
                return false;
            }
        });

        column.addView(toolbar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));
    }

    private IconView navButton(int kind, String desc, OnClickListener l) {
        IconView v = new IconView(getContext(), kind, C_TEXT);
        v.setBackground(pressBg(18, Color.TRANSPARENT, 0x2EFFFFFF));
        v.setClickable(true);
        v.setFocusable(false);
        v.setContentDescription(L.s(desc));
        v.setOnClickListener(l);
        toolbar.addView(v, new LinearLayout.LayoutParams(dp(32), dp(36)));
        return v;
    }

    private IconView inlineIcon(int kind, String desc, OnClickListener l) {
        IconView v = new IconView(getContext(), kind, C_DIM);
        v.setBackground(pressBg(14, Color.TRANSPARENT, 0x2EFFFFFF));
        v.setClickable(true);
        v.setFocusable(false);
        v.setContentDescription(L.s(desc));
        v.setOnClickListener(l);
        return v;
    }

    private LinearLayout.LayoutParams inlineLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(26), dp(26));
        lp.leftMargin = dp(1);
        return lp;
    }

    private void buildMenu() {
        menuPanel = new LinearLayout(getContext());
        menuPanel.setOrientation(LinearLayout.VERTICAL);
        menuPanel.setBackgroundColor(C_TOOLBAR);
        menuPanel.setPadding(dp(6), dp(4), dp(6), dp(6));
        menuPanel.setVisibility(GONE);

        menuRow(menuPanel, IconView.PLUS, "Nova aba", new Runnable() {
            @Override public void run() { addTab(homeUrl(), true); }
        });
        menuRow(menuPanel, IconView.WINDOW, "Nova janela", new Runnable() {
            @Override public void run() { if (cb != null) cb.onNewWindowRequested(); }
        });
        menuRow(menuPanel, IconView.STAR, "Favoritos", new Runnable() {
            @Override public void run() { setBookmarksOpen(true); }
        });
        menuRow(menuPanel, IconView.DOWNLOAD, "Transferências", new Runnable() {
            @Override public void run() { setTransfersOpen(true); }
        });
        menuRow(menuPanel, IconView.KEY, "Senhas salvas", new Runnable() {
            @Override public void run() { setPasswordsOpen(true); }
        });
        menuRow(menuPanel, IconView.LOCK, "Salvar senha desta página", new Runnable() {
            @Override public void run() { savePasswordFromPage(); }
        });
        menuRow(menuPanel, IconView.SEARCH, "Selecionar texto", new Runnable() {
            @Override public void run() { armSelectTextMode(); }
        });
        menuRow(menuPanel, IconView.FORWARD, "Avançar", new Runnable() {
            @Override public void run() { goForward(); }
        });
        menuRow(menuPanel, IconView.HOME, "Página inicial", new Runnable() {
            @Override public void run() { goHome(); }
        });
        menuRow(menuPanel, IconView.RELOAD, "Recarregar página", new Runnable() {
            @Override public void run() { reload(); }
        });
        menuRow(menuPanel, IconView.CLOSE, "Fechar janela", new Runnable() {
            @Override public void run() { cb.onCloseRequested(); }
        });
        column.addView(menuPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void menuRow(LinearLayout parent, int icon, String label, final Runnable action) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));
        row.setBackground(pressBg(8, Color.TRANSPARENT, 0x2EFFFFFF));
        row.setClickable(true);
        row.addView(new IconView(getContext(), icon, C_DIM), new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView tv = new TextView(getContext());
        tv.setText(L.s(label));
        tv.setTextColor(C_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(12);
        row.addView(tv, tlp);
        row.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                setMenuOpen(false);
                action.run();
            }
        });
        parent.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void buildBookmarksPanel() {
        bookmarksPanel = new LinearLayout(getContext());
        bookmarksPanel.setOrientation(LinearLayout.VERTICAL);
        bookmarksPanel.setBackgroundColor(C_FRAME);
        bookmarksPanel.setPadding(dp(8), dp(6), dp(8), dp(8));
        bookmarksPanel.setVisibility(GONE);
        column.addView(bookmarksPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void rebuildBookmarksPanel() {
        if (bookmarksPanel == null) return;
        bookmarksPanel.removeAllViews();
        TextView header = new TextView(getContext());
        header.setText(L.s("Favoritos"));
        header.setTextColor(C_DIM);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setPadding(dp(6), dp(4), dp(6), dp(6));
        bookmarksPanel.addView(header);
        List<String[]> list = Settings.get(getContext()).bookmarks();
        if (list.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(L.s("Nenhum favorito ainda."));
            empty.setTextColor(C_DIM);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            empty.setPadding(dp(6), dp(6), dp(6), dp(8));
            bookmarksPanel.addView(empty);
            return;
        }
        for (final String[] b : list) {
            final String url = b[1];
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(8), dp(4), dp(8));
            row.setBackground(pressBg(8, Color.TRANSPARENT, 0x2EFFFFFF));
            row.setClickable(true);
            row.addView(new IconView(getContext(), IconView.STAR_FILLED, C_ACCENT), new LinearLayout.LayoutParams(dp(16), dp(16)));
            TextView tv = new TextView(getContext());
            String label = (b[0] != null && !b[0].trim().isEmpty()) ? b[0] : AddressBar.display(url);
            tv.setText(label);
            tv.setTextColor(C_TEXT);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(10);
            row.addView(tv, tlp);
            IconView rm = new IconView(getContext(), IconView.CLOSE, C_DIM);
            rm.setBackground(pressBg(12, Color.TRANSPARENT, 0x2EFFFFFF));
            rm.setClickable(true);
            rm.setContentDescription(L.s("Remover dos favoritos"));
            rm.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    Settings.get(getContext()).removeBookmark(url);
                    rebuildBookmarksPanel();
                    updateBookmarkIcon();
                }
            });
            row.addView(rm, new LinearLayout.LayoutParams(dp(26), dp(26)));
            row.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    setBookmarksOpen(false);
                    if (activeTab() == null) addTab(url, true);
                    else loadInActiveTab(url);
                }
            });
            bookmarksPanel.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    private void buildSwitcherPanel() {
        switcherPanel = new LinearLayout(getContext());
        switcherPanel.setOrientation(LinearLayout.VERTICAL);
        switcherPanel.setBackgroundColor(C_FRAME);
        switcherPanel.setPadding(dp(8), dp(6), dp(8), dp(8));
        switcherPanel.setVisibility(GONE);
        column.addView(switcherPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void rebuildSwitcherPanel() {
        if (switcherPanel == null) return;
        switcherPanel.removeAllViews();
        TextView header = new TextView(getContext());
        header.setText(L.s("Abas"));
        header.setTextColor(C_DIM);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setPadding(dp(6), dp(4), dp(6), dp(6));
        switcherPanel.addView(header);
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            final BrowserTab tab = tabs.get(i);
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(8), dp(4), dp(8));
            row.setBackground(pressBg(8, i == active ? C_TOOLBAR : Color.TRANSPARENT, 0x2EFFFFFF));
            row.setClickable(true);
            row.addView(new IconView(getContext(), IconView.GLOBE, C_DIM), new LinearLayout.LayoutParams(dp(15), dp(15)));
            TextView tv = new TextView(getContext());
            String label = tab.hasTitle && tab.title != null && !tab.title.isEmpty() ? tab.title : AddressBar.host(tab.url);
            tv.setText(L.s(label));
            tv.setTextColor(C_TEXT);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(10);
            row.addView(tv, tlp);
            IconView rm = new IconView(getContext(), IconView.CLOSE, C_DIM);
            rm.setBackground(pressBg(12, Color.TRANSPARENT, 0x2EFFFFFF));
            rm.setClickable(true);
            rm.setContentDescription(L.s("Fechar"));
            rm.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { closeTab(idx); }
            });
            row.addView(rm, new LinearLayout.LayoutParams(dp(26), dp(26)));
            row.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    setSwitcherOpen(false);
                    selectTab(idx);
                }
            });
            switcherPanel.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        LinearLayout add = new LinearLayout(getContext());
        add.setOrientation(LinearLayout.HORIZONTAL);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setPadding(dp(10), dp(9), dp(10), dp(9));
        add.setBackground(pressBg(8, Color.TRANSPARENT, 0x2EFFFFFF));
        add.setClickable(true);
        add.addView(new IconView(getContext(), IconView.PLUS, C_DIM), new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView tv = new TextView(getContext());
        tv.setText(L.s("Nova aba"));
        tv.setTextColor(C_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = dp(10);
        add.addView(tv, tlp);
        add.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                setSwitcherOpen(false);
                addTab(homeUrl(), true);
            }
        });
        switcherPanel.addView(add, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void buildProgressAndContent() {
        progressLine = new ProgressLine(getContext());
        progressLine.setProgress(0);
        column.addView(progressLine, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)));

        content = new FrameLayout(getContext());
        content.setBackgroundColor(C_PAGE);
        column.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        buildSelectionBar();

        // tela de erro (estilo Chrome) por cima do conteúdo
        errorView = new LinearLayout(getContext());
        errorView.setOrientation(LinearLayout.VERTICAL);
        errorView.setGravity(Gravity.CENTER_HORIZONTAL);
        errorView.setBackgroundColor(C_PAGE);
        errorView.setPadding(dp(26), dp(24), dp(26), dp(24));
        errorView.setVisibility(GONE);

        IconView errIcon = new IconView(getContext(), IconView.ERROR, C_DIM);
        errorView.addView(errIcon, new LinearLayout.LayoutParams(dp(52), dp(52)));

        errorTitle = new TextView(getContext());
        errorTitle.setText(L.s("Não foi possível acessar esta página"));
        errorTitle.setTextColor(C_TEXT);
        errorTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        errorTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        etlp.topMargin = dp(14);
        errorView.addView(errorTitle, etlp);

        errorDetail = new TextView(getContext());
        errorDetail.setTextColor(C_DIM);
        errorDetail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        errorDetail.setGravity(Gravity.CENTER);
        errorDetail.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams edlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        edlp.topMargin = dp(8);
        errorView.addView(errorDetail, edlp);

        TextView retry = new TextView(getContext());
        retry.setText(L.s("Tentar novamente"));
        retry.setTextColor(0xFF0B1220);
        retry.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        retry.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        retry.setGravity(Gravity.CENTER);
        retry.setBackground(round(18, C_ACCENT));
        retry.setPadding(dp(20), dp(10), dp(20), dp(10));
        retry.setClickable(true);
        retry.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { retryActive(); }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(18);
        errorView.addView(retry, rlp);

        content.addView(errorView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        // v2.2: lista de sugestões da barra de endereço (por cima do WebView, dentro da janela)
        suggestPanel = new LinearLayout(getContext());
        suggestPanel.setOrientation(LinearLayout.VERTICAL);
        suggestPanel.setBackgroundColor(0xFF23262B);
        suggestPanel.setElevation(dp(8));
        suggestPanel.setVisibility(GONE);
        suggestList = new LinearLayout(getContext());
        suggestList.setOrientation(LinearLayout.VERTICAL);
        suggestPanel.addView(suggestList, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams sglp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP);
        content.addView(suggestPanel, sglp);

        // v2.2: barra de preencher/salvar senha (aparece no rodapé do conteúdo)
        autofillBar = new LinearLayout(getContext());
        autofillBar.setOrientation(LinearLayout.HORIZONTAL);
        autofillBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable afbg = new GradientDrawable();
        afbg.setColor(0xF2282A2E);
        afbg.setCornerRadius(dp(14));
        afbg.setStroke(Math.max(1, dp(1)), C_LINE);
        autofillBar.setBackground(afbg);
        autofillBar.setElevation(dp(6));
        autofillBar.setPadding(dp(12), dp(4), dp(4), dp(4));
        autofillBar.setVisibility(GONE);
        autofillText = new TextView(getContext());
        autofillText.setTextColor(C_TEXT);
        autofillText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        autofillText.setSingleLine(true);
        autofillText.setEllipsize(TextUtils.TruncateAt.END);
        autofillBar.addView(autofillText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        autofillPrimary = selectionButton("Preencher", new OnClickListener() {
            @Override public void onClick(View v) { onAutofillPrimary(); }
        });
        autofillBar.addView(autofillPrimary);
        autofillSecondary = selectionButton(L.s("Agora não"), new OnClickListener() {
            @Override public void onClick(View v) { hideAutofillBar(); }
        });
        autofillBar.addView(autofillSecondary);
        LayoutParams aflp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        aflp.bottomMargin = dp(10);
        aflp.leftMargin = dp(8);
        aflp.rightMargin = dp(8);
        content.addView(autofillBar, aflp);
    }

    private void buildSelectionBar() {
        selectionBar = new LinearLayout(getContext());
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF2282A2E);
        bg.setCornerRadius(dp(18));
        bg.setStroke(Math.max(1, dp(1)), C_LINE);
        selectionBar.setBackground(bg);
        selectionBar.setElevation(dp(6));
        selectionBar.setPadding(dp(4), dp(2), dp(4), dp(2));
        selectionBar.setVisibility(GONE);
        selectionBar.setClickable(true);
        selCopyBtn = selectionButton(L.s("Copiar"), new OnClickListener() {
            @Override public void onClick(View v) { copySelection(); }
        });
        selectionBar.addView(selCopyBtn);
        selAllBtn = selectionButton(L.s("Selecionar tudo"), new OnClickListener() {
            @Override public void onClick(View v) { selectAllText(); }
        });
        selectionBar.addView(selAllBtn);
        selPasteBtn = selectionButton(L.s("Colar"), new OnClickListener() {
            @Override public void onClick(View v) { pasteIntoAddress(); }
        });
        selPasteBtn.setVisibility(GONE);
        selectionBar.addView(selPasteBtn);
        selCloseBtn = selectionButton("✕", new OnClickListener() {
            @Override public void onClick(View v) { hideSelectionBar(); }
        });
        selectionBar.addView(selCloseBtn);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        lp.topMargin = dp(8);
        lp.rightMargin = dp(8);
        content.addView(selectionBar, lp);
    }

    private TextView selectionButton(String label, OnClickListener l) {
        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(C_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setBackground(pressBg(16, Color.TRANSPARENT, 0x33FFFFFF));
        tv.setClickable(true);
        tv.setOnClickListener(l);
        return tv;
    }

    /** Reserva espaço das barras do sistema quando a janela está maximizada. */
    public void setWindowInsets(int top, int bottom) {
        insetTop = top;
        insetBottom = bottom;
        column.setPadding(0, maximized ? top : 0, 0, maximized ? bottom : 0);
    }

    public void setMaximized(boolean max) {
        maximized = max;
        maxBtn.setKind(max ? IconView.RESTORE : IconView.MAX);
        int vis = max ? GONE : VISIBLE;
        grip.setVisibility(vis);
        leftEdge.setVisibility(vis);
        rightEdge.setVisibility(vis);
        topEdge.setVisibility(vis);
        bottomEdge.setVisibility(vis);
        column.setPadding(0, max ? insetTop : 0, 0, max ? insetBottom : 0);
    }

    public boolean isMaximized() { return maximized; }

    // ------------------------------------------------------------------ v2.2: sugestões de pesquisa

    /** Chamado quando o usuário digita na barra de endereço: histórico local na hora + Google Suggest. */
    public void showSuggestions(String typed) {
        String query = typed == null ? "" : typed.trim();
        if (query.isEmpty()) {
            List<String> hist = Suggestions.filterHistory(Settings.get(getContext()).searchHistory(), "");
            if (hist.isEmpty()) { hideSuggestions(); return; }
            suggestQuery = "";
            suggestSelected = -1;
            suggestItems.clear();
            suggestItems.addAll(hist);
            showSuggestPanel();
            return;
        }
        if (Suggestions.looksLikeAddress(query)) { hideSuggestions(); return; }
        suggestQuery = query;
        suggestSelected = -1;
        List<String> hist = Suggestions.filterHistory(Settings.get(getContext()).searchHistory(), query);
        suggestItems.clear();
        suggestItems.addAll(hist);
        showSuggestPanel();
        scheduleRemoteSuggest(query);
    }

    private void scheduleRemoteSuggest(final String query) {
        if (!remoteSuggestEnabled) return;
        final int seq = ++suggestSeq;
        final String lang = L.get();
        if (pendingSuggestFetch != null) handler.removeCallbacks(pendingSuggestFetch);
        pendingSuggestFetch = new Runnable() {
            @Override public void run() {
                pendingSuggestFetch = null;
                Bg.io(new Runnable() {
                    @Override public void run() {
                        final List<String> remote = fetchRemoteSuggestions(query, lang);
                        if (remote == null || remote.isEmpty()) return;
                        Bg.post(new Runnable() {
                            @Override public void run() {
                                if (seq != suggestSeq || !suggestOpen) return;
                                applyRemoteSuggestions(query, remote);
                            }
                        });
                    }
                });
            }
        };
        handler.postDelayed(pendingSuggestFetch, 160);
    }

    private static List<String> fetchRemoteSuggestions(String query, String lang) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(Suggestions.suggestUrl(query, lang));
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(1200);
            conn.setReadTimeout(1200);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) { sb.append(line); if (sb.length() > 20000) break; }
            br.close();
            return Suggestions.parseSuggest(sb.toString());
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (conn != null) conn.disconnect(); } catch (Throwable ignored) {}
        }
    }

    /** Junta o histórico local com as sugestões remotas recebidas do Google. */
    public void applyRemoteSuggestions(String query, List<String> remote) {
        if (query == null || remote == null || !suggestOpen) return;
        if (!query.equals(suggestQuery)) return;
        List<String> hist = Suggestions.filterHistory(Settings.get(getContext()).searchHistory(), query);
        List<String> merged = Suggestions.merge(hist, remote);
        suggestItems.clear();
        suggestItems.addAll(merged);
        if (suggestSelected >= suggestItems.size()) suggestSelected = -1;
        rebuildSuggestRows();
    }

    private void showSuggestPanel() {
        if (suggestPanel == null) return;
        suggestOpen = true;
        suggestPanel.setVisibility(VISIBLE);
        try { suggestPanel.bringToFront(); } catch (Throwable ignored) {}
        rebuildSuggestRows();
    }

    /** TextWatcher da barra de endereço: mostra sugestões enquanto o campo tem foco. */
    private void onAddressTyped(String q) {
        if (suppressSuggest) return;
        if (address == null || !address.hasFocus()) return;
        showSuggestions(q);
    }

    /** Fecha a lista de sugestões. */
    public void hideSuggestions() {
        if (pendingSuggestFetch != null) { handler.removeCallbacks(pendingSuggestFetch); pendingSuggestFetch = null; }
        suggestSeq++;
        suggestOpen = false;
        suggestSelected = -1;
        suggestQuery = "";
        suggestItems.clear();
        if (suggestPanel != null) suggestPanel.setVisibility(GONE);
    }

    public boolean isSuggestOpen() { return suggestOpen; }
    public List<String> suggestionItems() { return new ArrayList<>(suggestItems); }
    public int selectedSuggestion() { return suggestSelected; }

    /** Move a seleção na lista de sugestões (setas do teclado/controle). */
    public void moveSuggestion(int dir) {
        if (!suggestOpen || suggestItems.isEmpty()) return;
        int n = suggestItems.size();
        if (suggestSelected < 0) suggestSelected = dir > 0 ? 0 : n - 1;
        else suggestSelected = (suggestSelected + dir + n) % n;
        String text = suggestItems.get(suggestSelected);
        suppressSuggest = true;
        address.setText(text);
        address.setSelection(address.getText().length());
        suppressSuggest = false;
        rebuildSuggestRows();
    }

    /** Escolhe uma sugestão: coloca no campo, fecha a lista e navega/pesquisa. */
    public void chooseSuggestion(String text) {
        if (text == null) return;
        suppressSuggest = true;
        address.setText(text);
        address.setSelection(address.getText().length());
        suppressSuggest = false;
        hideSuggestions();
        navigateFromAddress();
    }

    private void rebuildSuggestRows() {
        if (suggestList == null) return;
        suggestList.removeAllViews();
        List<String> history = Settings.get(getContext()).searchHistory();
        if (suggestItems.isEmpty()) {
            if (!suggestQuery.isEmpty()) addSuggestRow(suggestQuery, IconView.SEARCH, -1, true);
        } else {
            for (int i = 0; i < suggestItems.size(); i++) {
                String it = suggestItems.get(i);
                addSuggestRow(it, history.contains(it) ? IconView.CLOCK : IconView.SEARCH, i, false);
            }
        }
        if (!history.isEmpty()) addSuggestClearRow();
    }

    private void addSuggestRow(final String text, int icon, final int index, final boolean searchAction) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setClickable(true);
        if (index >= 0 && index == suggestSelected) row.setBackgroundColor(0x334A90FF);
        else row.setBackground(pressBg(0, Color.TRANSPARENT, 0x2EFFFFFF));
        row.addView(new IconView(getContext(), icon, C_DIM), new LinearLayout.LayoutParams(dp(17), dp(17)));
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(C_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(11);
        row.addView(tv, tlp);
        row.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (searchAction) { hideSuggestions(); navigateFromAddress(); }
                else chooseSuggestion(text);
            }
        });
        suggestList.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void addSuggestClearRow() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setClickable(true);
        row.setBackground(pressBg(0, Color.TRANSPARENT, 0x2EFFFFFF));
        row.addView(new IconView(getContext(), IconView.TRASH, C_DIM), new LinearLayout.LayoutParams(dp(17), dp(17)));
        TextView tv = new TextView(getContext());
        tv.setText(L.s("Limpar histórico"));
        tv.setTextColor(C_DIM);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(11);
        row.addView(tv, tlp);
        row.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                Settings.get(getContext()).clearSearchHistory();
                if (cb != null) cb.onToast(L.s("Histórico de pesquisa limpo"));
                hideSuggestions();
            }
        });
        suggestList.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    // ------------------------------------------------------------------ v2.2: transferências (downloads)

    private void buildTransfersPanel() {
        transfersPanel = new LinearLayout(getContext());
        transfersPanel.setOrientation(LinearLayout.VERTICAL);
        transfersPanel.setBackgroundColor(C_FRAME);
        transfersPanel.setPadding(dp(8), dp(6), dp(8), dp(8));
        transfersPanel.setVisibility(GONE);
        transfersList = new LinearLayout(getContext());
        transfersList.setOrientation(LinearLayout.VERTICAL);
        transfersPanel.addView(transfersList, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        column.addView(transfersPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    public boolean isTransfersOpen() { return transfersOpen; }

    public void setTransfersOpen(boolean open) {
        transfersOpen = open;
        if (open) {
            setMenuOpen(false);
            setBookmarksOpen(false);
            setSwitcherOpen(false);
            setPasswordsOpen(false);
            try { DownloadsManager.refresh(getContext()); } catch (Throwable ignored) {}
            rebuildTransfersPanel();
            updateTransfersPoll();
        } else {
            stopTransfersPoll();
        }
        transfersPanel.setVisibility(open ? VISIBLE : GONE);
    }

    /** Só existe polling enquanto o painel está aberto E há download em andamento (1 s). */
    private void updateTransfersPoll() {
        stopTransfersPoll();
        if (!transfersOpen || !hasRunningTransfers()) return;
        transfersPoll = new Runnable() {
            @Override public void run() {
                transfersPoll = null;
                if (!transfersOpen) return;
                try { DownloadsManager.refresh(getContext()); } catch (Throwable ignored) {}
                if (!transfersOpen) return;
                updateTransfersPanel();
                updateTransfersPoll();
            }
        };
        handler.postDelayed(transfersPoll, TRANSFERS_POLL_MS);
    }

    private void stopTransfersPoll() {
        if (transfersPoll != null) { handler.removeCallbacks(transfersPoll); transfersPoll = null; }
    }

    private boolean hasRunningTransfers() {
        try {
            for (Downloads.Entry e : Settings.get(getContext()).downloads()) {
                if (e != null && e.status == Downloads.STATUS_RUNNING) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Para testes: o polling de transferências está ativo? */
    public boolean isTransfersPolling() { return transfersPoll != null; }
    /** Para testes: quantidade de linhas (holders) montadas no painel de transferências. */
    public int transferRowCount() { return transferRows.size(); }

    private static String transfersSignature(List<Downloads.Entry> list) {
        StringBuilder sb = new StringBuilder();
        if (list != null) {
            for (Downloads.Entry e : list) {
                if (e == null) continue;
                sb.append(e.id).append('|').append(e.status).append('|').append(e.isDone()).append('|').append(e.name).append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * v2.3: atualiza o painel sem recriar as views. Se só o progresso mudou, reescreve apenas o
     * TextView de detalhe da linha alterada; se entrou/saiu item ou mudou o status, refaz a lista.
     */
    public void updateTransfersPanel() {
        if (transfersPanel == null || transfersList == null || updatingTransfers) return;
        List<Downloads.Entry> list = Settings.get(getContext()).downloads();
        if (!transfersSignature(list).equals(renderedTransfersSig)) {
            rebuildTransfersPanel();
            return;
        }
        updatingTransfers = true;
        try {
            int n = Math.min(list.size(), transferRows.size());
            for (int i = 0; i < n; i++) {
                Downloads.Entry e = list.get(i);
                if (e == null) continue;
                TransferRow r = transferRows.get(i);
                String d = transferDetail(e);
                if (r.detail != null && !d.equals(r.detailText)) {
                    r.detailText = d;
                    r.detail.setText(d);
                }
            }
        } finally {
            updatingTransfers = false;
        }
    }

    public void rebuildTransfersPanel() {
        if (transfersPanel == null || transfersList == null || updatingTransfers) return;
        updatingTransfers = true;
        try { buildTransfersPanelRows(); } finally { updatingTransfers = false; }
    }

    private void buildTransfersPanelRows() {
        transferRows.clear();
        transfersList.removeAllViews();
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(getContext());
        title.setText(L.s("Transferências"));
        title.setTextColor(C_DIM);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView folder = selectionButton(L.s("Abrir pasta"), new OnClickListener() {
            @Override public void onClick(View v) {
                if (!DownloadsManager.openFolder(getContext()) && cb != null) cb.onToast(L.s("Não foi possível abrir a pasta de downloads."));
            }
        });
        header.addView(folder);
        TextView clear = selectionButton(L.s("Limpar lista"), new OnClickListener() {
            @Override public void onClick(View v) { DownloadsManager.clear(getContext()); }
        });
        header.addView(clear);
        TextView close = selectionButton("✕", new OnClickListener() {
            @Override public void onClick(View v) { setTransfersOpen(false); }
        });
        header.addView(close);
        transfersList.addView(header, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        List<Downloads.Entry> list = Settings.get(getContext()).downloads();
        renderedTransfersSig = transfersSignature(list);
        if (list.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(L.s("Nenhuma transferência."));
            empty.setTextColor(C_DIM);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            empty.setPadding(dp(6), dp(8), dp(6), dp(8));
            transfersList.addView(empty);
            return;
        }
        for (final Downloads.Entry e : list) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(7), dp(2), dp(7));
            row.addView(new IconView(getContext(), IconView.DOWNLOAD, e.isDone() ? C_ACCENT : C_DIM), new LinearLayout.LayoutParams(dp(17), dp(17)));
            LinearLayout texts = new LinearLayout(getContext());
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(getContext());
            name.setText(e.name == null ? "" : e.name);
            name.setTextColor(C_TEXT);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(name);
            TextView detail = new TextView(getContext());
            String detailText = transferDetail(e);
            detail.setText(detailText);
            detail.setTextColor(C_DIM);
            detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            detail.setSingleLine(true);
            texts.addView(detail);
            TransferRow holder = new TransferRow();
            holder.id = e.id;
            holder.name = e.name;
            holder.status = e.status;
            holder.detail = detail;
            holder.detailText = detailText;
            transferRows.add(holder);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(9);
            row.addView(texts, tlp);
            if (e.isDone()) {
                TextView open = selectionButton(L.s("Abrir"), new OnClickListener() {
                    @Override public void onClick(View v) {
                        if (!DownloadsManager.open(getContext(), e) && cb != null) cb.onToast(L.s("Não foi possível abrir o arquivo."));
                    }
                });
                row.addView(open);
            }
            TextView rm = selectionButton(L.s("Remover"), new OnClickListener() {
                @Override public void onClick(View v) {
                    DownloadsManager.remove(getContext(), e.id);
                    if (cb != null) cb.onToast(L.s("Transferência removida"));
                }
            });
            row.addView(rm);
            transfersList.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    /** Linha de detalhe: tamanho/progresso/status + data. */
    private String transferDetail(Downloads.Entry e) {
        StringBuilder sb = new StringBuilder();
        if (e.isDone()) {
            sb.append(L.s("Concluído"));
            if (e.total > 0) sb.append(" · ").append(Downloads.formatSize(e.total));
        } else if (e.status == Downloads.STATUS_FAILED) {
            sb.append(L.s("Falhou"));
        } else {
            sb.append(L.s("Baixando…"));
            if (e.total > 0) sb.append(" ").append(e.percent()).append("% · ").append(Downloads.formatSize(e.done)).append(" / ").append(Downloads.formatSize(e.total));
            else if (e.done > 0) sb.append(" · ").append(Downloads.formatSize(e.done));
        }
        String d = Downloads.formatDate(e.time);
        if (!d.isEmpty()) sb.append(" · ").append(d);
        return sb.toString();
    }

    // ------------------------------------------------------------------ v2.2: senhas e login

    private void buildPasswordsPanel() {
        passwordsPanel = new LinearLayout(getContext());
        passwordsPanel.setOrientation(LinearLayout.VERTICAL);
        passwordsPanel.setBackgroundColor(C_FRAME);
        passwordsPanel.setPadding(dp(8), dp(6), dp(8), dp(8));
        passwordsPanel.setVisibility(GONE);
        passwordsList = new LinearLayout(getContext());
        passwordsList.setOrientation(LinearLayout.VERTICAL);
        passwordsPanel.addView(passwordsList, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        column.addView(passwordsPanel, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    public boolean isPasswordsOpen() { return passwordsOpen; }

    public void setPasswordsOpen(boolean open) {
        passwordsOpen = open;
        if (open) {
            setMenuOpen(false);
            setBookmarksOpen(false);
            setSwitcherOpen(false);
            setTransfersOpen(false);
            rebuildPasswordsPanel();
        }
        passwordsPanel.setVisibility(open ? VISIBLE : GONE);
    }

    public void rebuildPasswordsPanel() {
        if (passwordsPanel == null || passwordsList == null) return;
        passwordsList.removeAllViews();
        LinearLayout header = new LinearLayout(getContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(getContext());
        title.setText(L.s("Senhas salvas"));
        title.setTextColor(C_DIM);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = selectionButton("✕", new OnClickListener() {
            @Override public void onClick(View v) { setPasswordsOpen(false); }
        });
        header.addView(close);
        passwordsList.addView(header, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        List<PasswordStore.Entry> list = PasswordStore.get(getContext()).list();
        if (list.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText(L.s("Nenhuma senha salva."));
            empty.setTextColor(C_DIM);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            empty.setPadding(dp(6), dp(8), dp(6), dp(8));
            passwordsList.addView(empty);
            return;
        }
        for (final PasswordStore.Entry e : list) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(7), dp(2), dp(7));
            row.addView(new IconView(getContext(), IconView.KEY, C_ACCENT), new LinearLayout.LayoutParams(dp(17), dp(17)));
            LinearLayout texts = new LinearLayout(getContext());
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView site = new TextView(getContext());
            site.setText(e.site == null ? "" : e.site);
            site.setTextColor(C_TEXT);
            site.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            site.setSingleLine(true);
            texts.addView(site);
            TextView user = new TextView(getContext());
            String u = (e.user == null || e.user.isEmpty()) ? L.s("Senha") : e.user;
            user.setText(u + " · ••••••••");
            user.setTextColor(C_DIM);
            user.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            user.setSingleLine(true);
            user.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(user);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(9);
            row.addView(texts, tlp);
            TextView rm = selectionButton(L.s("Remover"), new OnClickListener() {
                @Override public void onClick(View v) {
                    PasswordStore.get(getContext()).remove(e.site, e.user);
                    rebuildPasswordsPanel();
                    if (cb != null) cb.onToast(L.s("Senha removida."));
                }
            });
            row.addView(rm);
            passwordsList.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    /** Mostra a barra de preencher (mode 1) ou salvar (mode 2) senha. */
    private void showAutofillBar(int mode, String site, String user, String pass) {
        if (autofillBar == null) return;
        autofillMode = mode;
        autofillSite = site == null ? "" : site;
        autofillUser = user == null ? "" : user;
        autofillPass = pass == null ? "" : pass;
        if (mode == 1) {
            autofillText.setText(L.s("Preencher senha de ") + autofillSite);
            autofillPrimary.setText(L.s("Preencher"));
        } else {
            autofillText.setText(L.s("Salvar senha?") + " " + autofillSite + (autofillUser.isEmpty() ? "" : " (" + autofillUser + ")"));
            autofillPrimary.setText(L.s("Salvar"));
        }
        autofillBar.setVisibility(VISIBLE);
        try { autofillBar.bringToFront(); } catch (Throwable ignored) {}
    }

    public void hideAutofillBar() {
        autofillMode = 0;
        autofillSite = autofillUser = autofillPass = "";
        if (autofillBar != null) autofillBar.setVisibility(GONE);
    }

    public boolean isAutofillBarVisible() { return autofillBar != null && autofillBar.getVisibility() == VISIBLE; }
    public String autofillSite() { return autofillSite; }

    private void onAutofillPrimary() {
        if (autofillMode == 1) {
            final String user = autofillUser, pass = autofillPass;
            BrowserTab t = activeTab();
            WebView web = t != null ? t.web : null;
            hideAutofillBar();
            if (web == null) return;
            try {
                web.evaluateJavascript(LoginScripts.fill(user, pass), new android.webkit.ValueCallback<String>() {
                    @Override public void onReceiveValue(String value) {
                        if (!LoginScripts.parseFillResult(value) && cb != null) cb.onToast(L.s("Nenhum formulário de senha encontrado."));
                    }
                });
            } catch (Throwable ignored) {}
        } else if (autofillMode == 2) {
            PasswordStore.get(getContext()).save(autofillSite, autofillUser, autofillPass);
            hideAutofillBar();
            if (cb != null) cb.onToast(L.s("Senha salva."));
            if (passwordsOpen) rebuildPasswordsPanel();
        }
    }

    /** Chamado pelo JavaScript (window.MC.loginSubmit) quando o usuário envia um formulário com senha. */
    private void onLoginSubmit(String site, String user, String pass) {
        if (pass == null || pass.isEmpty()) return;
        String fallback = (activeTab() != null && activeTab().url != null) ? AddressBar.host(activeTab().url) : "";
        String s = LoginScripts.siteKey(site != null && !site.isEmpty() ? site : fallback);
        if (s.isEmpty()) return;
        final PasswordStore ps = PasswordStore.get(getContext());
        final String siteKey = s, u = user == null ? "" : user, p = pass;
        Bg.io(new Runnable() {
            @Override public void run() {
                PasswordStore.Entry saved = ps.find(siteKey);
                if (saved != null && saved.pass != null && saved.pass.equals(p)) return;
                Bg.post(new Runnable() {
                    @Override public void run() { showAutofillBar(2, siteKey, u, p); }
                });
            }
        });
    }

    /** Menu "Salvar senha desta página": lê usuário/senha digitados no formulário atual. */
    private void savePasswordFromPage() {
        BrowserTab t = activeTab();
        final WebView web = t != null ? t.web : null;
        if (web == null) return;
        try {
            web.evaluateJavascript(LoginScripts.collect(), new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String value) {
                    String[] p = LoginScripts.parseCollect(value);
                    if (p == null || p.length < 3 || p[2] == null || p[2].isEmpty()) {
                        if (cb != null) cb.onToast(L.s("Nenhum formulário de senha encontrado."));
                        return;
                    }
                    showAutofillBar(2, LoginScripts.siteKey(p[0]), p[1], p[2]);
                }
            });
        } catch (Throwable ignored) {}
    }

    /** Após a página carregar: instala o gancho de envio e oferece preencher senha salva. */
    private void onPageForLogin(WebView view, String url) {
        if (view == null || url == null) return;
        if (!AddressBar.isWebUrl(url)) return;
        try { view.evaluateJavascript(LoginScripts.hook(), null); } catch (Throwable ignored) {}
        try {
            view.evaluateJavascript(LoginScripts.detect(), new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String value) {
                    String[] p = LoginScripts.parseDetect(value);
                    if (p == null || p.length < 4) return;
                    if (!"1".equals(p[1])) return;
                    if ("1".equals(p[3])) return; // senha já preenchida: não interrompe
                    final String site = p[0];
                    final WebView wv = view;
                    Bg.io(new Runnable() {
                        @Override public void run() {
                            final PasswordStore.Entry saved = PasswordStore.get(getContext()).find(site);
                            if (saved == null) return;
                            Bg.post(new Runnable() {
                                @Override public void run() {
                                    if (!wv.isAttachedToWindow()) return;
                                    BrowserTab at = activeTab();
                                    if (at == null || at.web != wv) return;
                                    showAutofillBar(1, LoginScripts.siteKey(site), saved.user, saved.pass);
                                }
                            });
                        }
                    });
                }
            });
        } catch (Throwable ignored) {}
    }

    /** Ponte JavaScript: o site chama window.MC.loginSubmit(site, usuario, senha) ao enviar o login. */
    private final class LoginBridge {
        @JavascriptInterface public void loginSubmit(final String site, final String user, final String pass) {
            handler.post(new Runnable() {
                @Override public void run() { onLoginSubmit(site, user, pass); }
            });
        }
    }

    /** v2.2: bloqueia o menu/seleção nativo do WebView (não funciona bem em janela flutuante). */
    private static final class MiniWebView extends WebView {
        MiniWebView(Context c) { super(c); }
        @Override public ActionMode startActionMode(ActionMode.Callback cb) { return null; }
        @Override public ActionMode startActionMode(ActionMode.Callback cb, int type) { return null; }
        @Override public boolean performLongClick() { return true; }
    }

    /** Menu "Selecionar texto": o próximo toque no texto seleciona o parágrafo e abre a barra Copiar. */
    public void armSelectTextMode() {
        selectingTextMode = true;
        if (cb != null) cb.onToast(L.s("Toque no texto que quer copiar."));
    }
    public boolean isSelectingTextMode() { return selectingTextMode; }

    // ------------------------------------------------------------------ abas

    public int tabCount() { return tabs.size(); }
    public int activeIndex() { return active; }
    public List<String> tabUrls() {
        List<String> out = new ArrayList<>();
        for (BrowserTab t : tabs) out.add(t.url != null ? t.url : "");
        return out;
    }
    public String activeUrl() { BrowserTab t = activeTab(); return t == null ? null : t.url; }
    public BrowserTab activeTab() { return (active >= 0 && active < tabs.size()) ? tabs.get(active) : null; }

    /** Página inicial escolhida na configuração (padrão: Google). */
    private String homeUrl() {
        try { return Settings.get(getContext()).homePage(); } catch (Throwable t) { return AddressBar.HOME; }
    }

    /** Abre uma URL vinda de fora (link, atalho, notificação). */
    public void openUrl(String url) {
        if (url == null || url.trim().isEmpty()) url = homeUrl();
        BrowserTab cur = activeTab();
        if (cur == null) { addTab(url, true); return; }
        boolean pristine = tabs.size() == 1 && !cur.canGoBack && cur.url != null
                && AddressBar.display(cur.url).equalsIgnoreCase(AddressBar.display(homeUrl()));
        if (pristine) {
            loadInTab(cur, url);
        } else {
            addTab(url, true);
        }
    }

    /** Cria uma aba. Devolve null se já estiver no limite. */
    public BrowserTab addTab(String url, boolean makeActive) {
        if (tabs.size() >= MAX_TABS) {
            cb.onToast(L.s("Máximo de ") + MAX_TABS + L.s(" abas. Feche uma para abrir outra."));
            return null;
        }
        final BrowserTab tab = new BrowserTab();
        tab.url = url;
        tab.loading = url != null && !url.isEmpty();
        WebView web;
        try {
            web = createWebView(tab);
        } catch (Throwable e) {
            cb.onToast(L.s("Não foi possível criar a página (WebView indisponível neste aparelho)."));
            return null;
        }
        tab.web = web;
        tabs.add(tab);
        rebuildTabStrip();
        if (makeActive || active < 0) selectTab(tabs.size() - 1);
        if (url != null && !url.isEmpty()) {
            try { web.loadUrl(url); } catch (Throwable ignored) {}
        }
        notifyTabsChanged();
        return tab;
    }

    public void closeTab(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        hideSelectionBar();
        if (tabs.size() == 1) {
            // fechar a última aba = fechar a janela (pede confirmação)
            cb.onCloseRequested();
            return;
        }
        BrowserTab prevActive = activeTab();
        BrowserTab t = tabs.remove(idx);
        if (t.web != null) {
            try {
                content.removeView(t.web);
                t.web.stopLoading();
                t.web.setWebViewClient(null);
                t.web.setWebChromeClient(null);
                try { t.web.removeJavascriptInterface("MC"); } catch (Throwable ignored) {}
                t.web.destroy();
            } catch (Throwable ignored) {}
        }
        int newActive;
        if (idx == active) newActive = Math.min(idx, tabs.size() - 1);
        else newActive = idx < active ? active - 1 : active;
        if (prevActive != null && prevActive != t && prevActive.web != null) content.removeView(prevActive.web);
        active = -1;
        rebuildTabStrip();
        selectTab(newActive);
        notifyTabsChanged();
    }

    public void selectTab(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        if (idx == active) return;
        hideSelectionBar();
        selectionWeb = null;
        BrowserTab old = activeTab();
        if (old != null && old.web != null) {
            content.removeView(old.web);
            // v2.3: aba escondida não precisa renderizar/rodar animações
            try { old.web.onPause(); } catch (Throwable ignored) {}
        }
        active = idx;
        BrowserTab t = tabs.get(active);
        WebView web = ensureWeb(t);
        if (web != null) {
            content.addView(web, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            web.setVisibility(VISIBLE);
            if (resumed) { try { web.onResume(); } catch (Throwable ignored) {} }
            web.requestFocus();
        }
        setMenuOpen(false);
        setBookmarksOpen(false);
        setSwitcherOpen(false);
        errorView.setVisibility(GONE);
        refreshTabViews();
        syncActiveUi(true);
        notifyTabsChanged();
    }

    /** Garante que a aba tem um WebView vivo (recria se o processo da página caiu). */
    private WebView ensureWeb(BrowserTab tab) {
        if (tab == null) return null;
        if (tab.web != null) return tab.web;
        try {
            tab.web = createWebView(tab);
        } catch (Throwable e) {
            cb.onToast(L.s("Não foi possível criar a página (WebView indisponível neste aparelho)."));
            return null;
        }
        return tab.web;
    }

    private void rebuildTabStrip() {
        tabsRow.removeAllViews();
        tabViews.clear();
        for (int i = 0; i < tabs.size(); i++) {
            TabView tv = new TabView(getContext(), tabs.get(i), i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(30), 1f);
            lp.rightMargin = dp(2);
            tabsRow.addView(tv, lp);
            tabViews.add(tv);
        }
        newTabBtn.setAlpha(tabs.size() >= MAX_TABS ? 0.35f : 1f);
        if (tabsBtn != null) tabsBtn.setBadge(Math.max(1, tabs.size()));
        if (switcherOpen) rebuildSwitcherPanel();
    }

    private void refreshTabViews() {
        for (int i = 0; i < tabViews.size(); i++) tabViews.get(i).refresh(i == active);
        if (tabsBtn != null) tabsBtn.setBadge(Math.max(1, tabs.size()));
    }

    private void notifyTabsChanged() {
        if (cb != null) cb.onTabsChanged();
    }

    // ------------------------------------------------------------------ WebView

    @SuppressLint("SetJavaScriptEnabled")
    private WebView createWebView(final BrowserTab tab) {
        MiniWebView w = new MiniWebView(getContext());
        w.setFocusable(true);
        w.setFocusableInTouchMode(true);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        // necessário para input type=file devolver content:// e file:// ao site
        try { s.setAllowContentAccess(true); s.setAllowFileAccess(true); } catch (Throwable ignored) {}
        try { s.setSaveFormData(true); } catch (Throwable ignored) {}
        // User-Agent de Chrome de verdade (sem "; wv" e sem "Version/4.0"), ajuda em logins e captchas
        try {
            String ua = s.getUserAgentString();
            if (ua != null) {
                ua = ua.replace("; wv", "").replace("Version/4.0 ", "");
                s.setUserAgentString(ua);
            }
        } catch (Throwable ignored) {}
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.setAcceptThirdPartyCookies(w, true);
        } catch (Throwable ignored) {}
        w.setBackgroundColor(C_PAGE);
        w.setVerticalScrollBarEnabled(true);
        w.setHorizontalScrollBarEnabled(false);
        w.setLongClickable(false);
        w.addJavascriptInterface(new LoginBridge(), "MC");
        w.setHapticFeedbackEnabled(true);
        w.setOnTouchListener(webSelectionTouch);

        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleNavigation(tab, request.getUrl() != null ? request.getUrl().toString() : null);
            }

            @Override @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(tab, url);
            }

            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                tab.url = url;
                tab.loading = true;
                if (tab == activeTab()) {
                    hideError();
                    updateAddressFromTab();
                    updateLoadingUi();
                    updateNavButtons();
                }
                notifyTabsChanged();
            }

            @Override public void onPageFinished(WebView view, String url) {
                tab.url = url;
                tab.loading = false;
                tab.canGoBack = view.canGoBack();
                tab.canGoForward = view.canGoForward();
                try { CookieManager.getInstance().flush(); } catch (Throwable ignored) {}
                onPageForLogin(view, url);
                if (tab == activeTab()) {
                    updateLoadingUi();
                    updateNavButtons();
                    updateAddressFromTab();
                }
                refreshTabViews();
                notifyTabsChanged();
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    tab.loading = false;
                    if (tab == activeTab()) {
                        showError(error != null ? error.getErrorCode() : 0,
                                error != null && error.getDescription() != null ? error.getDescription().toString() : "",
                                request.getUrl() != null ? request.getUrl().toString() : tab.url);
                        updateLoadingUi();
                    }
                }
            }

            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                if (tab == activeTab()) {
                    tab.loading = false;
                    showError(-11, L.s("O certificado de segurança do site não é válido."), tab.url);
                    updateLoadingUi();
                }
            }

            @Override public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (url != null) tab.url = url;
                tab.canGoBack = view.canGoBack();
                tab.canGoForward = view.canGoForward();
                if (tab == activeTab()) {
                    updateNavButtons();
                    updateAddressFromTab();
                }
                notifyTabsChanged();
            }

            @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (view != tab.web) return true;
                tab.loading = false;
                tab.web = null;
                try { content.removeView(view); } catch (Throwable ignored) {}
                try { view.destroy(); } catch (Throwable ignored) {}
                if (tab == activeTab()) {
                    showError(-20, L.s("A página parou de responder."), tab.url);
                    updateLoadingUi();
                }
                return true;
            }
        });

        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int newProgress) {
                tab.progress = newProgress;
                if (newProgress >= 100) tab.loading = false;
                if (tab == activeTab()) {
                    progressLine.setProgress(newProgress);
                    updateLoadingUi();
                }
            }

            @Override public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty()) {
                    tab.title = title.trim();
                    tab.hasTitle = true;
                    refreshTabViews();
                    if (tab == activeTab()) updateBookmarkIcon();
                }
            }

            @Override public void onReceivedIcon(WebView view, Bitmap icon) {
                tab.favicon = icon;
                refreshTabViews();
            }

            @Override public void onPermissionRequest(PermissionRequest request) {
                // câmera/microfone de sites: o serviço pede a permissão do Android e concede ou nega
                try { cb.onPermissionRequested(request); } catch (Throwable t) {
                    try { request.deny(); } catch (Throwable ignored) {}
                }
            }

            @Override public void onPermissionRequestCanceled(PermissionRequest request) {
                try { cb.onPermissionCancelled(request); } catch (Throwable ignored) {}
            }

            @Override public boolean onShowFileChooser(WebView view, android.webkit.ValueCallback<Uri[]> filePathCallback,
                                                       FileChooserParams params) {
                try {
                    boolean multiple = params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE;
                    boolean capture = params != null && params.isCaptureEnabled();
                    String[] accept = params != null ? params.getAcceptTypes() : null;
                    if (cb.onFileChooserRequested(filePathCallback, accept, multiple, capture)) return true;
                } catch (Throwable ignored) {}
                // não tratado: conclui o pedido para o site não ficar travado
                try { if (filePathCallback != null) filePathCallback.onReceiveValue(null); } catch (Throwable ignored) {}
                cb.onToast(L.s("Não foi possível abrir o seletor de arquivos."));
                return true;
            }

            @Override public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                // popups (window.open / target=_blank / alguns logins) abrem em nova aba
                try {
                    final WebView temp = new WebView(getContext());
                    WebSettings ts = temp.getSettings();
                    ts.setJavaScriptEnabled(true);
                    temp.setWebViewClient(new WebViewClient() {
                        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                            if (request != null && request.getUrl() != null) openPopup(request.getUrl().toString());
                            disposePopup(v);
                            return true;
                        }
                        @Override @SuppressWarnings("deprecation")
                        public boolean shouldOverrideUrlLoading(WebView v, String url) {
                            openPopup(url);
                            disposePopup(v);
                            return true;
                        }
                    });
                    popupWebViews.add(temp);
                    WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                    transport.setWebView(temp);
                    resultMsg.sendToTarget();
                    return true;
                } catch (Throwable t) {
                    return false;
                }
            }
        });

        w.setDownloadListener(new DownloadListener() {
            @Override public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimetype, long contentLength) {
                startDownload(url, userAgent, contentDisposition, mimetype);
            }
        });

        return w;
    }

    /** v2.3: o WebView temporário usado só para capturar o link do popup é destruído logo depois. */
    private void disposePopup(final WebView p) {
        if (p == null) return;
        handler.post(new Runnable() {
            @Override public void run() {
                try {
                    popupWebViews.remove(p);
                    p.stopLoading();
                    p.setWebViewClient(null);
                    p.setWebChromeClient(null);
                    p.destroy();
                } catch (Throwable ignored) {}
            }
        });
    }

    private void openPopup(String url) {
        if (url == null || url.isEmpty()) return;
        if (AddressBar.isWebUrl(url)) {
            if (LoginScripts.isGoogleLoginUrl(url)) { openGoogleLoginExternally(url); return; }
            addTab(url, true);
        } else cb.onExternalUrl(url);
    }
    private void openGoogleLoginExternally(String url) {
        cb.onToast(L.s("Abrindo login do Google no navegador do sistema…"));
        cb.onExternalUrl(url);
    }

    private void startDownload(String url, String userAgent, String contentDisposition, String mimetype) {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
            cb.onToast(L.s("Downloads deste tipo não são suportados no Mini Chrome."));
            return;
        }
        try {
            String name = URLUtil.guessFileName(url, contentDisposition, mimetype);
            String cookie = null;
            try { cookie = CookieManager.getInstance().getCookie(url); } catch (Throwable ignored) {}
            Downloads.Entry e = DownloadsManager.enqueue(getContext(), url, userAgent, contentDisposition, mimetype);
            if (e == null) throw new IllegalStateException("fila cheia");
            cb.onToast(L.s("Download iniciado: ") + (e.name != null ? e.name : name));
            if (transfersOpen) { updateTransfersPanel(); updateTransfersPoll(); }
        } catch (Throwable t) {
            cb.onToast(L.s("Não foi possível baixar este arquivo."));
        }
    }
    /** Decide se a URL abre no WebView ou em outro app. Devolve true se foi tratada fora. */
    private boolean handleNavigation(BrowserTab tab, String url) {
        if (url == null || url.isEmpty()) return true;
        if (AddressBar.isWebUrl(url)) {
            if (LoginScripts.isGoogleLoginUrl(url)) { openGoogleLoginExternally(url); return true; }
            tab.url = url;
            if (tab == activeTab()) updateAddressFromTab();
            return false;
        }
        cb.onExternalUrl(url);
        return true;
    }

    private void loadInTab(BrowserTab tab, String url) {
        if (tab == null) return;
        WebView web = ensureWeb(tab);
        if (web == null) return;
        tab.url = url;
        tab.hasTitle = false;
        tab.title = null;
        tab.loading = true;
        if (tab == activeTab()) {
            hideError();
            updateAddressFromTab();
            updateLoadingUi();
            if (web.getParent() == null) {
                content.addView(web, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            }
        }
        refreshTabViews();
        try { web.loadUrl(url); } catch (Throwable ignored) {}
        notifyTabsChanged();
    }

    public void loadInActiveTab(String url) {
        BrowserTab t = activeTab();
        if (t == null) { addTab(url, true); return; }
        loadInTab(t, url);
    }

    public void goBack() {
        BrowserTab t = activeTab();
        if (t != null && t.web != null && t.web.canGoBack()) { t.web.goBack(); }
    }

    public void goForward() {
        BrowserTab t = activeTab();
        if (t != null && t.web != null && t.web.canGoForward()) { t.web.goForward(); }
    }

    public void reload() {
        BrowserTab t = activeTab();
        if (t == null) return;
        hideError();
        if (t.url == null || t.url.isEmpty()) { loadInTab(t, homeUrl()); return; }
        WebView web = ensureWeb(t);
        if (web == null) return;
        if (web.getParent() == null) content.addView(web, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        t.loading = true;
        updateLoadingUi();
        try { web.reload(); } catch (Throwable ignored) {}
    }

    private void retryActive() {
        BrowserTab t = activeTab();
        if (t == null) return;
        hideError();
        if (t.url != null && !t.url.isEmpty()) loadInTab(t, t.url);
        else loadInTab(t, homeUrl());
    }

    public void goHome() {
        BrowserTab t = activeTab();
        if (t == null) { addTab(homeUrl(), true); return; }
        loadInTab(t, homeUrl());
    }

    // ------------------------------------------------------------------ barra de endereço

    /** Foca o campo de endereço e abre o teclado (corrige o "não consigo digitar"). */
    public void focusAddress() {
        address.requestFocus();
        address.setSelection(address.getText().length());
        showKeyboard(address);
        if (cb != null) cb.onAddressFocused();
    }

    public boolean addressHasFocus() { return address != null && address.isFocused(); }
    public String addressText() { return address == null ? "" : address.getText().toString(); }
    public EditText addressField() { return address; }

    private void showKeyboard(final View target) {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable ignored) {}
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null && target.hasFocus()) imm.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT);
                } catch (Throwable ignored) {}
            }
        }, 80);
    }

    private void navigateFromAddress() {
        String raw = address.getText().toString();
        String url = AddressBar.toUrl(raw);
        hideSuggestions();
        hideKeyboard();
        address.clearFocus();
        if (url == null) { updateAddressFromTab(); return; }
        if (!Suggestions.looksLikeAddress(raw.trim())) {
            try { Settings.get(getContext()).addSearchHistory(raw.trim()); } catch (Throwable ignored) {}
        }
        BrowserTab t = activeTab();
        if (t == null) { addTab(url, true); return; }
        loadInTab(t, url);
        if (t.web != null) t.web.requestFocus();
    }

    private void updateAddressFromTab() {
        BrowserTab t = activeTab();
        if (address == null || t == null) return;
        if (address.hasFocus()) { updateLockIcon(t.url); updateBookmarkIcon(); return; }
        String text = t.url != null ? AddressBar.display(t.url) : "";
        address.setText(text);
        updateLockIcon(t.url);
        updateBookmarkIcon();
    }

    private void updateLockIcon(String url) {
        if (lockIcon == null) return;
        boolean https = url != null && url.toLowerCase().startsWith("https://");
        boolean http = url != null && url.toLowerCase().startsWith("http://");
        if (https) lockIcon.setKind(IconView.LOCK);
        else if (http) lockIcon.setKind(IconView.GLOBE);
        else lockIcon.setKind(IconView.SEARCH);
    }

    private void updateBookmarkIcon() {
        if (starBtn == null) return;
        BrowserTab t = activeTab();
        boolean marked = t != null && t.url != null && Settings.get(getContext()).isBookmarked(t.url);
        starBtn.setKind(marked ? IconView.STAR_FILLED : IconView.STAR);
        starBtn.setIconColor(marked ? C_ACCENT : C_DIM);
        starBtn.setContentDescription(L.s(marked ? "Remover dos favoritos" : "Adicionar aos favoritos"));
    }

    private void toggleBookmark() {
        BrowserTab t = activeTab();
        if (t == null || t.url == null || t.url.isEmpty() || !AddressBar.isWebUrl(t.url)) return;
        String title = t.hasTitle && t.title != null ? t.title : AddressBar.host(t.url);
        Settings.get(getContext()).toggleBookmark(title, t.url);
        updateBookmarkIcon();
        if (bookmarksOpen) rebuildBookmarksPanel();
    }

    private void updateLoadingUi() {
        BrowserTab t = activeTab();
        loading = t != null && t.loading;
        if (t == null) {
            progressLine.setProgress(0);
            return;
        }
        progressLine.setProgress(loading ? Math.max(4, t.progress) : 0);
    }

    private void updateNavButtons() {
        BrowserTab t = activeTab();
        boolean back = t != null && t.web != null && t.web.canGoBack();
        backBtn.setDimmed(!back);
    }

    /** Atualiza barra de endereço, botões e título a partir da aba ativa. */
    private void syncActiveUi(boolean forceAddress) {
        BrowserTab t = activeTab();
        if (t == null) {
            address.setText("");
            updateLoadingUi();
            updateNavButtons();
            updateBookmarkIcon();
            return;
        }
        if (forceAddress) updateAddressFromTab();
        updateLoadingUi();
        updateNavButtons();
    }

    // ------------------------------------------------------------------ voz

    private void startVoiceSearch() {
        Context c = getContext();
        try {
            if (Build.VERSION.SDK_INT >= 23 && c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                if (cb != null) {
                    // o serviço pede a permissão do microfone e, se concedida, chama startVoiceSearchNow()
                    cb.onVoicePermissionRequested();
                    return;
                }
                cb.onToast(L.s("Permita o microfone para usar a pesquisa por voz."));
                return;
            }
            startVoiceSearchNow();
        } catch (Throwable t) {
            cb.onToast(L.s("Não foi possível iniciar a pesquisa por voz."));
        }
    }

    /** Inicia o reconhecimento de voz (chamado depois que a permissão de microfone está concedida). */
    public void startVoiceSearchNow() {
        Context c = getContext();
        try {
            if (!SpeechRecognizer.isRecognitionAvailable(c)) {
                cb.onToast(L.s("O microfone não está disponível neste aparelho."));
                return;
            }
            if (recognizer != null) {
                try { recognizer.destroy(); } catch (Throwable ignored) {}
                recognizer = null;
            }
            recognizer = SpeechRecognizer.createSpeechRecognizer(c);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(android.os.Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onError(int error) {
                    cb.onToast(L.s("Não foi possível iniciar a pesquisa por voz."));
                }
                @Override public void onResults(android.os.Bundle results) {
                    if (results == null) return;
                    ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (list != null && !list.isEmpty()) searchFor(list.get(0));
                }
                @Override public void onPartialResults(android.os.Bundle partialResults) {}
                @Override public void onEvent(int eventType, android.os.Bundle params) {}
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, L.s("Pesquisar por voz"));
            recognizer.startListening(i);
        } catch (Throwable t) {
            cb.onToast(L.s("Não foi possível iniciar a pesquisa por voz."));
        }
    }

    private void searchFor(String query) {
        if (query == null || query.trim().isEmpty()) return;
        String q = query.trim();
        String url;
        try {
            url = AddressBar.SEARCH + URLEncoder.encode(q, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            url = AddressBar.SEARCH + q.replace(" ", "%20");
        }
        loadInActiveTab(url);
    }

    // ------------------------------------------------------------------ erro

    private void showError(int code, String description, String url) {
        String msg;
        switch (code) {
            case -2: msg = L.s("O site não foi encontrado. Confira o endereço e a conexão com a internet."); break;
            case -6: msg = L.s("Não foi possível conectar ao site. Confira sua conexão com a internet."); break;
            case -8: msg = L.s("O site demorou demais para responder."); break;
            case -11: msg = L.s("Não foi possível abrir uma conexão segura com este site."); break;
            case -13: msg = L.s("O site não respondeu."); break;
            case -15: msg = L.s("A conexão foi interrompida."); break;
            case -20: msg = L.s("A página parou de responder."); break;
            default: msg = L.s("Erro ") + code + (description == null || description.isEmpty() ? "" : ": " + description);
        }
        errorDetail.setText(msg + (url != null && !url.isEmpty() ? "\n\n" + AddressBar.display(url) : ""));
        errorView.setVisibility(VISIBLE);
    }

    private void hideError() {
        if (errorView != null) errorView.setVisibility(GONE);
    }

    // ------------------------------------------------------------------ menu e painéis

    private void toggleMenu() { setMenuOpen(!menuOpen); }

    public boolean isMenuOpen() { return menuOpen; }
    public boolean isBookmarksOpen() { return bookmarksOpen; }
    public boolean isSwitcherOpen() { return switcherOpen; }

    private void setMenuOpen(boolean open) {
        menuOpen = open;
        menuPanel.setVisibility(open ? VISIBLE : GONE);
        menuBtn.setKind(open ? IconView.CLOSE : IconView.MENU);
        if (open) {
            setBookmarksOpen(false);
            setSwitcherOpen(false);
            setTransfersOpen(false);
            setPasswordsOpen(false);
        }
    }

    private void setBookmarksOpen(boolean open) {
        bookmarksOpen = open;
        if (open) {
            setMenuOpen(false);
            setSwitcherOpen(false);
            setTransfersOpen(false);
            setPasswordsOpen(false);
            rebuildBookmarksPanel();
        }
        bookmarksPanel.setVisibility(open ? VISIBLE : GONE);
    }

    private void setSwitcherOpen(boolean open) {
        switcherOpen = open;
        if (open) {
            setMenuOpen(false);
            setBookmarksOpen(false);
            setTransfersOpen(false);
            setPasswordsOpen(false);
            rebuildSwitcherPanel();
        }
        switcherPanel.setVisibility(open ? VISIBLE : GONE);
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(address.getWindowToken(), 0);
        } catch (Throwable ignored) {}
    }

    /** Fecha teclado (usado pelo serviço ao minimizar/fechar). */
    public void hideKeyboardNow() { hideKeyboard(); }

    // ------------------------------------------------------------------ controle (sem UI dedicada)

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event == null) return super.dispatchKeyEvent(event);
        int code = event.getKeyCode();
        int action = event.getAction();
        // botões de controle: o serviço trata (deduplicando com a acessibilidade) ou a janela trata aqui mesmo
        if (isGamepadKey(code) && cb != null) {
            try { if (cb.onGamepadKey(code, action, event.getEventTime())) return true; } catch (Throwable ignored) {}
        }
        if (code == KeyEvent.KEYCODE_BUTTON_START) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                cb.onMinimize();
            }
            return true;
        }
        if (action == KeyEvent.ACTION_DOWN) {
            if (handleGamepadKey(code)) return true;
            if (code == KeyEvent.KEYCODE_BACK) return handleBack();
        } else if (action == KeyEvent.ACTION_UP) {
            if (isGamepadKey(code) || code == KeyEvent.KEYCODE_BACK) return true;
        }
        return super.dispatchKeyEvent(event);
    }

    /** true para botões que podem vir do controle (o serviço também os recebe pela acessibilidade). */
    public static boolean isGamepadKey(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_BUTTON_SELECT:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BUTTON_X:
            case KeyEvent.KEYCODE_BUTTON_Y:
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_PAGE_DOWN:
                return true;
            default:
                return false;
        }
    }

    /**
     * Executa a ação de um botão do controle (START, A/B/X/Y, D-pad, SELECT, L1/R1).
     * Público para o serviço chamar quando o evento chega pela acessibilidade.
     */
    public boolean handleGamepadKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_START:
                if (cb != null) cb.onMinimize();
                return true;
            case KeyEvent.KEYCODE_BUTTON_A:
                clickAtCursor();
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
                return handleBack();
            case KeyEvent.KEYCODE_BUTTON_X:
                toggleMenu();
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y:
                addTab(homeUrl(), true);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_BUTTON_L1:
                pageBy(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_PAGE_DOWN:
            case KeyEvent.KEYCODE_BUTTON_R1:
                pageBy(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (address != null && address.hasFocus()) return false;
                goBack();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (address != null && address.hasFocus()) return false;
                goForward();
                return true;
            case KeyEvent.KEYCODE_BUTTON_SELECT:
                focusAddress();
                return true;
            case KeyEvent.KEYCODE_BACK:
                return handleBack();
            default:
                return false;
        }
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event != null && event.getAction() == MotionEvent.ACTION_MOVE
                && (event.getSource() & InputDevice.SOURCE_CLASS_JOYSTICK) != 0) {
            float ax = event.getAxisValue(MotionEvent.AXIS_RX);
            float ay = event.getAxisValue(MotionEvent.AXIS_RY);
            if (Math.abs(ax) < 0.01f && Math.abs(ay) < 0.01f) {
                ax = event.getAxisValue(MotionEvent.AXIS_X);
                ay = event.getAxisValue(MotionEvent.AXIS_Y);
            }
            if (Math.abs(ax) < 0.01f && Math.abs(ay) < 0.01f) {
                ax = event.getAxisValue(MotionEvent.AXIS_HAT_X);
                ay = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            }
            if (Math.abs(ax) < 0.01f && Math.abs(ay) < 0.01f) {
                ax = event.getAxisValue(MotionEvent.AXIS_Z);
                ay = event.getAxisValue(MotionEvent.AXIS_RZ);
            }
            if (Math.abs(ax) > 0.15f || Math.abs(ay) > 0.15f) {
                long now = event.getEventTime();
                if (cb != null && now - lastMotionDiag > 400) {
                    lastMotionDiag = now;
                    try { cb.onGamepadMotion(ax, ay); } catch (Throwable ignored) {}
                }
                long dt = lastJoyTime <= 0 ? 16 : Math.max(4, Math.min(60, now - lastJoyTime));
                lastJoyTime = now;
                float speed = dp(520) * dt / 1000f;
                moveCursor(cursorX + ax * speed, cursorY + ay * speed);
                return true;
            }
            lastJoyTime = 0;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private void pageBy(int dir) {
        BrowserTab t = activeTab();
        if (t == null || t.web == null) return;
        try {
            if (dir < 0) t.web.pageUp(false);
            else t.web.pageDown(false);
        } catch (Throwable ignored) {}
    }

    private void moveCursor(float x, float y) {
        int cw = dp(CURSOR_SIZE_DP), ch = dp(CURSOR_SIZE_DP);
        int maxX = Math.max(0, getWidth() - cw);
        int maxY = Math.max(0, getHeight() - ch);
        if (getWidth() == 0 || getHeight() == 0) { maxX = Math.max(0, dp(300)); maxY = Math.max(0, dp(500)); }
        cursorX = Math.max(0, Math.min(maxX, x));
        cursorY = Math.max(0, Math.min(maxY, y));
        if (cursor != null) {
            cursor.setX(cursorX);
            cursor.setY(cursorY);
            cursor.setVisibility(VISIBLE);
        }
        cursorVisible = true;
        handler.removeCallbacks(hideCursorRunnable);
        handler.postDelayed(hideCursorRunnable, CURSOR_HIDE_MS);
    }

    /** Botão A: clique sintético no ponto onde o cursor está (ou mostra o cursor no centro). */
    private void clickAtCursor() {
        if (!cursorVisible) {
            int cx = getWidth() > 0 ? getWidth() / 2 : dp(200);
            int cy = getHeight() > 0 ? getHeight() / 2 : dp(300);
            moveCursor(cx, cy);
            return;
        }
        float px = cursorX + dp(MouseCursorView.HOTSPOT_DP);
        float py = cursorY + dp(MouseCursorView.HOTSPOT_DP);
        long now = SystemClock.uptimeMillis();
        try {
            MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0);
            dispatchTouchEvent(down);
            down.recycle();
            MotionEvent up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, px, py, 0);
            dispatchTouchEvent(up);
            up.recycle();
        } catch (Throwable ignored) {}
        handler.removeCallbacks(hideCursorRunnable);
        handler.postDelayed(hideCursorRunnable, CURSOR_HIDE_MS);
    }

    public boolean isCursorVisible() { return cursorVisible; }
    public float cursorX() { return cursorX; }
    public float cursorY() { return cursorY; }
    public WebSettings activeSettings() {
        BrowserTab t = activeTab();
        return t != null && t.web != null ? t.web.getSettings() : null;
    }

    // ------------------------------------------------------------------ ciclo de vida

    public void pause() {
        resumed = false;
        hideKeyboard();
        for (BrowserTab t : tabs) {
            if (t.web != null) {
                try { t.web.onPause(); t.web.pauseTimers(); } catch (Throwable ignored) {}
            }
        }
    }

    public void resume() {
        resumed = true;
        for (BrowserTab t : tabs) {
            if (t.web != null) {
                try { t.web.resumeTimers(); t.web.onResume(); } catch (Throwable ignored) {}
            }
        }
        syncActiveUi(true);
    }

    /** Destrói todos os WebViews (ao fechar a janela ou desligar o serviço). */
    public void destroy() {
        handler.removeCallbacksAndMessages(null);
        try { DownloadsManager.removeListener(downloadsChanged); } catch (Throwable ignored) {}
        hideKeyboard();
        try { if (recognizer != null) { recognizer.destroy(); recognizer = null; } } catch (Throwable ignored) {}
        try { CookieManager.getInstance().flush(); } catch (Throwable ignored) {}
        for (BrowserTab t : tabs) {
            if (t.web != null) {
                try {
                    content.removeView(t.web);
                    t.web.stopLoading();
                    t.web.setWebViewClient(null);
                    t.web.setWebChromeClient(null);
                    try { t.web.removeJavascriptInterface("MC"); } catch (Throwable ignored) {}
                    t.web.destroy();
                } catch (Throwable ignored) {}
            }
        }
        for (WebView p : popupWebViews) {
            try {
                p.stopLoading();
                p.setWebViewClient(null);
                p.setWebChromeClient(null);
                p.destroy();
            } catch (Throwable ignored) {}
        }
        popupWebViews.clear();
        tabs.clear();
        tabViews.clear();
        tabsRow.removeAllViews();
        active = -1;
    }

    // ------------------------------------------------------------------ seleção e cópia de texto

    /** Observa o toque no WebView sem consumi-lo; após um toque longo entra em modo seleção (JS) e consome o arrasto. */
    private final OnTouchListener webSelectionTouch = new OnTouchListener() {
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (!(v instanceof WebView) || e == null) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (cb != null) cb.onWindowTouched();
                    if (selTouchSlop <= 0) selTouchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                    selectionWeb = (WebView) v;
                    selDownX = e.getX();
                    selDownY = e.getY();
                    selLongPressFired = false;
                    handler.removeCallbacks(selLongPressRunnable);
                    handler.postDelayed(selLongPressRunnable, ViewConfiguration.getLongPressTimeout());
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (!selLongPressFired) {
                        if (Math.hypot(e.getX() - selDownX, e.getY() - selDownY) > Math.max(dp(8), selTouchSlop)) {
                            handler.removeCallbacks(selLongPressRunnable);
                        }
                        return false;
                    }
                    long now = SystemClock.uptimeMillis();
                    if (now - selLastExtend > 70) {
                        selLastExtend = now;
                        float d = getResources().getDisplayMetrics().density;
                        evalSelection(selectionWeb, SelectionScripts.extendSelectionTo(e.getX() / d, e.getY() / d));
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(selLongPressRunnable);
                    if (selLongPressFired) {
                        selLongPressFired = false;
                        float d = getResources().getDisplayMetrics().density;
                        evalSelection(selectionWeb, SelectionScripts.extendSelectionTo(e.getX() / d, e.getY() / d));
                        return true;
                    }
                    if (selectingTextMode) {
                        selectingTextMode = false;
                        float d2 = getResources().getDisplayMetrics().density;
                        selectionBarForAddress = false;
                        selectionText = null;
                        selWantToast = true;
                        evalSelection(selectionWeb, SelectionScripts.selectParagraphAt(e.getX() / d2, e.getY() / d2));
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacks(selLongPressRunnable);
                    if (selLongPressFired) {
                        selLongPressFired = false;
                        return true;
                    }
                    return false;
            }
            return false;
        }
    };

    private void fireSelectionLongPress() {
        WebView web = selectionWeb;
        if (web == null) return;
        selLongPressFired = true;
        try { web.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); } catch (Throwable ignored) {}
        // cancela o gesto nativo do WebView para ele não abrir o menu de contexto dele
        try {
            long now = SystemClock.uptimeMillis();
            MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, selDownX, selDownY, 0);
            web.onTouchEvent(cancel);
            cancel.recycle();
        } catch (Throwable ignored) {}
        float d = getResources().getDisplayMetrics().density;
        selectionBarForAddress = false;
        selectionText = null;
        selWantToast = false;
        evalSelection(web, SelectionScripts.selectWordAt(selDownX / d, selDownY / d));
    }

    private void evalSelection(WebView web, String js) {
        if (web == null || js == null) return;
        try {
            web.evaluateJavascript(js, new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String value) { handleJsSelectionResult(value); }
            });
        } catch (Throwable ignored) {}
    }

    /**
     * Resultado (texto em JSON) de um script de seleção: guarda o texto e mostra a barra
     * Copiar / Selecionar tudo. Sem texto, esconde a barra.
     */
    public void handleJsSelectionResult(String json) {
        String text = SelectionScripts.parseJsonString(json);
        if (text == null) {
            if (selWantToast && cb != null) cb.onToast(L.s("Nenhum texto encontrado aqui."));
            selWantToast = false;
            if (isSelectionBarVisible()) hideSelectionBar();
            return;
        }
        selectionText = text;
        selectionBarForAddress = false;
        showSelectionBar(false);
    }

    private void copySelection() {
        if (selectionBarForAddress) {
            String text = address != null ? address.getText().toString() : "";
            copyToClipboard(text, true);
            hideSelectionBar();
            return;
        }
        if (selectionText != null && !selectionText.isEmpty()) {
            copyToClipboard(selectionText, false);
            return;
        }
        WebView web = selectionWeb;
        if (web == null) { hideSelectionBar(); return; }
        try {
            web.evaluateJavascript(SelectionScripts.readSelection(), new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String value) {
                    String text = SelectionScripts.parseJsonString(value);
                    if (text == null) { if (cb != null) cb.onToast(L.s("Nada selecionado para copiar.")); hideSelectionBar(); }
                    else copyToClipboard(text, false);
                }
            });
        } catch (Throwable ignored) { hideSelectionBar(); }
    }

    private void copyToClipboard(String text, boolean addressMode) {
        if (text == null || text.isEmpty()) {
            if (cb != null) cb.onToast(L.s("Nada selecionado para copiar."));
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("text", text));
            if (cb != null) cb.onToast(L.s("Copiado"));
        } catch (Throwable t) {
            if (cb != null) cb.onToast(L.s("Não foi possível copiar."));
        }
        if (!addressMode && selectionWeb != null) {
            try { selectionWeb.evaluateJavascript(SelectionScripts.clearSelection(), null); } catch (Throwable ignored) {}
        }
        hideSelectionBar();
    }

    private void selectAllText() {
        if (selectionBarForAddress) {
            if (address != null) {
                try { address.requestFocus(); address.selectAll(); } catch (Throwable ignored) {}
            }
            return;
        }
        WebView web = selectionWeb;
        if (web == null) {
            BrowserTab t = activeTab();
            web = t != null ? t.web : null;
        }
        if (web == null) return;
        selectionWeb = web;
        selectionBarForAddress = false;
        selectionText = null;
        evalSelection(web, SelectionScripts.selectAll());
    }

    private void pasteIntoAddress() {
        if (!selectionBarForAddress || address == null) return;
        try {
            ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) {
                if (cb != null) cb.onToast(L.s("A área de transferência está vazia."));
                return;
            }
            CharSequence paste = cm.getPrimaryClip().getItemAt(0).coerceToText(getContext());
            if (paste == null) return;
            android.text.Editable ed = address.getText();
            int start = address.getSelectionStart(), end = address.getSelectionEnd();
            if (start < 0 || end < 0 || start > ed.length() || end > ed.length()) {
                address.setText(paste);
                address.setSelection(address.getText().length());
            } else {
                ed.replace(Math.min(start, end), Math.max(start, end), paste);
            }
            hideSelectionBar();
        } catch (Throwable t) {
            if (cb != null) cb.onToast(L.s("Não foi possível colar."));
        }
    }

    private void showSelectionBar(boolean forAddress) {
        if (selectionBar == null) return;
        selectionBarForAddress = forAddress;
        if (selPasteBtn != null) selPasteBtn.setVisibility(forAddress ? VISIBLE : GONE);
        selectionBar.setVisibility(VISIBLE);
        try { selectionBar.bringToFront(); } catch (Throwable ignored) {}
    }

    /** Mostra a barra Copiar / Colar / Selecionar tudo do campo de endereço. */
    public void showAddressSelectionBar() {
        try { if (address != null) address.requestFocus(); } catch (Throwable ignored) {}
        showSelectionBar(true);
    }

    /** Esconde a barra de seleção e limpa a seleção da página. */
    public void hideSelectionBar() {
        handler.removeCallbacks(selLongPressRunnable);
        selLongPressFired = false;
        boolean wasForAddress = selectionBarForAddress;
        selectionBarForAddress = false;
        if (selectionBar != null && selectionBar.getVisibility() == VISIBLE) selectionBar.setVisibility(GONE);
        selectionText = null;
        if (!wasForAddress && selectionWeb != null) {
            try { selectionWeb.evaluateJavascript(SelectionScripts.clearSelection(), null); } catch (Throwable ignored) {}
        }
    }

    public boolean isSelectionBarVisible() {
        return selectionBar != null && selectionBar.getVisibility() == VISIBLE;
    }

    /** Texto selecionado atualmente (guardado do último resultado de JS), ou null. */
    public String selectedText() { return selectionText; }

    /** Trata o botão Voltar do Android: volta na página; se não der, minimiza a janela. */
    public boolean handleBack() {
        if (isSelectionBarVisible()) { hideSelectionBar(); return true; }
        if (suggestOpen) { hideSuggestions(); return true; }
        if (transfersOpen) { setTransfersOpen(false); return true; }
        if (passwordsOpen) { setPasswordsOpen(false); return true; }
        if (menuOpen) { setMenuOpen(false); return true; }
        if (bookmarksOpen) { setBookmarksOpen(false); return true; }
        if (switcherOpen) { setSwitcherOpen(false); return true; }
        BrowserTab t = activeTab();
        if (t != null && t.web != null && t.web.canGoBack()) { t.web.goBack(); return true; }
        cb.onMinimize();
        return true;
    }

    // ------------------------------------------------------------------ toque: arrastar / redimensionar

    private final class DragTouch implements OnTouchListener {
        float downX, downY, lastX, lastY;
        int accX, accY;
        long downTime, lastApply, lastTapTime;
        boolean moved;

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (cb != null) cb.onWindowTouched();
                    downX = lastX = e.getRawX();
                    downY = lastY = e.getRawY();
                    accX = accY = 0;
                    moved = false;
                    downTime = SystemClock.uptimeMillis();
                    lastApply = 0;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float rx = e.getRawX(), ry = e.getRawY();
                    if (!moved && Math.hypot(rx - downX, ry - downY) > dp(7)) moved = true;
                    if (moved) {
                        accX += Math.round(rx - lastX);
                        accY += Math.round(ry - lastY);
                        lastX = rx; lastY = ry;
                        long now = SystemClock.uptimeMillis();
                        if (now - lastApply >= 16 && (accX != 0 || accY != 0)) {
                            cb.onDrag(accX, accY);
                            accX = accY = 0;
                            lastApply = now;
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP: {
                    long now = SystemClock.uptimeMillis();
                    if (moved) {
                        if (accX != 0 || accY != 0) cb.onDrag(accX, accY);
                        accX = accY = 0;
                        cb.onDragEnd();
                    } else if (now - downTime < 400) {
                        if (now - lastTapTime < 320) {
                            lastTapTime = 0;
                            cb.onMaximizeToggle();
                        } else {
                            lastTapTime = now;
                        }
                    }
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    if (moved && (accX != 0 || accY != 0)) cb.onDrag(accX, accY);
                    accX = accY = 0;
                    if (moved) cb.onDragEnd();
                    return true;
            }
            return false;
        }
    }

    private final class ResizeTouch implements OnTouchListener {
        final int edge;
        final ResizeGrip gripView;
        float lastX, lastY;
        int accX, accY;
        long lastApply;
        boolean moved;

        ResizeTouch(int edge, ResizeGrip gripView) {
            this.edge = edge;
            this.gripView = gripView;
        }

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = e.getRawX(); lastY = e.getRawY();
                    accX = accY = 0; moved = false; lastApply = 0;
                    if (gripView != null) gripView.setPressedVisual(true);
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float rx = e.getRawX(), ry = e.getRawY();
                    int dx = Math.round(rx - lastX), dy = Math.round(ry - lastY);
                    lastX = rx; lastY = ry;
                    if (dx != 0 || dy != 0) moved = true;
                    accX += dx; accY += dy;
                    long now = SystemClock.uptimeMillis();
                    if (now - lastApply >= 16 && (accX != 0 || accY != 0)) {
                        cb.onResizeEdge(edge, accX, accY);
                        accX = accY = 0;
                        lastApply = now;
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (gripView != null) gripView.setPressedVisual(false);
                    if (accX != 0 || accY != 0) cb.onResizeEdge(edge, accX, accY);
                    accX = accY = 0;
                    if (moved) cb.onResizeEnd();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (gripView != null) gripView.setPressedVisual(false);
                    if (accX != 0 || accY != 0) cb.onResizeEdge(edge, accX, accY);
                    accX = accY = 0;
                    if (moved) cb.onResizeEnd();
                    return true;
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ views auxiliares

    private final class TabView extends LinearLayout {
        final BrowserTab tab;
        final FaviconView favicon;
        final TextView title;
        final IconView close;
        int index;

        TabView(Context c, BrowserTab tab, int index) {
            super(c);
            this.tab = tab;
            this.index = index;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(7), 0, dp(2), 0);
            setClickable(true);
            setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { selectTab(TabView.this.index); }
            });
            favicon = new FaviconView(c);
            addView(favicon, new LinearLayout.LayoutParams(dp(14), dp(14)));
            title = new TextView(c);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setIncludeFontPadding(false);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = dp(6);
            addView(title, tlp);
            close = new IconView(c, IconView.CLOSE, C_DIM);
            close.setClickable(true);
            close.setPadding(dp(4), dp(4), dp(4), dp(4));
            close.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { closeTab(TabView.this.index); }
            });
            addView(close, new LinearLayout.LayoutParams(dp(22), dp(22)));
            refresh(index == active);
        }

        void refresh(boolean selected) {
            String label = tab.hasTitle && tab.title != null && !tab.title.isEmpty()
                    ? tab.title : AddressBar.host(tab.url);
            title.setText(L.s(label));
            title.setTextColor(selected ? 0xFFFFFFFF : 0xFFBDC1C6);
            title.setTypeface(selected ? android.graphics.Typeface.DEFAULT_BOLD : android.graphics.Typeface.DEFAULT);
            favicon.setBitmap(tab.favicon);
            if (selected) setBackground(roundTop(9, C_TOOLBAR));
            else setBackground(pressBg(9, Color.TRANSPARENT, 0x22FFFFFF));
        }
    }

    /** Favicon da aba: imagem do site ou, se não houver, um globo desenhado. */
    private final class FaviconView extends View {
        private Bitmap bitmap;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        FaviconView(Context c) { super(c); }

        void setBitmap(Bitmap b) {
            bitmap = b;
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            if (bitmap != null && !bitmap.isRecycled()) {
                float side = Math.min(w, h);
                cv.drawBitmap(bitmap, null, new android.graphics.RectF(0, 0, side, side), paint);
            } else {
                IconView.drawIcon(cv, IconView.GLOBE, w / 2f, h / 2f, Math.min(w, h) * 0.95f, C_DIM, 255, stroke, fill);
            }
        }
    }

    /** Linha fina de progresso de carregamento (0 a 100). */
    private static final class ProgressLine extends View {
        private int progress;
        private final Paint paint = new Paint();

        ProgressLine(Context c) {
            super(c);
            paint.setColor(C_ACCENT);
        }

        void setProgress(int p) {
            p = Math.max(0, Math.min(100, p));
            if (progress != p) { progress = p; invalidate(); }
        }

        @Override protected void onDraw(Canvas cv) {
            if (progress <= 0) return;
            cv.drawRect(0, 0, getWidth() * progress / 100f, getHeight(), paint);
        }
    }

    /** Alça de redimensionar: três linhas diagonais no canto. */
    private final class ResizeGrip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean pressed;

        ResizeGrip(Context c) {
            super(c);
            paint.setColor(C_DIM);
            paint.setStrokeWidth(dp(1.4f));
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        void setPressedVisual(boolean p) {
            if (pressed != p) { pressed = p; invalidate(); }
        }

        @Override protected void onDraw(Canvas cv) {
            paint.setColor(pressed ? C_ACCENT : C_DIM);
            paint.setAlpha(pressed ? 255 : 200);
            float w = getWidth(), h = getHeight();
            for (int i = 0; i < 3; i++) {
                float o = dp(3) + i * dp(5.5f);
                cv.drawLine(w - o, h - dp(2.5f), w - dp(2.5f), h - o, paint);
            }
        }
    }
}
