package dev.linkkit;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.PersistableBundle;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Vetor 4 — clipboard.
 *
 * Le o clip atual (o teste e' feito com o kit em primeiro plano, porque desde
 * o Android 10 so' o app em foco le o clipboard). O que importa para o alvo:
 * ele copia segredo para o clipboard? e marca o clip como sensivel
 * (ClipDescription.EXTRA_IS_SENSITIVE, API 33+)?
 *
 * Nao e' um vetor forte: a plataforma ja limita a leitura a app em foco. E'
 * um registro do que o alvo deixa para tras — e a inscricao existe porque o
 * MASWE-0030 cobre exatamente isso (ainda sem teste MASTG para Android).
 */
public class ClipboardActivity extends Activity {

    private static final String TAG = "POC-CLIP";
    private LinearLayout resultado;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.screenBg());
        scroll.setFillViewport(true);

        LinearLayout raiz = Ui.column(this);
        int pad = Ui.dp(this, 16);
        raiz.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 28));

        raiz.addView(Ui.topBar(this, "Clipboard", "what the target left on the clipboard"));

        LinearLayout botoes = new LinearLayout(this);
        botoes.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 16);
        botoes.setLayoutParams(blp);

        TextView ler = Ui.primary(this, "Read clipboard", this::ler);
        botoes.addView(ler, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView teste = Ui.secondary(this, "Write test clip", this::escreverTeste);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(this, 8);
        botoes.addView(teste, tlp);
        raiz.addView(botoes);

        TextView dica = Ui.text(this, "Copy a code inside the target, bring LINK KIT to the front and read the clip. "
                + "On Android 13+ the kit also reports whether the target marked the clip sensitive.", 12, Ui.TEXT_2, false);
        dica.setLineSpacing(Ui.dp(this, 2), 1f);
        dica.setPadding(0, Ui.dp(this, 12), 0, 0);
        raiz.addView(dica);

        resultado = Ui.column(this);
        raiz.addView(resultado);

        scroll.addView(raiz);
        setContentView(scroll);

        vazio();
    }

    private void vazio() {
        resultado.removeAllViews();
        LinearLayout card = Ui.card(this, Ui.SURFACE, Ui.STROKE_SOFT);
        card.addView(Ui.mono(this, "nothing read yet", 12, Ui.TEXT_3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 18);
        resultado.addView(card, lp);
    }

    private void escreverTeste() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            return;
        }
        ClipData c = ClipData.newPlainText("LINK KIT self-test", "LINK-KIT self-test clip 0123456789");
        if (Build.VERSION.SDK_INT >= 33) {
            // Same flag a careful app sets on a secret: the clip is marked
            // sensitive through EXTRA_IS_SENSITIVE.
            PersistableBundle ex = new PersistableBundle();
            ex.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            c.getDescription().setExtras(ex);
        }
        cm.setPrimaryClip(c);
        toast("test clip written — now tap Read clipboard");
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void ler() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null) {
            resultado.removeAllViews();
            LinearLayout card = Ui.card(this, Ui.SURFACE, Ui.STROKE_SOFT);
            card.addView(Ui.mono(this, "clipboard is empty", 12, Ui.TEXT_2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 18);
            resultado.addView(card, lp);
            Log.i(TAG, "empty");
            return;
        }
        ClipData clip = cm.getPrimaryClip();
        ClipDescription d = clip.getDescription();
        resultado.removeAllViews();

        LinearLayout card = Ui.card(this, Ui.SURFACE, Ui.STROKE_SOFT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 18);
        resultado.addView(card, lp);

        card.addView(Ui.caption(this, "label"));
        card.addView(Ui.text(this, d.getLabel() == null ? "(none)" : d.getLabel().toString(), 14, Ui.TEXT, true));

        StringBuilder mt = new StringBuilder();
        for (int i = 0; i < d.getMimeTypeCount(); i++) {
            if (i > 0) {
                mt.append("  ");
            }
            mt.append(d.getMimeType(i));
        }
        TextView mime = Ui.mono(this, mt.toString(), 11, Ui.TEXT_3);
        mime.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        card.addView(mime);

        if (Build.VERSION.SDK_INT >= 33) {
            Boolean sens = null;
            try {
                PersistableBundle ex = d.getExtras();
                if (ex != null && ex.containsKey(ClipDescription.EXTRA_IS_SENSITIVE)) {
                    sens = ex.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE);
                }
            } catch (Throwable ignored) {
            }
            if (sens == null) {
                card.addView(Ui.chip(this, "sensitive: not set", Ui.TEXT_2, 0x22A3B4CA));
            } else if (sens) {
                card.addView(Ui.chip(this, "sensitive: true  ·  EXTRA_IS_SENSITIVE", Ui.GOOD, 0x225AD39A));
            } else {
                card.addView(Ui.chip(this, "sensitive: false", Ui.WARN, 0x22FFB454));
            }
        } else {
            card.addView(Ui.chip(this, "sensitive: n/a below API 33", Ui.TEXT_2, 0x22A3B4CA));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("label: ").append(d.getLabel() == null ? "(none)" : d.getLabel())
                .append(" mime types:").append(mt).append(" items: ").append(clip.getItemCount());

        for (int i = 0; i < clip.getItemCount(); i++) {
            ClipData.Item it = clip.getItemAt(i);
            LinearLayout item = Ui.card(this, Ui.SURFACE_2, Ui.STROKE_SOFT);
            item.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            item.addView(Ui.caption(this, "item " + (i + 1)));
            CharSequence txt = it.getText();
            if (txt != null) {
                TextView t = Ui.mono(this, txt.toString(), 13, Ui.TEXT);
                t.setPadding(0, Ui.dp(this, 6), 0, 0);
                t.setLineSpacing(Ui.dp(this, 2), 1f);
                item.addView(t);
                sb.append(" text: ").append(txt);
            }
            if (it.getHtmlText() != null) {
                item.addView(Ui.mono(this, "html: " + it.getHtmlText(), 10, Ui.TEXT_3));
            }
            if (it.getUri() != null) {
                item.addView(Ui.mono(this, "uri: " + it.getUri(), 11, Ui.ACCENT));
            }
            if (it.getIntent() != null) {
                item.addView(Ui.mono(this, "intent: " + it.getIntent(), 10, Ui.TEXT_3));
            }
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = Ui.dp(this, 10);
            resultado.addView(item, ilp);
        }
        Log.i(TAG, "clip: " + sb.toString());
    }
}
