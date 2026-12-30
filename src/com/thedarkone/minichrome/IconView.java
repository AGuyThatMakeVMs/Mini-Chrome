package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Ícones vetoriais desenhados em código (estilo Chrome/Windows), sem depender de fontes ou imagens. */
public class IconView extends View {
    public static final int NONE = 0;
    public static final int BACK = 1;
    public static final int FORWARD = 2;
    public static final int RELOAD = 3;
    public static final int STOP = 4;
    public static final int HOME = 5;
    public static final int MENU = 6;
    public static final int PLUS = 7;
    public static final int CLOSE = 8;
    public static final int MIN = 9;
    public static final int MAX = 10;
    public static final int RESTORE = 11;
    public static final int GLOBE = 12;
    public static final int LOCK = 13;
    public static final int ERROR = 14;
    public static final int INFO = 15;
    public static final int SEARCH = 16;
    public static final int MIC = 17;
    public static final int LENS = 18;
    public static final int STAR = 19;
    public static final int STAR_FILLED = 20;
    public static final int TABS = 21;
    // v2.2: transferências, histórico, senhas, remover e nova janela
    public static final int DOWNLOAD = 22;
    public static final int CLOCK = 23;
    public static final int KEY = 24;
    public static final int TRASH = 25;
    public static final int WINDOW = 26;

    private int kind;
    private int color;
    private boolean dimmed;
    private int badge = 0;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context c, int kind, int color) {
        super(c);
        this.kind = kind;
        this.color = color;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void setKind(int k) { if (kind != k) { kind = k; invalidate(); } }
    public int kind() { return kind; }

    public void setIconColor(int c) { if (color != c) { color = c; invalidate(); } }

    public void setDimmed(boolean d) { if (dimmed != d) { dimmed = d; invalidate(); } }

    /** Número mostrado dentro do ícone de abas (estilo Chrome). */
    public void setBadge(int n) { if (badge != n) { badge = n; invalidate(); } }
    public int badge() { return badge; }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float size = Math.min(w, h);
        drawIcon(cv, kind, w / 2f, h / 2f, size, color, dimmed ? 90 : 255, stroke, fill);
        if (kind == TABS && badge > 0) {
            textPaint.setColor(color);
            textPaint.setAlpha(dimmed ? 90 : 255);
            textPaint.setTextSize(size * (badge > 9 ? 0.36f : 0.44f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = h / 2f - (fm.ascent + fm.descent) / 2f;
            cv.drawText(String.valueOf(badge), w / 2f, baseline, textPaint);
        }
    }

    /** Desenha um ícone centrado em (cx, cy) dentro de um quadrado de lado {@code size}. */
    public static void drawIcon(Canvas cv, int kind, float cx, float cy, float size, int color, int alpha,
                                Paint stroke, Paint fill) {
        if (kind == NONE || size <= 0) return;
        int save = cv.save();
        cv.translate(cx - size / 2f, cy - size / 2f);
        cv.scale(size / 24f, size / 24f);
        stroke.setStrokeWidth(1.9f);
        stroke.setColor(color);
        stroke.setAlpha(alpha);
        fill.setColor(color);
        fill.setAlpha(alpha);
        Path p = new Path();
        switch (kind) {
            case BACK:
                p.moveTo(19, 12); p.lineTo(5.5f, 12);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(11, 5.5f); p.lineTo(4.5f, 12); p.lineTo(11, 18.5f);
                cv.drawPath(p, stroke);
                break;
            case FORWARD:
                p.moveTo(5, 12); p.lineTo(18.5f, 12);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(13, 5.5f); p.lineTo(19.5f, 12); p.lineTo(13, 18.5f);
                cv.drawPath(p, stroke);
                break;
            case RELOAD: {
                RectF oval = new RectF(4.6f, 4.6f, 19.4f, 19.4f);
                cv.drawArc(oval, -50f, 280f, false, stroke);
                double a = Math.toRadians(-50);
                float ax = 12f + 7.4f * (float) Math.cos(a);
                float ay = 12f + 7.4f * (float) Math.sin(a);
                arrowHead(cv, ax, ay, (float) -Math.sin(a), (float) Math.cos(a), 5.4f, fill);
                break;
            }
            case STOP:
                p.moveTo(6.5f, 6.5f); p.lineTo(17.5f, 17.5f);
                p.moveTo(17.5f, 6.5f); p.lineTo(6.5f, 17.5f);
                cv.drawPath(p, stroke);
                break;
            case HOME:
                p.moveTo(3.8f, 11.6f); p.lineTo(12, 4.2f); p.lineTo(20.2f, 11.6f);
                p.moveTo(6.4f, 10.2f); p.lineTo(6.4f, 19.6f); p.lineTo(17.6f, 19.6f); p.lineTo(17.6f, 10.2f);
                p.moveTo(10, 19.6f); p.lineTo(10, 14.2f); p.lineTo(14, 14.2f); p.lineTo(14, 19.6f);
                cv.drawPath(p, stroke);
                break;
            case MENU:
                cv.drawCircle(12, 5.2f, 1.75f, fill);
                cv.drawCircle(12, 12f, 1.75f, fill);
                cv.drawCircle(12, 18.8f, 1.75f, fill);
                break;
            case PLUS:
                p.moveTo(12, 5); p.lineTo(12, 19); p.moveTo(5, 12); p.lineTo(19, 12);
                cv.drawPath(p, stroke);
                break;
            case CLOSE:
                p.moveTo(6.5f, 6.5f); p.lineTo(17.5f, 17.5f);
                p.moveTo(17.5f, 6.5f); p.lineTo(6.5f, 17.5f);
                cv.drawPath(p, stroke);
                break;
            case MIN:
                p.moveTo(5.5f, 12.5f); p.lineTo(18.5f, 12.5f);
                cv.drawPath(p, stroke);
                break;
            case MAX:
                cv.drawRect(5.5f, 5.5f, 18.5f, 18.5f, stroke);
                break;
            case RESTORE:
                cv.drawRect(4.5f, 4.5f, 15f, 15f, stroke);
                p.moveTo(8.5f, 19.5f); p.lineTo(19.5f, 19.5f); p.lineTo(19.5f, 8.5f);
                cv.drawPath(p, stroke);
                break;
            case GLOBE:
                cv.drawCircle(12, 12, 8.2f, stroke);
                cv.drawOval(new RectF(8.6f, 3.8f, 15.4f, 20.2f), stroke);
                p.moveTo(3.8f, 12); p.lineTo(20.2f, 12);
                cv.drawPath(p, stroke);
                break;
            case LOCK:
                cv.drawRoundRect(new RectF(5.5f, 10.5f, 18.5f, 19.8f), 2f, 2f, stroke);
                p.moveTo(8.3f, 10.5f); p.lineTo(8.3f, 8.2f);
                p.quadTo(8.3f, 4.2f, 12f, 4.2f); p.quadTo(15.7f, 4.2f, 15.7f, 8.2f); p.lineTo(15.7f, 10.5f);
                cv.drawPath(p, stroke);
                cv.drawCircle(12, 15.2f, 1.5f, fill);
                break;
            case ERROR:
                cv.drawCircle(12, 12, 8.6f, stroke);
                p.moveTo(12, 6.8f); p.lineTo(12, 13f);
                cv.drawPath(p, stroke);
                cv.drawCircle(12, 16.6f, 1.25f, fill);
                break;
            case INFO:
                cv.drawCircle(12, 12, 8.6f, stroke);
                cv.drawCircle(12, 7.6f, 1.25f, fill);
                p.moveTo(12, 11.2f); p.lineTo(12, 17f);
                cv.drawPath(p, stroke);
                break;
            case SEARCH:
                cv.drawCircle(10.4f, 10.4f, 5.9f, stroke);
                p.moveTo(14.8f, 14.8f); p.lineTo(20, 20);
                cv.drawPath(p, stroke);
                break;
            case MIC:
                cv.drawRoundRect(new RectF(9f, 3f, 15f, 13.6f), 3f, 3f, stroke);
                p.moveTo(5.6f, 11.2f);
                p.quadTo(5.6f, 17.2f, 12f, 17.2f);
                p.quadTo(18.4f, 17.2f, 18.4f, 11.2f);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(12, 17.2f); p.lineTo(12, 21f);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(8.4f, 21f); p.lineTo(15.6f, 21f);
                cv.drawPath(p, stroke);
                break;
            case LENS:
                // câmera estilo Google Lens: corpo arredondado, lente e visor
                cv.drawRoundRect(new RectF(3.2f, 6.4f, 20.8f, 19.6f), 3.2f, 3.2f, stroke);
                cv.drawCircle(12f, 13f, 3.6f, stroke);
                p.moveTo(8.2f, 6.4f); p.lineTo(9.6f, 4.2f); p.lineTo(14.4f, 4.2f); p.lineTo(15.8f, 6.4f);
                cv.drawPath(p, stroke);
                cv.drawCircle(17.6f, 9.2f, 0.9f, fill);
                break;
            case STAR:
            case STAR_FILLED: {
                Path star = starPath(12f, 12.4f, 8.6f, 3.8f);
                if (kind == STAR_FILLED) {
                    cv.drawPath(star, fill);
                } else {
                    cv.drawPath(star, stroke);
                }
                break;
            }
            case TABS:
                cv.drawRoundRect(new RectF(4.2f, 4.2f, 19.8f, 19.8f), 3.4f, 3.4f, stroke);
                break;
            case DOWNLOAD:
                p.moveTo(12, 4.2f); p.lineTo(12, 14.6f);
                p.moveTo(7.4f, 10.2f); p.lineTo(12, 14.8f); p.lineTo(16.6f, 10.2f);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(5, 19.4f); p.lineTo(19, 19.4f);
                cv.drawPath(p, stroke);
                break;
            case CLOCK:
                cv.drawCircle(12, 12, 8.4f, stroke);
                p.moveTo(12, 7.2f); p.lineTo(12, 12.2f); p.lineTo(15.6f, 14.2f);
                cv.drawPath(p, stroke);
                break;
            case KEY:
                cv.drawCircle(8.2f, 12f, 3.9f, stroke);
                p.moveTo(12.1f, 12f); p.lineTo(20.4f, 12f);
                p.moveTo(17f, 12f); p.lineTo(17f, 15.2f);
                p.moveTo(20.4f, 12f); p.lineTo(20.4f, 14.6f);
                cv.drawPath(p, stroke);
                break;
            case TRASH:
                p.moveTo(5.2f, 7.2f); p.lineTo(18.8f, 7.2f);
                p.moveTo(9.4f, 7.2f); p.lineTo(9.4f, 4.8f); p.lineTo(14.6f, 4.8f); p.lineTo(14.6f, 7.2f);
                p.moveTo(6.8f, 7.2f); p.lineTo(7.6f, 19.6f); p.lineTo(16.4f, 19.6f); p.lineTo(17.2f, 7.2f);
                cv.drawPath(p, stroke);
                p.reset(); p.moveTo(10.4f, 10.4f); p.lineTo(10.4f, 16.4f);
                p.moveTo(13.6f, 10.4f); p.lineTo(13.6f, 16.4f);
                cv.drawPath(p, stroke);
                break;
            case WINDOW:
                cv.drawRoundRect(new RectF(3.8f, 5f, 20.2f, 19f), 2.4f, 2.4f, stroke);
                p.moveTo(3.8f, 9.2f); p.lineTo(20.2f, 9.2f);
                cv.drawPath(p, stroke);
                cv.drawCircle(6.4f, 7.1f, 0.8f, fill);
                cv.drawCircle(9f, 7.1f, 0.8f, fill);
                break;
            default:
                break;
        }
        cv.restore();
    }

    private static Path starPath(float cx, float cy, float outer, float inner) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float r = (i % 2 == 0) ? outer : inner;
            float x = cx + r * (float) Math.cos(a);
            float y = cy + r * (float) Math.sin(a);
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    private static void arrowHead(Canvas cv, float x, float y, float dx, float dy, float size, Paint fill) {
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.0001f) return;
        dx /= len; dy /= len;
        float px = -dy, py = dx;
        Path t = new Path();
        t.moveTo(x + dx * size * 0.65f, y + dy * size * 0.65f);
        t.lineTo(x - dx * size * 0.35f + px * size * 0.6f, y - dy * size * 0.35f + py * size * 0.6f);
        t.lineTo(x - dx * size * 0.35f - px * size * 0.6f, y - dy * size * 0.35f - py * size * 0.6f);
        t.close();
        cv.drawPath(t, fill);
    }
}
