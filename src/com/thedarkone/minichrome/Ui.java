package com.thedarkone.minichrome;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Paleta (tema claro/escuro + cor de destaque) e fábrica de componentes. */
public final class Ui {
    public final Context ctx;
    public final boolean dark;
    public final int accent, onAccent;
    public final int bg, card, card2, text, dim, line, good, bad, warn, accentSoft;
    public final float scale;
    public final int panelAlpha;

    public Ui(Context c) { this(c, Settings.get(c)); }

    public Ui(Context c, Settings s) {
        ctx = c;
        dark = s.dark();
        accent = Settings.ACCENTS[s.accentIndex()];
        onAccent = luminance(accent) > 0.58 ? 0xFF0B1220 : 0xFFFFFFFF;
        if (dark) {
            bg = 0xFF0E1626; card = 0xFF18233A; card2 = 0xFF22304D;
            text = 0xFFF2F6FF; dim = 0xFF93A5C4; line = 0xFF2C3B58;
            good = 0xFF3DDC84; bad = 0xFFFF5C6C; warn = 0xFFFFB547;
        } else {
            bg = 0xFFF7F9FE; card = 0xFFFFFFFF; card2 = 0xFFE9EEF8;
            text = 0xFF0D1628; dim = 0xFF5B6B85; line = 0xFFD2DCEB;
            good = 0xFF0F9D58; bad = 0xFFD92D3F; warn = 0xFFB26A00;
        }
        accentSoft = withAlpha(accent, 40);
        int ts = s.textSize();
        scale = ts == 0 ? 0.9f : (ts == 2 ? 1.16f : 1.0f);
        panelAlpha = Math.round(s.panelOpacity() * 255f / 100f);
    }

    // ---------- cores ----------
    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static double luminance(int color) {
        return (0.2126 * Color.red(color) + 0.7152 * Color.green(color) + 0.0722 * Color.blue(color)) / 255.0;
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    public int toneColor(int tone) {
        if (tone == 1) return good;
        if (tone == 2) return bad;
        if (tone == 3) return warn;
        return dim;
    }

    // ---------- medidas ----------
    public int dp(float v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    public float sp(float base) { return base * scale; }

    // ---------- fundos ----------
    public GradientDrawable rrect(float radiusDp, int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(radiusDp));
        d.setColor(fill);
        return d;
    }

    public GradientDrawable rrect(float radiusDp, int fill, float strokeDp, int strokeColor) {
        GradientDrawable d = rrect(radiusDp, fill);
        d.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return d;
    }

    // ---------- textos ----------
    public TextView tv(CharSequence s, float spSize, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(L.s(s));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(spSize));
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }

    public TextView title(CharSequence s) { return tv(s, 18, text, true); }
    public TextView sub(CharSequence s) { return tv(s, 12, dim, false); }

    public TextView section(CharSequence s) {
        TextView t = tv(L.s(s.toString()).toUpperCase(), 11.5f, accent, true);
        t.setLetterSpacing(0.09f);
        return t;
    }

    public TextView badge(String label, int color) {
        TextView t = tv(label, 10.5f, color, true);
        t.setBackground(rrect(6, withAlpha(color, 36)));
        t.setPadding(dp(6), dp(3), dp(6), dp(3));
        return t;
    }

    // ---------- botões ----------
    public TextView button(String label, boolean primary, View.OnClickListener l) {
        TextView t = tv(label, 14, primary ? onAccent : text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(11), dp(16), dp(11));
        t.setBackground(primary ? rrect(12, accent) : rrect(12, card2, 1, line));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(l);
        return t;
    }

    public TextView smallButton(String label, View.OnClickListener l) {
        TextView t = tv(label, 12.5f, text, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        t.setBackground(rrect(10, card2, 1, line));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(l);
        return t;
    }

    public TextView chip(String label, boolean selected, View.OnClickListener l) {
        TextView t = tv(label, 12.5f, selected ? onAccent : text, selected);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(7), dp(12), dp(7));
        t.setBackground(selected ? rrect(20, accent) : rrect(20, card2, 1, line));
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(l);
        return t;
    }

    public TextView link(String label, View.OnClickListener l) {
        TextView t = tv(label, 12.5f, accent, true);
        t.setPadding(dp(4), dp(6), dp(4), dp(6));
        t.setClickable(true);
        t.setOnClickListener(l);
        return t;
    }

    // ---------- containers ----------
    public LinearLayout vbox() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public LinearLayout hbox() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public View space(int dp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(dp)));
        return v;
    }

    public View hspace(int dp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(dp), 1));
        return v;
    }

    public View divider() {
        View v = new View(ctx);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        p.topMargin = dp(8);
        p.bottomMargin = dp(8);
        v.setLayoutParams(p);
        v.setBackgroundColor(line);
        return v;
    }

    /** Cartão com fundo e borda. */
    public LinearLayout cardBox() {
        LinearLayout l = vbox();
        l.setBackground(rrect(16, card, 1, line));
        int p = dp(12);
        l.setPadding(p, p, p, p);
        return l;
    }

    public LinearLayout.LayoutParams lpMatchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public LinearLayout.LayoutParams lpWeight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public EditText edit(String hint) {
        EditText e = new EditText(ctx);
        e.setHint(L.s(hint));
        e.setHintTextColor(dim);
        e.setTextColor(text);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(14));
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        e.setBackground(rrect(12, card2, 1, line));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        return e;
    }

    public SeekBar seek(int min, int max, int value, SeekBar.OnSeekBarChangeListener l) {
        SeekBar s = new SeekBar(ctx);
        s.setMax(max - min);
        s.setProgress(Math.max(0, Math.min(max - min, value - min)));
        s.setProgressTintList(ColorStateList.valueOf(accent));
        s.setThumbTintList(ColorStateList.valueOf(accent));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        s.setPadding(dp(4), dp(8), dp(4), dp(8));
        s.setOnSeekBarChangeListener(l);
        return s;
    }

    /** Linha de rótulo + valor (ex.: "Opacidade do painel" ... "92%"). */
    public LinearLayout labelRow(String label, TextView valueView) {
        LinearLayout r = hbox();
        TextView t = tv(label, 13.5f, text, false);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (valueView != null) r.addView(valueView);
        return r;
    }

    public TextView valueLabel(String s) { return tv(s, 13, accent, true); }
}
