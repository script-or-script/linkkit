package dev.linkkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Vetor 1 — deep links.
 *
 * Le o manifesto binario de cada app instalado e lista todo intent-filter que
 * aceita ACTION_VIEW com um <data android:scheme>. Cada entrada pode ser
 * disparada de dentro do kit (VIEW + categoria declarada + setPackage), aberta
 * no renderer do kit (http/https) ou virada em modelo para a sondagem de
 * WebView.
 */
public class DeepLinksActivity extends Activity {

    private static final String TAG = "POC-DEEPLINK";

    private LinearLayout lista;
    private EditText filtro;
    private TextView resumo;
    private TextView rescan;
    private DeepLinkScanner.Result resultado;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final int MAX_CARTOES = 120;
    private final Runnable aplicarFiltro = this::desenhar;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.screenBg());
        scroll.setFillViewport(true);

        LinearLayout raiz = Ui.column(this);
        int pad = Ui.dp(this, 16);
        raiz.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 28));

        raiz.addView(Ui.topBar(this, "Deep links", "every VIEW filter, read from each APK"));

        resumo = Ui.text(this, "Scanning installed apps…", 12, Ui.TEXT_2, true);
        resumo.setPadding(Ui.dp(this, 2), Ui.dp(this, 14), 0, Ui.dp(this, 10));
        raiz.addView(resumo);

        FrameLayout busca = new FrameLayout(this);
        filtro = Ui.input(this, "Filter: package, scheme or host", true, true);
        filtro.setPadding(Ui.dp(this, 42), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11));
        busca.addView(filtro, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                Ui.dp(this, 18), Ui.dp(this, 18), Gravity.START | Gravity.CENTER_VERTICAL);
        glp.leftMargin = Ui.dp(this, 14);
        busca.addView(new Glyph(this, Glyph.SEARCH, Ui.TEXT_3), glp);
        raiz.addView(busca);

        rescan = Ui.secondary(this, "Rescan installed apps", this::varredura);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 10);
        raiz.addView(rescan, rlp);

        lista = Ui.column(this);
        lista.setPadding(0, Ui.dp(this, 14), 0, 0);
        raiz.addView(lista);

        scroll.addView(raiz);
        setContentView(scroll);

        filtro.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            public void onTextChanged(CharSequence s, int a, int b2, int c) {
                ui.removeCallbacks(aplicarFiltro);
                ui.postDelayed(aplicarFiltro, 180);
            }
            public void afterTextChanged(Editable s) {}
        });

        varredura();
    }

    private void varredura() {
        resumo.setText("Scanning installed apps…");
        lista.removeAllViews();
        rescan.setEnabled(false);
        rescan.setAlpha(0.5f);
        new Thread(() -> {
            final DeepLinkScanner.Result r = DeepLinkScanner.scan(this);
            ui.post(() -> {
                resultado = r;
                rescan.setEnabled(true);
                rescan.setAlpha(1f);
                resumo.setText(r.entries.size() + " deep links in " + r.withLinks + " apps · "
                        + r.parsed + "/" + r.packages + " manifests read"
                        + (r.failed > 0 ? " · " + r.failed + " unreadable" : ""));
                Log.i(TAG, "scan: " + r.entries.size() + " entries, " + r.parsed + "/" + r.packages + " manifests, " + r.failed + " failed");
                desenhar();
            });
        }, "linkkit-scan").start();
    }

    private void desenhar() {
        lista.removeAllViews();
        if (resultado == null) {
            return;
        }
        String q = filtro.getText().toString().trim().toLowerCase();
        int mostradas = 0;
        String ultimoPkg = null;

        for (DeepLinkScanner.Entry e : resultado.entries) {
            String hay = (e.pkg + " " + e.appLabel + " " + e.scheme + " " + e.host + " " + e.path).toLowerCase();
            if (!q.isEmpty() && !hay.contains(q)) {
                continue;
            }
            if (mostradas >= MAX_CARTOES) {
                break;
            }
            if (!e.pkg.equals(ultimoPkg)) {
                ultimoPkg = e.pkg;
                LinearLayout cab = new LinearLayout(this);
                cab.setOrientation(LinearLayout.HORIZONTAL);
                cab.setGravity(Gravity.CENTER_VERTICAL);
                cab.setPadding(Ui.dp(this, 2), Ui.dp(this, 14), 0, Ui.dp(this, 6));
                cab.addView(Ui.text(this, e.appLabel, 13, Ui.TEXT, true));
                TextView p = Ui.mono(this, "  " + e.pkg, 11, Ui.TEXT_3);
                cab.addView(p);
                lista.addView(cab);
            }

            LinearLayout card = Ui.column(this);
            int p = Ui.dp(this, 14);
            card.setPadding(p, Ui.dp(this, 12), p, Ui.dp(this, 12));
            card.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                    Ui.fill(Ui.SURFACE, Ui.dp(this, 16), Ui.STROKE_SOFT, Ui.dp(this, 1)), null));
            card.setClickable(true);
            card.setOnClickListener(v -> menu(e));

            TextView uri = Ui.mono(this, e.uri(), 13, Ui.TEXT);
            card.addView(uri);
            TextView comp = Ui.mono(this, e.component, 10, Ui.TEXT_3);
            comp.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
            card.addView(comp);

            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            chips.setGravity(Gravity.CENTER_VERTICAL);
            chips.addView(chip(e));
            if (e.permission != null && !e.permission.isEmpty()) {
                chips.addView(chipTexto("permission", Ui.WARN, 0x22FFB454));
            }
            if (e.http && BuildCompat.api31()) {
                chips.addView(e.verified
                        ? chipTexto("App Link verified", Ui.GOOD, 0x225AD39A)
                        : chipTexto("App Link unverified", Ui.WARN, 0x22FFB454));
            } else if (e.http) {
                chips.addView(e.autoVerify
                        ? chipTexto("autoVerify", Ui.GOOD, 0x225AD39A)
                        : chipTexto("no autoVerify", Ui.TEXT_2, 0x22A3B4CA));
            }
            if (e.collision) {
                chips.addView(chipTexto(e.owners + " apps claim it", Ui.BAD, 0x22FF6B7A));
            }
            if (e.pathKind != null) {
                chips.addView(chipTexto("match " + e.pathKind, Ui.TEXT_2, 0x22A3B4CA));
            }
            card.addView(chips);

            String[] rv = resolver(e);
            if (!e.http && rv[0] != null) {
                // Quem o sistema escolhe sem setPackage: o alvo ou outro app.
                TextView res = Ui.mono(this, "system routes to " + rv[1] + (rv[0].equals(e.pkg) ? "" : "  (" + rv[0] + ")"), 10,
                        rv[0].equals(e.pkg) ? Ui.TEXT_3 : Ui.BAD);
                res.setPadding(0, Ui.dp(this, 6), 0, 0);
                card.addView(res);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 6);
            lista.addView(card, lp);
            mostradas++;
        }

        if (mostradas == 0) {
            TextView vazio = Ui.text(this, "No deep link matches the filter.", 12, Ui.TEXT_2, false);
            vazio.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), 0, 0);
            lista.addView(vazio);
        } else if (mostradas >= MAX_CARTOES) {
            TextView mais = Ui.text(this, "Showing the first " + MAX_CARTOES + " matches — refine the filter to narrow down.",
                    12, Ui.TEXT_3, false);
            mais.setPadding(Ui.dp(this, 4), Ui.dp(this, 14), 0, 0);
            lista.addView(mais);
        }
    }

    private TextView chip(DeepLinkScanner.Entry e) {
        if (!e.exported) {
            return chipTexto("not exported", Ui.BAD, 0x22FF6B7A);
        }
        return chipTexto("exported", Ui.GOOD, 0x225AD39A);
    }

    private TextView chipTexto(String s, int fg, int bg) {
        TextView t = Ui.text(this, s, 10, fg, true);
        int px = Ui.dp(this, 7);
        t.setPadding(px * 2, px, px * 2, px);
        t.setBackground(Ui.fill(bg, Ui.dp(this, 20), fg & 0x33FFFFFF, Ui.dp(this, 1)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 6);
        t.setLayoutParams(lp);
        return t;
    }

    private void menu(DeepLinkScanner.Entry e) {
        List<String> ops = new ArrayList<>();
        ops.add("Send deep link to the target");
        ops.add("Open as the system routes it (no package)");
        ops.add("Who resolves this link?");
        if (e.http && e.host != null) {
            ops.add("Render in the kit WebView");
        }
        if (!e.http) {
            ops.add("Use as WebView-probe URI template");
        }
        final String[] arr = ops.toArray(new String[0]);
        Ui.sheet(this, e.uri(), arr, which -> {
            String op = arr[which];
            if (op.startsWith("Send")) {
                disparar(e);
            } else if (op.startsWith("Open as")) {
                dispararSemPacote(e);
            } else if (op.startsWith("Who")) {
                mostrarResolvedores(e);
            } else if (op.startsWith("Render")) {
                Intent i = new Intent(this, RendererActivity.class);
                i.putExtra("url", e.uri());
                startActivity(i);
            } else {
                abrirSonda(e);
            }
        });
    }

    /** Quem o sistema escolheria sem setPackage (MATCH_DEFAULT_ONLY, como o startActivity). */
    private String[] resolver(DeepLinkScanner.Entry e) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(e.uri()));
            i.setPackage(null);
            List<String> cats = new ArrayList<>(e.categories);
            if (cats.isEmpty()) {
                cats.add(Intent.CATEGORY_DEFAULT);
            }
            for (String c : cats) {
                i.addCategory(c);
            }
            android.content.pm.ResolveInfo ri =
                    getPackageManager().resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null || ri.activityInfo == null) {
                return new String[]{null, "(no app resolves it)"};
            }
            return new String[]{ri.activityInfo.packageName, String.valueOf(ri.loadLabel(getPackageManager()))};
        } catch (Throwable t) {
            return new String[]{null, "(error: " + t + ")"};
        }
    }

    private void mostrarResolvedores(DeepLinkScanner.Entry e) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(e.uri()));
        i.setPackage(null);
        List<String> cats = new ArrayList<>(e.categories);
        if (cats.isEmpty()) {
            cats.add(Intent.CATEGORY_DEFAULT);
        }
        for (String c : cats) {
            i.addCategory(c);
        }
        List<android.content.pm.ResolveInfo> rl;
        try {
            rl = getPackageManager().queryIntentActivities(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        } catch (Throwable t) {
            aviso("resolve failed: " + t);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("URI: ").append(e.uri()).append("\n\n");
        if (rl == null || rl.isEmpty()) {
            sb.append("No app resolves this URI on this device.");
        } else {
            sb.append(rl.size()).append(" app(s) would handle it")
                    .append(rl.size() > 1 ? " — the system shows a chooser unless a default is set." : ".")
                    .append("\n\n");
            for (android.content.pm.ResolveInfo ri : rl) {
                sb.append("· ").append(ri.loadLabel(getPackageManager()))
                        .append("  (").append(ri.activityInfo.packageName).append(")\n")
                        .append("    ").append(ri.activityInfo.name)
                        .append(ri.activityInfo.packageName.equals(e.pkg) ? "   ← the entry" : "")
                        .append("\n");
            }
            String[] rv = resolver(e);
            sb.append("\nSystem would route to: ").append(rv[1]).append(rv[0] == null ? "" : " (" + rv[0] + ")");
        }
        aviso(sb.toString());
    }

    private void dispararSemPacote(DeepLinkScanner.Entry e) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(e.uri()));
        List<String> cats = new ArrayList<>(e.categories);
        if (cats.isEmpty()) {
            cats.add(Intent.CATEGORY_DEFAULT);
        }
        for (String c : cats) {
            i.addCategory(c);
        }
        try {
            startActivity(i);
            Log.i(TAG, "sent (no package) " + e.uri() + " cats=" + cats);
        } catch (ActivityNotFoundException ex) {
            aviso("No app resolves " + e.uri() + " with categories " + cats + ".\n\n" + ex);
        } catch (Throwable t) {
            aviso("Could not send " + e.uri() + ":\n" + t);
        }
    }

    private void abrirSonda(DeepLinkScanner.Entry e) {
        Intent i = new Intent(this, WebViewProbeActivity.class);
        i.putExtra("uri", e.uri());
        ArrayList<String> cats = new ArrayList<>(e.categories);
        i.putStringArrayListExtra("cats", cats);
        i.putExtra("pkg", e.pkg);
        startActivity(i);
    }

    private void disparar(DeepLinkScanner.Entry e) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(e.uri()));
        i.setPackage(e.pkg);
        for (String c : e.categories) {
            i.addCategory(c);
        }
        try {
            startActivity(i);
            Log.i(TAG, "sent " + e.uri() + " to " + e.pkg + " component=" + e.component + " cats=" + e.categories);
        } catch (ActivityNotFoundException ex) {
            aviso("Nothing in " + e.pkg + " matched " + e.uri() + " with its declared categories "
                    + e.categories + ".\n\n" + ex);
        } catch (Throwable t) {
            aviso("Could not send " + e.uri() + ":\n" + t);
        }
    }

    private void aviso(String s) {
        new AlertDialog.Builder(this)
                .setTitle("Deep link")
                .setMessage(s)
                .setPositiveButton("OK", null)
                .show();
    }

    static final class BuildCompat {
        static boolean api31() {
            return android.os.Build.VERSION.SDK_INT >= 31;
        }
    }
}
