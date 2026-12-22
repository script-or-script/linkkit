package dev.linkkit;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Gerenciador do kit de teste de links e WebView.
 *
 * Le os pacotes instalados no aparelho e mostra os que teem activity de
 * lancamento. A escolha fica em preferencias e e' consumida pelos vetores em
 * runtime; nenhum pacote alvo vai no APK.
 */
public class ManagerActivity extends Activity {

    static final String PREFS = "dev.linkkit";
    static final String K_ALVO_PKG = "alvo_pkg";
    static final String K_ALVO_LABEL = "alvo_label";

    private LinearLayout lista;
    private EditText filtro;
    private TextView alvoNome;
    private TextView alvoPkg;
    private LinearLayout alvoCard;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.screenBg());
        scroll.setFillViewport(true);

        LinearLayout raiz = Ui.column(this);
        int pad = Ui.dp(this, 18);
        raiz.setPadding(pad, Ui.dp(this, 22), pad, Ui.dp(this, 28));

        // ---- cabecalho: marca + titulo ----
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout logo = new FrameLayout(this);
        GradientDrawable lg = Ui.fill(Ui.NAVY, Ui.dp(this, 16), Ui.ACCENT, Ui.dp(this, 1.5f));
        logo.setBackground(lg);
        logo.addView(new Glyph(this, Glyph.LINK, Color.WHITE),
                new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.CENTER));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52));
        llp.rightMargin = Ui.dp(this, 14);
        head.addView(logo, llp);

        LinearLayout hcol = Ui.column(this);
        hcol.addView(Ui.text(this, "LINK KIT", 26, Ui.TEXT, true));
        hcol.addView(Ui.text(this, "Android link & WebView testing kit", 12, Ui.TEXT_2, false));
        head.addView(hcol);
        raiz.addView(head);

        // ---- cartao do alvo ----
        alvoCard = Ui.card(this, Ui.SURFACE, Ui.STROKE);
        alvoCard.setOrientation(LinearLayout.HORIZONTAL);
        alvoCard.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout alvoIcone = new FrameLayout(this);
        alvoIcone.setBackground(Ui.fill(Ui.NAVY, Ui.dp(this, 12)));
        alvoIcone.addView(new Glyph(this, Glyph.BOLT, Ui.ACCENT),
                new FrameLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20), Gravity.CENTER));
        LinearLayout.LayoutParams ailp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        ailp.rightMargin = Ui.dp(this, 12);
        alvoCard.addView(alvoIcone, ailp);

        LinearLayout acol = Ui.column(this);
        acol.addView(Ui.caption(this, "target"));
        alvoNome = Ui.text(this, "", 15, Ui.TEXT, true);
        alvoPkg = Ui.mono(this, "", 11, Ui.TEXT_2);
        acol.addView(alvoNome);
        acol.addView(alvoPkg);
        alvoCard.addView(acol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aclp.topMargin = Ui.dp(this, 18);
        raiz.addView(alvoCard, aclp);

        // ---- vetores ----
        TextView secVet = Ui.caption(this, "vectors");
        secVet.setPadding(Ui.dp(this, 2), Ui.dp(this, 22), 0, Ui.dp(this, 10));
        raiz.addView(secVet);

        LinearLayout linha1 = new LinearLayout(this);
        linha1.setOrientation(LinearLayout.HORIZONTAL);
        linha1.addView(vetorCard("Deep links", "Scan every app, send from here", Glyph.LINK,
                () -> abrir(DeepLinksActivity.class)), peso(0.5f));
        linha1.addView(vetorCard("WebView probe", "Target loads the kit's page", Glyph.GLOBE,
                () -> abrir(WebViewProbeActivity.class)), peso(0.5f));
        raiz.addView(linha1);

        LinearLayout linha2 = new LinearLayout(this);
        linha2.setOrientation(LinearLayout.HORIZONTAL);
        linha2.addView(vetorCard("WebView renderer", "Kit loads the target's URL", Glyph.RENDER,
                () -> abrir(RendererActivity.class)), peso(0.5f));
        linha2.addView(vetorCard("Clipboard", "Read what the target left", Glyph.CLIP,
                () -> abrir(ClipboardActivity.class)), peso(0.5f));
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l2.topMargin = Ui.dp(this, 10);
        raiz.addView(linha2, l2);

        // ---- busca de apps ----
        TextView secApps = Ui.caption(this, "pick the target app");
        secApps.setPadding(Ui.dp(this, 2), Ui.dp(this, 24), 0, Ui.dp(this, 10));
        raiz.addView(secApps);

        FrameLayout busca = new FrameLayout(this);
        filtro = Ui.input(this, "Filter by name or package", false, true);
        filtro.setPadding(Ui.dp(this, 46), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        busca.addView(filtro, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                Ui.dp(this, 18), Ui.dp(this, 18), Gravity.START | Gravity.CENTER_VERTICAL);
        glp.leftMargin = Ui.dp(this, 14);
        busca.addView(new Glyph(this, Glyph.SEARCH, Ui.TEXT_3), glp);
        raiz.addView(busca);

        lista = Ui.column(this);
        lista.setPadding(0, Ui.dp(this, 10), 0, 0);
        raiz.addView(lista);

        scroll.addView(raiz);
        setContentView(scroll);

        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable aplicar = this::recarregar;
        filtro.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {
                h.removeCallbacks(aplicar);
                h.postDelayed(aplicar, 150);
            }
            public void afterTextChanged(Editable s) {}
        });

        mostrarSelecionado();
        recarregar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mostrarSelecionado();
    }

    private LinearLayout.LayoutParams peso(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, w);
        return lp;
    }

    private View vetorCard(String titulo, String sub, int glifo, Runnable acao) {
        LinearLayout card = Ui.column(this);
        int p = Ui.dp(this, 14);
        card.setPadding(p, p, p, p);
        card.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                Ui.fill(Ui.SURFACE, Ui.dp(this, 18), Ui.STROKE, Ui.dp(this, 1)), null));
        card.setClickable(true);
        card.setOnClickListener(v -> acao.run());

        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(Ui.fill(Ui.NAVY, Ui.dp(this, 12)));
        tile.addView(new Glyph(this, glifo, Ui.ACCENT),
                new FrameLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22), Gravity.CENTER));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38));
        card.addView(tile, tlp);

        TextView t = Ui.text(this, titulo, 14, Ui.TEXT, true);
        t.setPadding(0, Ui.dp(this, 10), 0, 0);
        card.addView(t);
        TextView s = Ui.text(this, sub, 11, Ui.TEXT_2, false);
        s.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(s);
        return card;
    }

    private void abrir(Class<?> c) {
        startActivity(new Intent(this, c));
    }

    private void mostrarSelecionado() {
        String pkg = prefs().getString(K_ALVO_PKG, "");
        String lbl = prefs().getString(K_ALVO_LABEL, "");
        if (pkg == null || pkg.isEmpty()) {
            alvoNome.setText("No target selected");
            alvoPkg.setText("tap an app below");
        } else {
            alvoNome.setText(lbl);
            alvoPkg.setText(pkg);
        }
    }

    private void recarregar() {
        lista.removeAllViews();
        String q = filtro.getText().toString().trim().toLowerCase();
        PackageManager pm = getPackageManager();

        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<ApplicationInfo> comLauncher = new ArrayList<>();
        for (ApplicationInfo ai : apps) {
            if (pm.getLaunchIntentForPackage(ai.packageName) != null) {
                comLauncher.add(ai);
            }
        }
        Collections.sort(comLauncher, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(
                String.valueOf(a.loadLabel(pm)), String.valueOf(b.loadLabel(pm))));

        String escolhido = prefs().getString(K_ALVO_PKG, "");

        for (ApplicationInfo ai : comLauncher) {
            String nome = String.valueOf(ai.loadLabel(pm));
            String pkg = ai.packageName;
            if (!q.isEmpty()
                    && !nome.toLowerCase().contains(q)
                    && !pkg.toLowerCase().contains(q)) {
                continue;
            }
            boolean sel = pkg.equals(escolhido);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int p = Ui.dp(this, 12);
            row.setPadding(p, p, p, p);
            row.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                    sel ? Ui.fill(Ui.NAVY, Ui.dp(this, 14), Ui.ACCENT, Ui.dp(this, 1.5f))
                        : Ui.fill(Ui.SURFACE, Ui.dp(this, 14), Ui.STROKE_SOFT, Ui.dp(this, 1)),
                    null));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                prefs().edit()
                        .putString(K_ALVO_PKG, pkg)
                        .putString(K_ALVO_LABEL, nome)
                        .apply();
                mostrarSelecionado();
                recarregar();
            });

            FrameLayout tile = new FrameLayout(this);
            tile.setBackground(Ui.fill(sel ? Ui.ACCENT : Ui.SURFACE_2, Ui.dp(this, 10)));
            String inicial = nome.trim().isEmpty() ? "?" : nome.trim().substring(0, 1).toUpperCase();
            TextView ini = Ui.text(this, inicial, 16, sel ? Ui.NAVY : Ui.TEXT_2, true);
            ini.setGravity(Gravity.CENTER);
            tile.addView(ini, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
            tlp.rightMargin = Ui.dp(this, 12);
            row.addView(tile, tlp);

            LinearLayout col = Ui.column(this);
            col.addView(Ui.text(this, nome, 14, Ui.TEXT, true));
            col.addView(Ui.mono(this, pkg, 11, sel ? Ui.ACCENT : Ui.TEXT_2));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (sel) {
                row.addView(new Glyph(this, Glyph.BOLT, Ui.ACCENT),
                        new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 6);
            lista.addView(row, lp);
        }

        if (lista.getChildCount() == 0) {
            TextView vazio = Ui.text(this, "No app with a launcher activity matches the filter.", 12, Ui.TEXT_2, false);
            vazio.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, 0);
            lista.addView(vazio);
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    static String alvoPkg(Activity a) {
        return a.getSharedPreferences(PREFS, MODE_PRIVATE).getString(K_ALVO_PKG, "");
    }

    static String alvoLabel(Activity a) {
        return a.getSharedPreferences(PREFS, MODE_PRIVATE).getString(K_ALVO_LABEL, "");
    }
}
