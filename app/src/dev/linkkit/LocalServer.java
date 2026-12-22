package dev.linkkit;

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;

/**
 * Servidor HTTP de loopback que entrega a pagina canaria ao WebView do alvo.
 *
 * Escuta so' em 127.0.0.1 (nada sai do aparelho, nada entra). A pagina carrega
 * /hit?ev=... em cada probe; o hit fica guardado em memoria e o Log sai por
 * POC-WEBVIEW.
 *
 * Quando recebe um keystore PKCS12 (asset selfsigned.p12, CN=127.0.0.1), sobe
 * tambem a mesma pagina em HTTPS com certificado autoassinado. E' o que testa
 * o tratamento de erro de TLS do alvo (MASTG-TEST-0284 / MASWE-0027): um
 * WebView que chama SslErrorHandler.proceed() carrega a pagina mesmo assim e
 * dispara o hit; um que cancela nao dispara nada.
 */
public final class LocalServer {

    private static final String TAG = "POC-WEBVIEW";
    public static final int FIRST_PORT = 8099;
    public static final int FIRST_TLS_PORT = 8443;
    private static final String KS_PASS = "linkkit";

    public static final class Hit {
        public final long when;
        public final String method;
        public final String target;
        public final String query;
        public final String ua;
        public final String referer;
        public final boolean tls;

        Hit(long when, String method, String target, String query, String ua, String referer, boolean tls) {
            this.when = when;
            this.method = method;
            this.target = target;
            this.query = query;
            this.ua = ua;
            this.referer = referer;
            this.tls = tls;
        }
    }

    public interface Listener {
        void onHit(Hit h);
    }

    private final byte[] html;
    private ServerSocket socket;
    private ServerSocket tlsSocket;
    private Thread thread;
    private Thread tlsThread;
    private volatile boolean running;
    private volatile Listener listener;
    public final List<Hit> hits = Collections.synchronizedList(new ArrayList<Hit>());
    public int port;
    public int tlsPort;

    public LocalServer(String html) {
        this.html = html.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isRunning() {
        return running;
    }

    public int start(Listener l) throws IOException {
        this.listener = l;
        IOException last = null;
        for (int p = FIRST_PORT; p < FIRST_PORT + 12; p++) {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), p), 8);
                socket = s;
                port = p;
                break;
            } catch (IOException e) {
                last = e;
            }
        }
        if (socket == null) {
            throw last != null ? last : new IOException("no free loopback port");
        }
        running = true;
        thread = new Thread(() -> loop(socket, false), "linkkit-http");
        thread.setDaemon(true);
        thread.start();
        Log.i(TAG, "loopback server on 127.0.0.1:" + port);
        return port;
    }

    /** So' HTTPS: mesmo canario com certificado autoassinado para 127.0.0.1. */
    public int startTls(InputStream p12, Listener l) throws Exception {
        this.listener = l;
        KeyStore ks = KeyStore.getInstance("PKCS12");
        ks.load(p12, KS_PASS.toCharArray());
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, KS_PASS.toCharArray());
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), null, null);
        IOException last = null;
        for (int p = FIRST_TLS_PORT; p < FIRST_TLS_PORT + 12; p++) {
            try {
                SSLServerSocket s = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), p), 8);
                tlsSocket = s;
                tlsPort = p;
                break;
            } catch (IOException e) {
                last = e;
            }
        }
        if (tlsSocket == null) {
            throw last != null ? last : new IOException("no free loopback TLS port");
        }
        running = true;
        tlsThread = new Thread(() -> loop(tlsSocket, true), "linkkit-https");
        tlsThread.setDaemon(true);
        tlsThread.start();
        Log.i(TAG, "loopback TLS server on 127.0.0.1:" + tlsPort);
        return tlsPort;
    }

    public void stop() {
        running = false;
        listener = null;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            socket = null;
        }
        if (tlsSocket != null) {
            try {
                tlsSocket.close();
            } catch (IOException ignored) {
            }
            tlsSocket = null;
        }
    }

    public String url() {
        return "http://127.0.0.1:" + port + "/canary";
    }

    /** URL do canario em HTTPS com certificado autoassinado (se o TLS subiu). */
    public String tlsUrl() {
        return tlsPort > 0 ? "https://127.0.0.1:" + tlsPort + "/canary" : null;
    }

    /** Base do servidor (sem caminho) — usada pelos payloads de esquema. */
    public String origin() {
        return "http://127.0.0.1:" + port;
    }

    /** Beacon que o payload de esquema dispara quando executa. */
    public String beacon(String kind) {
        return origin() + "/hit?ev=schema&d=" + kind;
    }

    public void clear() {
        hits.clear();
    }

    private void loop(ServerSocket ss, boolean tls) {
        while (running) {
            try (Socket c = ss.accept()) {
                c.setSoTimeout(3000);
                handle(c, tls);
            } catch (IOException e) {
                if (running) {
                    Log.w(TAG, "accept: " + e);
                }
            }
        }
    }

    private void handle(Socket c, boolean tls) throws IOException {
        c.setSoTimeout(3000);
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
        String first = r.readLine();
        if (first == null) {
            return;
        }
        String ua = "";
        String referer = "";
        String line;
        while ((line = r.readLine()) != null && !line.isEmpty()) {
            int k = line.indexOf(':');
            if (k > 0) {
                String h = line.substring(0, k).trim().toLowerCase();
                String v = line.substring(k + 1).trim();
                if (h.equals("user-agent")) {
                    ua = v;
                } else if (h.equals("referer")) {
                    referer = v;
                }
            }
        }
        String[] parts = first.split(" ");
        String method = parts.length > 0 ? parts[0] : "";
        String target = parts.length > 1 ? parts[1] : "/";
        String path = target;
        String query = "";
        int q = target.indexOf('?');
        if (q >= 0) {
            path = target.substring(0, q);
            query = target.substring(q + 1);
        }
        OutputStream out = c.getOutputStream();
        if (path.equals("/") || path.equals("/canary")) {
            String hdr = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Cache-Control: no-store\r\nContent-Length: " + html.length
                    + "\r\nConnection: close\r\n\r\n";
            out.write(hdr.getBytes(StandardCharsets.UTF_8));
            out.write(html);
        } else if (path.equals("/hit")) {
            Hit h = new Hit(System.currentTimeMillis(), method, target, query, ua, referer, tls);
            hits.add(h);
            Log.i(TAG, "hit " + (tls ? "[tls] " : "") + query + " ua=" + ua);
            Listener l = listener;
            if (l != null) {
                l.onHit(h);
            }
            out.write(("HTTP/1.1 204 No Content\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
        } else if (path.equals("/favicon.ico")) {
            out.write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        } else {
            out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\nContent-Length: 0\r\n\r\n"
                    .getBytes(StandardCharsets.UTF_8));
        }
        out.flush();
    }
}
