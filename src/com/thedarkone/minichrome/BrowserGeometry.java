package com.thedarkone.minichrome;

/**
 * Lógica pura (sem Android) da janela flutuante do navegador: posição, tamanho,
 * arrastar, redimensionar, maximizar/restaurar e minimizar. Testada na JVM.
 */
public final class BrowserGeometry {
    public static final int MIN_W_DP = 240;
    public static final int MIN_H_DP = 280;
    /** Bordas para redimensionar (podem ser combinadas com |, ex.: canto = RIGHT | BOTTOM). */
    public static final int EDGE_LEFT = 1;
    public static final int EDGE_TOP = 2;
    public static final int EDGE_RIGHT = 4;
    public static final int EDGE_BOTTOM = 8;

    /** Retângulo em pixels da tela (origem no canto superior esquerdo). */
    public static final class Rect {
        public final int x, y, w, h;
        public Rect(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }
    }

    private int screenW = 1080, screenH = 1920;
    private int insetTop = 0, insetBottom = 0;
    private int minW = 480, minH = 560;

    private int x = 0, y = 0, w = 480, h = 560;
    private boolean maximized = false;
    private boolean minimized = false;
    private boolean placed = false;

    public void setScreen(int screenW, int screenH, int insetTop, int insetBottom) {
        this.screenW = Math.max(1, screenW);
        this.screenH = Math.max(1, screenH);
        this.insetTop = Math.max(0, insetTop);
        this.insetBottom = Math.max(0, insetBottom);
        if (placed) clamp();
    }

    /**
     * v2.2 (rotação): reajusta a janela para uma nova tela mantendo a posição relativa e a
     * proporção do tamanho, e garante que ela caiba inteira na área útil (nunca fica fora da tela
     * quando o aparelho gira para paisagem, ex.: ao entrar num jogo do Roblox).
     */
    public void refit(int newScreenW, int newScreenH, int newInsetTop, int newInsetBottom) {
        int nw = Math.max(1, newScreenW), nh = Math.max(1, newScreenH);
        if (placed && !maximized) {
            float rx = x / (float) Math.max(1, screenW);
            float ry = y / (float) Math.max(1, screenH);
            float rw = w / (float) Math.max(1, screenW);
            float rh = h / (float) Math.max(1, screenH);
            x = Math.round(nw * rx);
            y = Math.round(nh * ry);
            w = Math.round(nw * rw);
            h = Math.round(nh * rh);
        }
        setScreen(nw, nh, newInsetTop, newInsetBottom);
        if (placed) clamp();
    }

    public void setMinSize(int minW, int minH) {
        this.minW = Math.max(1, minW);
        this.minH = Math.max(1, minH);
    }

    public int screenW() { return screenW; }
    public int screenH() { return screenH; }
    public int insetTop() { return insetTop; }
    public int insetBottom() { return insetBottom; }
    public int x() { return x; }
    public int y() { return y; }
    public int w() { return w; }
    public int h() { return h; }
    public boolean maximized() { return maximized; }
    public boolean minimized() { return minimized; }
    public boolean placed() { return placed; }

    /** Área útil da tela (entre a barra de status e a barra de navegação). */
    public int workTop() { return insetTop; }
    public int workBottom() { return Math.max(insetTop + 1, screenH - insetBottom); }
    public int workHeight() { return workBottom() - workTop(); }

    /** Tamanho e posição padrão: quase toda a largura, ~2/3 da altura, perto do topo. */
    public void placeDefault() {
        w = Math.max(minW, screenW - Math.round(screenW * 0.04f));
        int wh = workHeight();
        h = Math.max(minH, Math.round(wh * 0.68f));
        x = Math.round((screenW - w) / 2f);
        y = workTop() + Math.round(wh * 0.06f);
        placed = true;
        clamp();
    }

    /** Restaura uma geometria salva (se fizer sentido para a tela atual). */
    public boolean restore(int sx, int sy, int sw, int sh, boolean max) {
        if (sw <= 0 || sh <= 0) return false;
        x = sx; y = sy; w = sw; h = sh; maximized = max;
        placed = true;
        clamp();
        return true;
    }

    /** Corrige tamanho e posição para caberem na área útil. */
    public void clamp() {
        int maxW = Math.max(1, screenW);
        int maxH = Math.max(1, workHeight());
        w = Math.max(Math.min(minW, maxW), Math.min(maxW, w));
        h = Math.max(Math.min(minH, maxH), Math.min(maxH, h));
        x = Math.max(0, Math.min(screenW - w, x));
        int maxY = Math.max(workTop(), workBottom() - h);
        y = Math.max(workTop(), Math.min(maxY, y));
        if (workBottom() - workTop() < h) y = workTop();
    }

    public void moveBy(int dx, int dy) {
        if (maximized) return;
        x += dx; y += dy;
        clamp();
    }

    /** Redimensiona mantendo o canto superior esquerdo fixo. */
    public void resizeBy(int dw, int dh) {
        if (maximized) return;
        w += dw; h += dh;
        clamp();
    }

    /**
     * Redimensiona puxando uma borda ou canto (EDGE_LEFT/TOP/RIGHT/BOTTOM combináveis).
     * Puxar a borda esquerda ou o topo move a posição junto, mantendo a borda oposta parada.
     */
    public void resizeByEdge(int edge, int dx, int dy) {
        if (maximized) return;
        int maxW = Math.max(1, screenW);
        int maxH = Math.max(1, workHeight());
        int effMinW = Math.min(minW, maxW);
        int effMinH = Math.min(minH, maxH);
        if ((edge & EDGE_RIGHT) != 0) {
            int maxDw = maxW - x - w;
            int d = Math.max(-(w - effMinW), Math.min(maxDw, dx));
            w += d;
        } else if ((edge & EDGE_LEFT) != 0) {
            int minDx = Math.max(-x, -(maxW - w));
            int maxDx = w - effMinW;
            int d = Math.max(minDx, Math.min(maxDx, dx));
            x += d;
            w -= d;
        }
        if ((edge & EDGE_BOTTOM) != 0) {
            int maxDh = workBottom() - (y + h);
            int d = Math.max(-(h - effMinH), Math.min(maxDh, dy));
            h += d;
        } else if ((edge & EDGE_TOP) != 0) {
            int minDy = Math.max(workTop() - y, -(maxH - h));
            int maxDy = h - effMinH;
            int d = Math.max(minDy, Math.min(maxDy, dy));
            y += d;
            h -= d;
        }
        clamp();
    }

    public void setMaximized(boolean max) {
        maximized = max;
    }

    public void toggleMaximized() { maximized = !maximized; }

    public void setMinimized(boolean min) { minimized = min; }

    /** Retângulo atual da janela (maximizada ocupa a tela inteira). */
    public Rect current() {
        if (maximized) return new Rect(0, 0, screenW, screenH);
        return new Rect(x, y, w, h);
    }

    /** Retângulo atual em pixels, com topo/base reservados para as barras do sistema (modo maximizado). */
    public int paddingTop() { return maximized ? insetTop : 0; }
    public int paddingBottom() { return maximized ? insetBottom : 0; }

    /** Tamanho mínimo em px para uma densidade (dp -> px). */
    public static int minWidthPx(float density) { return Math.round(MIN_W_DP * density); }
    public static int minHeightPx(float density) { return Math.round(MIN_H_DP * density); }
}
