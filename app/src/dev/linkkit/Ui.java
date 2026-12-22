package dev.linkkit;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Tema e widgets do LINK KIT, desenhados com os drawables da plataforma
 * (sem AndroidX): azul-marinho profundo, superficies em camadas, azul vivo
 * como acento e branco para a acao principal — o mesmo par do icone.
 */
public final class Ui {

    public static final int BG = Color.parseColor("#07111F");
    public static final int BG_BOTTOM = Color.parseColor("#0A1A33");
    public static final int SURFACE = Color.parseColor("#0E1C30");
    public static final int SURFACE_2 = Color.parseColor("#14263F");
    public static final int STROKE = Color.parseColor("#20395C");
    public static final int STROKE_SOFT = Color.parseColor("#172C48");
    public static final int TEXT = Color.parseColor("#F3F7FD");
    public static final int TEXT_2 = Color.parseColor("#A3B4CA");
    public static final int TEXT_3 = Color.parseColor("#6E83A0");
    public static final int ACCENT = Color.parseColor("#4C8DFF");
    public static final int NAVY = Color.parseColor("#0B2A5B");
    public static final int GOOD = Color.parseColor("#5AD39A");
    public static final int WARN = Color.parseColor("#FFB454");
    public static final int BAD = Color.parseColor("#FF6B7A");

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    public static GradientDrawable fill(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    public static GradientDrawable fill(int color, float radiusPx, int strokeColor, float strokePx) {
        GradientDrawable g = fill(color, radiusPx);
        g.setStroke(Math.max(1, (int) strokePx), strokeColor);
        return g;
    }

    public static Drawable pressable(Context c, int color, float radiusPx, int strokeColor, float strokePx) {
        Drawable content = fill(color, radiusPx, strokeColor, strokePx);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, null);
    }

    public static GradientDrawable screenBg() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{BG, BG_BOTTOM});
        return g;
    }

    public static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(medium());
        }
        return t;
    }

    public static TextView mono(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE);
        return t;
    }

    /** Rotulo pequeno em caixa alta, espacado. */
    public static TextView caption(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 10, TEXT_3, true);
        t.setLetterSpacing(0.14f);
        return t;
    }

    /** Pilula de status. */
    public static TextView chip(Context c, String s, int fg, int bg) {
        TextView t = text(c, s, 11, fg, true);
        int px = dp(c, 6);
        t.setPadding(px * 2, px, px * 2, px);
        t.setBackground(fill(bg, dp(c, 20)));
        return t;
    }

    /** Botao principal: branco com texto azul-marinho. */
    public static TextView primary(Context c, String s, Runnable r) {
        TextView t = text(c, s, 14, NAVY, true);
        t.setGravity(Gravity.CENTER);
        int py = dp(c, 14);
        t.setPadding(dp(c, 16), py, dp(c, 16), py);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                fill(TEXT, dp(c, 14)), null));
        t.setClickable(true);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    /** Botao secundario: superficie com contorno. */
    public static TextView secondary(Context c, String s, Runnable r) {
        TextView t = text(c, s, 13, TEXT, true);
        t.setGravity(Gravity.CENTER);
        int py = dp(c, 13);
        t.setPadding(dp(c, 14), py, dp(c, 14), py);
        t.setBackground(pressable(c, SURFACE_2, dp(c, 14), STROKE, dp(c, 1)));
        t.setClickable(true);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    /** Botao fantasma: so' o texto em azul. */
    public static TextView ghost(Context c, String s, Runnable r) {
        TextView t = text(c, s, 12, ACCENT, true);
        t.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
        t.setClickable(true);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    public static EditText input(Context c, String hint, boolean mono, boolean singleLine) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(TEXT_3);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        if (mono) {
            e.setTypeface(Typeface.MONOSPACE);
        }
        e.setSingleLine(singleLine);
        if (singleLine) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        }
        int px = dp(c, 14);
        e.setPadding(px, dp(c, 11), px, dp(c, 11));
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_focused},
                fill(SURFACE_2, dp(c, 14), ACCENT, dp(c, 2)));
        sl.addState(new int[]{}, fill(SURFACE_2, dp(c, 14), STROKE, dp(c, 1)));
        e.setBackground(sl);
        return e;
    }

    /** Cartao base. */
    public static LinearLayout card(Context c, int fillColor, int strokeColor) {
        LinearLayout v = new LinearLayout(c);
        v.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, 16);
        v.setPadding(p, dp(c, 14), p, dp(c, 14));
        v.setBackground(fill(fillColor, dp(c, 18), strokeColor, dp(c, 1)));
        return v;
    }

    /** Barra de topo com voltar e titulo. */
    public static LinearLayout topBar(final Activity a, String titulo, String sub) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout back = new FrameLayout(a);
        int bs = dp(a, 40);
        back.setBackground(pressable(a, SURFACE_2, dp(a, 20), STROKE, dp(a, 1)));
        back.setClickable(true);
        back.setOnClickListener(v -> a.finish());
        Glyph g = new Glyph(a, Glyph.BACK, ACCENT);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(a, 20), dp(a, 20), Gravity.CENTER);
        back.addView(g, glp);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bs, bs);
        blp.rightMargin = dp(a, 12);
        row.addView(back, blp);

        LinearLayout col = column(a);
        TextView t = text(a, titulo, 20, TEXT, true);
        col.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(a, sub, 11, TEXT_2, false);
            s.setPadding(0, dp(a, 1), 0, 0);
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** Linha de rotulo + valor para os cartoes de status. */
    public static LinearLayout kv(Context c, String chave, String valor, int valorCor, boolean monoValor) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(caption(c, chave));
        TextView v = monoValor ? mono(c, valor, 13, valorCor) : text(c, valor, 13, valorCor, true);
        v.setPadding(0, dp(c, 2), 0, 0);
        row.addView(v);
        return row;
    }

    public interface Pick {
        void onPick(int index);
    }

    /** Folha inferior com opcoes — o substituto moderno do menu de alerta. */
    public static void sheet(final Activity a, String titulo, final String[] itens, final Pick cb) {
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout wrap = new FrameLayout(a);
        int m = dp(a, 12);
        wrap.setPadding(m, m, m, m);

        LinearLayout box = column(a);
        box.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 16));
        box.setBackground(fill(SURFACE_2, dp(a, 22), STROKE, dp(a, 1)));

        TextView t = mono(a, titulo, 12, TEXT_2);
        t.setPadding(0, 0, 0, dp(a, 8));
        box.addView(t);

        for (int i = 0; i < itens.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),
                    fill(Color.TRANSPARENT, dp(a, 12)), null));
            row.setClickable(true);
            row.setPadding(dp(a, 12), dp(a, 14), dp(a, 12), dp(a, 14));
            TextView lab = text(a, itens[i], 14, TEXT, false);
            row.addView(lab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView chev = text(a, "›", 18, ACCENT, true);
            row.addView(chev);
            row.setOnClickListener(v -> {
                d.dismiss();
                cb.onPick(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(a, 4);
            box.addView(row, lp);
        }

        wrap.addView(box, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        d.setContentView(wrap);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
    }
}
