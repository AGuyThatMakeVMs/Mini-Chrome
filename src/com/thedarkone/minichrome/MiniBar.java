package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Barrinha flutuante que substitui a janela do navegador quando ela é minimizada.
 * Toque curto restaura a janela; arraste move a barrinha; o ✕ fecha o navegador de vez.
 */
public class MiniBar extends LinearLayout {

    public interface Listener {
        void onRestore();
        void onCloseRequested();
        void onDrag(int dx, int dy);
        void onDragEnd();
    }

    private final Listener listener;
    private final float density;
    private final TextView count;
    private int tabCount = 1;

    public MiniBar(Context c, Listener l) {
        super(c);
        this.listener = l;
        this.density = c.getResources().getDisplayMetrics().density;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(11), 0, dp(3), 0);
        setBackground(frameBg());
        setClickable(true);

        addView(new ChromeLogoView(c), new LayoutParams(dp(22), dp(22)));

        TextView title = new TextView(c);
        title.setText("Mini Chrome");
        title.setTextColor(BrowserWindow.C_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setIncludeFontPadding(false);
        LayoutParams tlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(8);
        addView(title, tlp);

        count = new TextView(c);
        count.setTextColor(BrowserWindow.C_DIM);
        count.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        count.setSingleLine(true);
        count.setEllipsize(TextUtils.TruncateAt.END);
        count.setIncludeFontPadding(false);
        LayoutParams clp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(4);
        clp.rightMargin = dp(2);
        addView(count, clp);
        setTabCount(1);

        IconView close = new IconView(c, IconView.CLOSE, BrowserWindow.C_DIM);
        close.setBackground(pressBg());
        close.setClickable(true);
        close.setContentDescription(L.s("Fechar navegador"));
        close.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { listener.onCloseRequested(); }
        });
        addView(close, new LayoutParams(dp(30), dp(30)));

        setOnTouchListener(new OnTouchListener() {
            float downX, downY, lastX, lastY;
            int accX, accY;
            long downTime, lastApply;
            boolean moved;

            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = lastX = e.getRawX();
                        downY = lastY = e.getRawY();
                        accX = accY = 0; moved = false; lastApply = 0;
                        downTime = SystemClock.uptimeMillis();
                        setAlpha(0.85f);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float rx = e.getRawX(), ry = e.getRawY();
                        if (!moved && Math.hypot(rx - downX, ry - downY) > dp(6)) moved = true;
                        if (moved) {
                            accX += Math.round(rx - lastX);
                            accY += Math.round(ry - lastY);
                            lastX = rx; lastY = ry;
                            long now = SystemClock.uptimeMillis();
                            if (now - lastApply >= 16 && (accX != 0 || accY != 0)) {
                                listener.onDrag(accX, accY);
                                accX = accY = 0;
                                lastApply = now;
                            }
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        setAlpha(1f);
                        if (moved) {
                            if (accX != 0 || accY != 0) listener.onDrag(accX, accY);
                            accX = accY = 0;
                            listener.onDragEnd();
                        } else if (SystemClock.uptimeMillis() - downTime < 450) {
                            listener.onRestore();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        setAlpha(1f);
                        if (moved && (accX != 0 || accY != 0)) listener.onDrag(accX, accY);
                        accX = accY = 0;
                        if (moved) listener.onDragEnd();
                        return true;
                }
                return false;
            }
        });
    }

    private int dp(float v) { return Math.round(v * density); }

    private GradientDrawable frameBg() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(BrowserWindow.C_FRAME);
        g.setCornerRadius(dp(22));
        g.setStroke(Math.max(1, dp(1)), BrowserWindow.C_LINE);
        return g;
    }

    private StateListDrawable pressBg() {
        StateListDrawable sd = new StateListDrawable();
        GradientDrawable p = new GradientDrawable();
        p.setColor(0x33FFFFFF);
        p.setCornerRadius(dp(15));
        sd.addState(new int[]{android.R.attr.state_pressed}, p);
        GradientDrawable n = new GradientDrawable();
        n.setColor(Color.TRANSPARENT);
        n.setCornerRadius(dp(15));
        sd.addState(new int[]{}, n);
        return sd;
    }

    public void setTabCount(int n) {
        tabCount = Math.max(1, n);
        count.setText(tabCount == 1 ? L.s("1 aba") : tabCount + L.s(" abas"));
    }

    public int tabCount() { return tabCount; }
}
