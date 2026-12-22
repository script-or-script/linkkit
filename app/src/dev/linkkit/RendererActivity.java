package dev.linkkit;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Vetor 3 — renderer de WebView do kit.
 *
 * Carrega uma URL do alvo dentro da WebView do proprio kit e mede duas coisas
 * que nao dependem do app do alvo:
 *  - o conteudo do alvo aceita ser incorporado por outro app (sem validacao
 *    de origem, assinatura ou atestacao no servidor); e
 *  - se a pagina redireciona para um esquema customizado (callback OAuth,
 *    magic link), esse retorno chega aqui — o kit captura o redirect em vez
 *    de entrega-lo ao app oficial.
 *
 * Tambem anota o erro de console JS: se a pagina chama um bridge que so'
 * existe no app oficial, o console dela mostra "undefined" e o kit registra.
 */
public class RendererActivity extends Activity {

    private static final String TAG = "POC-RENDER";

    private WebView web;
    private EditText urlView;
    private LinearLayout logBox;
    private TextView logVazio;
    private TextView jsBtn;
    private ScrollView logScroll;
    private TextView logPeek;
    private TextView logToggle;
    private TextView logCount;
    private boolean logAberto = false;
    private int eventos = 0;
    private final SimpleDateFormat hora = new SimpleDateFormat("HH:mm:ss", Locale.US);
    private boolean jsEnabled = true;
    private int linhas = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout raiz = Ui.column(this);
        raiz.setBackground(Ui.screenBg());
        int pad = Ui.dp(this, 16);
        raiz.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 14));

        raiz.addView(Ui.topBar(this, "WebView renderer", "kit loads the target's URL, captures callbacks"));

        EditText url = Ui.input(this, "https://…  or  myapp://callback?code=…", true, true);
        urlView = url;
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.topMargin = Ui.dp(this, 14);
        raiz.addView(url, ulp);

        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(this, 10);
        linha.setLayoutParams(llp);

        TextView load = Ui.primary(this, "Load", this::carregar);
        linha.addView(load, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        jsBtn = Ui.secondary(this, "JS · on", this::alternarJs);
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        jlp.leftMargin = Ui.dp(this, 8);
        linha.addView(jsBtn, jlp);
        raiz.addView(linha);

        // ---- faixa de log: recolhida por padrao, mostra so' o ultimo evento.
        // O toque na faixa expande o log completo; recolher devolve a altura ao
        // WebView, que e' a area onde o testador interage com a pagina. ----
        LinearLayout cabec = new LinearLayout(this);
        cabec.setOrientation(LinearLayout.HORIZONTAL);
        cabec.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        clp.topMargin = Ui.dp(this, 10);
        cabec.setLayoutParams(clp);
        cabec.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 10), 0);
        cabec.setBackground(Ui.pressable(this, Ui.SURFACE, Ui.dp(this, 12), Ui.STROKE_SOFT, Ui.dp(this, 1)));
        cabec.setClickable(true);
        cabec.setOnClickListener(v -> alternarLog());

        logToggle = Ui.mono(this, "\u25B8 log", 11, Ui.TEXT_2);
        logToggle.setTypeface(Typeface.DEFAULT_BOLD);
        cabec.addView(logToggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        logCount = Ui.mono(this, "", 10, Ui.TEXT_3);
        logCount.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        cabec.addView(logCount, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        logPeek = Ui.mono(this, "no events yet — load a URL", 10, Ui.TEXT_3);
        logPeek.setSingleLine(true);
        logPeek.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cabec.addView(logPeek, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        raiz.addView(cabec);

        // painel completo (so' aparece quando expandido)
        logScroll = new ScrollView(this);
        logScroll.setBackground(Ui.fill(Ui.SURFACE, Ui.dp(this, 12), Ui.STROKE_SOFT, Ui.dp(this, 1)));
        logScroll.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        logScroll.setVerticalScrollBarEnabled(false);

        logVazio = Ui.mono(this, "no events yet — load a URL", 11, Ui.TEXT_3);
        logBox = Ui.column(this);
        logBox.addView(logVazio);
        logScroll.addView(logBox);

        LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 190));
        lslp.topMargin = Ui.dp(this, 8);
        raiz.addView(logScroll, lslp);
        logScroll.setVisibility(android.view.View.GONE);

        // ---- WebView ----
        web = new WebView(this);
        web.setBackgroundColor(Ui.SURFACE);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(jsEnabled);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return shouldOverride(request.getUrl().toString());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return shouldOverride(url);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                anotar("START", url, Ui.TEXT_2);
                if (url != null && !(url.startsWith("http://") || url.startsWith("https://"))) {
                    return;
                }
                // Redirect chain (API 21+): every hop the WebView followed.
                view.postDelayed(() -> {
                    try {
                        android.webkit.WebBackForwardList bl = view.copyBackForwardList();
                        if (bl != null && bl.getSize() > 1) {
                            StringBuilder sb = new StringBuilder();
                            for (int i = 0; i < bl.getSize(); i++) {
                                if (i > 0) {
                                    sb.append(" → ");
                                }
                                sb.append(bl.getItemAtIndex(i).getUrl());
                            }
                            anotar("HISTORY", sb.toString(), Ui.TEXT_3);
                        }
                    } catch (Throwable ignored) {
                    }
                }, 1200);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                anotar("FINISH", url, Ui.TEXT_2);
                if (url != null && !(url.startsWith("http://") || url.startsWith("https://"))) {
                    return;
                }
                web.evaluateJavascript(
                        "(function(){try{var o={title:document.title,ua:navigator.userAgent.length,"
                                + "ready:document.readyState,cookie:document.cookie||'',ls:[]};"
                                + "try{for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);"
                                + "o.ls.push(k+'='+localStorage.getItem(k));}}catch(e){}"
                                + "return JSON.stringify(o);}catch(e){return 'err:'+e;}})()",
                        value -> {
                            anotar("PAGE", valorResumo(value), Ui.TEXT_2);
                            mostrarSessao(url, value);
                        });
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                anotar("ERROR", request.getUrl() + " — " + error.getDescription(), Ui.BAD);
            }

            @Override
            @SuppressWarnings("deprecation")
            public void onReceivedError(WebView view, int code, String desc, String failingUrl) {
                anotar("ERROR", failingUrl + " — " + desc + " (" + code + ")", Ui.BAD);
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame()) {
                    anotar("HTTP", response.getStatusCode() + " " + response.getReasonPhrase() + " " + request.getUrl(), Ui.WARN);
                }
            }

            @Override
            public void onReceivedSslError(WebView view, android.webkit.SslErrorHandler handler, android.net.http.SslError error) {
                anotar("SSL", error.getUrl() + " — " + error.getPrimaryError() + " (cancelled)", Ui.BAD);
                handler.cancel();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                String msg = m.message();
                if (msg != null && (msg.contains("undefined") || msg.contains("not a function") || msg.contains("is not defined"))) {
                    anotar("CONSOLE*", m.messageLevel() + " " + msg + "  (" + m.sourceId() + ":" + m.lineNumber() + ")", Ui.WARN);
                } else {
                    anotar("CONSOLE", m.messageLevel() + " " + msg, Ui.TEXT_3);
                }
                return true;
            }
        });

        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        wlp.topMargin = Ui.dp(this, 12);
        raiz.addView(web, wlp);

        setContentView(raiz);

        String u = getIntent().getStringExtra("url");
        if (u != null && !u.isEmpty()) {
            urlView.setText(u);
            carregar();
        }
    }

    /**
     * http/https carregam na propria WebView. Qualquer outro esquema e'
     * um callback (ou deep link): o kit registra e impede a navegacao — quer
     * dizer que o retorno chegaria ao app que esta renderizando, nao ao alvo.
     */
    private boolean shouldOverride(String url) {
        if (url == null) {
            return false;
        }
        String low = url.toLowerCase(Locale.US);
        boolean http = low.startsWith("http://") || low.startsWith("https://");
        if (http) {
            return false;
        }
        if (low.startsWith("about:") || low.startsWith("data:") || low.startsWith("javascript:")) {
            return false;
        }
        Log.i(TAG, "CALLBACK " + url);
        anotar("CALLBACK", url, Ui.ACCENT);
        return true;
    }

    /** Resumo do JSON do evaluateJavascript sem quebrar a linha do log. */
    private String valorResumo(String value) {
        if (value == null) {
            return "(null)";
        }
        String v = value;
        if (v.length() > 2 && v.startsWith("\"") && v.endsWith("\"")) {
            v = v.substring(1, v.length() - 1).replace("\\\"", "\"");
        }
        return v;
    }

    /** Mostra o que a sessao da WebView guardou para o dominio: cookie[] da CookieManager e localStorage. */
    private void mostrarSessao(String url, String value) {
        try {
            android.webkit.CookieManager cm = android.webkit.CookieManager.getInstance();
            String host = Uri.parse(url).getHost();
            String cookies = cm.getCookie(url);
            anotar("COOKIES", cookies == null || cookies.isEmpty() ? "(none for " + host + ")" : cookies, cookies == null || cookies.isEmpty() ? Ui.TEXT_3 : Ui.WARN);
        } catch (Throwable t) {
            anotar("COOKIES", "error: " + t, Ui.BAD);
        }
        try {
            String v = valorResumo(value);
            int i = v.indexOf("\"ls\":");
            if (i >= 0) {
                int s = v.indexOf('[', i);
                int e = v.indexOf(']', s);
                if (s >= 0 && e > s) {
                    String ls = v.substring(s + 1, e);
                    anotar("STORAGE", "localStorage " + (ls.isEmpty() ? "(empty)" : ls), ls.isEmpty() ? Ui.TEXT_3 : Ui.WARN);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void carregar() {
        String u = urlView.getText().toString().trim();
        if (u.isEmpty()) {
            return;
        }
        if (!u.contains("://")) {
            u = "https://" + u;
        }
        anotar("LOAD", u, Ui.TEXT);
        Log.i(TAG, "load " + u);
        web.loadUrl(u);
    }

    private void alternarJs() {
        jsEnabled = !jsEnabled;
        if (web != null) {
            web.getSettings().setJavaScriptEnabled(jsEnabled);
        }
        jsBtn.setText(jsEnabled ? "JS · on" : "JS · off");
    }

    /** Expande/recolhe o painel de log. Recolhido, o WebView ganha a altura. */
    private void alternarLog() {
        logAberto = !logAberto;
        logScroll.setVisibility(logAberto ? android.view.View.VISIBLE : android.view.View.GONE);
        logToggle.setText(logAberto ? "\u25BE log" : "\u25B8 log");
        if (logAberto) {
            try {
                logScroll.post(() -> logScroll.fullScroll(android.view.View.FOCUS_DOWN));
            } catch (Throwable ignored) {
            }
        }
    }

    private void anotar(final String chave, final String valor, int cor) {
        if (logVazio.getVisibility() == android.view.View.VISIBLE) {
            logVazio.setVisibility(android.view.View.GONE);
        }
        if (linhas >= 60) {
            logBox.removeViewAt(1);
        } else {
            linhas++;
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));

        TextView k = Ui.mono(this, chave, 10, cor);
        k.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(k, new LinearLayout.LayoutParams(Ui.dp(this, 80), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView v = Ui.mono(this, hora.format(new Date()) + "  " + valor, 10, Ui.TEXT);
        v.setLineSpacing(Ui.dp(this, 1), 1f);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        logBox.addView(row);
        Log.i(TAG, chave + " " + valor);

        // linha recolhida: ultimo evento (chave + primeiros caracteres do valor)
        eventos++;
        logCount.setText(eventos + " ev");
        String resumo = valor == null ? "" : valor.replace('\n', ' ');
        if (resumo.length() > 80) {
            resumo = resumo.substring(0, 79) + "\u2026";
        }
        logPeek.setText(chave + "  " + resumo);
        logPeek.setTextColor(cor);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }
}
