package dev.linkkit;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Enumera deep links de todos os apps instalados.
 *
 * Fonte: o AndroidManifest.xml binario de cada APK (AxmParser), porque o
 * PackageManager nao entrega os filtros de outro pacote. Sao coletados apenas
 * componentes com um intent-filter que aceita ACTION_VIEW e um <data>: o
 * filtro declara esquemas, hosts e paths em elementos <data> separados, e o
 * sistema os combina — aqui a combinacao e' refeita (esquema x host x path).
 *
 * Filtros que so' declaram http/https/content/file sem host nem path (o que
 * qualquer navegador registra) sao descartados: nao sao deep links de app.
 *
 * Cada entrada anota: exported efetivo, permissao exigida, categorias
 * declaradas (para o disparo casar com o filtro), autoVerify e — em Android
 * 12+ — se o App Link http/https esta verificado pelo sistema. Um esquema
 * customizado reivindicado por mais de um app e' marcado como colisao.
 */
public final class DeepLinkScanner {

    private static final Set<String> GENERIC = new HashSet<>();

    static {
        GENERIC.add("http");
        GENERIC.add("https");
        GENERIC.add("content");
        GENERIC.add("file");
        GENERIC.add("android.resource");
        GENERIC.add("javascript");
        GENERIC.add("data");
        GENERIC.add("blob");
    }

    public static final class Entry {
        public String pkg;
        public String appLabel;
        public String component;
        public String scheme;
        public String host;
        public String port;
        public String path;
        public String pathKind;
        public String mime;
        public String permission;
        public boolean exported = true;
        public boolean autoVerify;
        public boolean verified;
        public boolean http;
        public boolean collision;
        public int owners = 1;
        public List<String> categories = new ArrayList<>();
        public String action = "android.intent.action.VIEW";

        public String uri() {
            StringBuilder sb = new StringBuilder(scheme).append(':');
            if (host != null) {
                sb.append("//").append(host);
                if (port != null) {
                    sb.append(':').append(port);
                }
            } else {
                sb.append("//");
            }
            if (path != null) {
                if (host != null || path.startsWith("/")) {
                    sb.append(path);
                } else {
                    sb.append('/').append(path);
                }
            }
            return sb.toString();
        }

        public String flags() {
            StringBuilder sb = new StringBuilder();
            sb.append(exported ? "exported" : "not exported");
            if (permission != null && !permission.isEmpty()) {
                sb.append(" · permission ").append(permission);
            }
            if (http) {
                if (Build.VERSION.SDK_INT >= 31) {
                    sb.append(verified ? " · App Link verified" : " · App Link NOT verified");
                } else {
                    sb.append(autoVerify ? " · autoVerify" : " · no autoVerify");
                }
            }
            if (collision) {
                sb.append(" · ").append(owners).append(" apps claim this scheme");
            }
            if (pathKind != null) {
                sb.append(" · match ").append(pathKind);
            }
            return sb.toString();
        }
    }

    public static final class Result {
        public final List<Entry> entries = new ArrayList<>();
        public int packages;
        public int parsed;
        public int failed;
        public int withLinks;
    }

    private DeepLinkScanner() {
    }

    public static Result scan(Context ctx) {
        final Result r = new Result();
        PackageManager pm = ctx.getPackageManager();
        List<ApplicationInfo> apps;
        try {
            apps = pm.getInstalledApplications(0);
        } catch (Throwable t) {
            return r;
        }
        Collections.sort(apps, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(
                String.valueOf(a.loadLabel(pm)), String.valueOf(b.loadLabel(pm))));

        // pkg/component/scheme/host/port/path -> entry (dedupe)
        Map<String, Entry> uniq = new LinkedHashMap<>();
        Set<String> pkgsWithLinks = new HashSet<>();

        for (ApplicationInfo ai : apps) {
            r.packages++;
            String apk = ai.sourceDir;
            if (apk == null) {
                r.failed++;
                continue;
            }
            AxmParser.Node root;
            try {
                root = AxmParser.parseApkManifest(apk);
            } catch (Throwable t) {
                r.failed++;
                continue;
            }
            if (root == null) {
                r.failed++;
                continue;
            }
            r.parsed++;
            String label = String.valueOf(ai.loadLabel(pm));
            String pkg = ai.packageName;

            for (AxmParser.Node app : root.kids("application")) {
                for (AxmParser.Node comp : app.children) {
                    boolean act = "activity".equals(comp.tag);
                    boolean alias = "activity-alias".equals(comp.tag);
                    if (!act && !alias) {
                        continue;
                    }
                    String cname = comp.attr("name");
                    if (alias) {
                        String tgt = comp.attr("targetActivity");
                        if (tgt != null && !tgt.isEmpty()) {
                            cname = tgt;
                        }
                    }
                    if (cname == null || cname.isEmpty()) {
                        continue;
                    }
                    cname = resolveName(pkg, cname);
                    String exportedAttr = comp.attr("exported");
                    String perm = comp.attr("permission");

                    for (AxmParser.Node f : comp.kids("intent-filter")) {
                        boolean view = false;
                        for (AxmParser.Node a : f.kids("action")) {
                            if ("android.intent.action.VIEW".equals(a.attr("name"))) {
                                view = true;
                            }
                        }
                        if (!view) {
                            continue;
                        }
                        List<String> cats = new ArrayList<>();
                        for (AxmParser.Node c : f.kids("category")) {
                            String cn = c.attr("name");
                            if (cn != null) {
                                cats.add(cn);
                            }
                        }
                        boolean av = "true".equals(f.attr("autoVerify"));

                        // Esquemas, hosts e paths combinam entre si (mutually between elements).
                        Set<String> schemes = new LinkedHashSet<>();
                        Map<String, String> hosts = new LinkedHashMap<>(); // "host|port" -> host
                        Map<String, String> ports = new HashMap<>();
                        Map<String, String> paths = new LinkedHashMap<>(); // value -> kind
                        for (AxmParser.Node d : f.kids("data")) {
                            String s = d.attr("scheme");
                            if (s != null && !s.isEmpty()) {
                                schemes.add(s);
                            }
                            String h = d.attr("host");
                            if (h != null && !h.isEmpty()) {
                                String p = d.attr("port");
                                String key = h + "|" + (p == null ? "" : p);
                                hosts.put(key, h);
                                if (p != null) {
                                    ports.put(key, p);
                                }
                            }
                            addPath(paths, d.attr("path"), "path");
                            addPath(paths, d.attr("pathPrefix"), "prefix");
                            addPath(paths, d.attr("pathPattern"), "pattern");
                            addPath(paths, d.attr("pathSuffix"), "suffix");
                        }
                        if (schemes.isEmpty()) {
                            continue;
                        }
                        for (String scheme : schemes) {
                            boolean genericScheme = GENERIC.contains(scheme);
                            if (hosts.isEmpty() && paths.isEmpty()) {
                                // Registro de esquema so': navegador marca http/https, e
                                // content/file sao URIs internas. Nao e' deep link de app.
                                if (genericScheme) {
                                    continue;
                                }
                                put(uniq, r, pkgsWithLinks, pkg, label, cname, scheme, null, null, null,
                                        null, perm, exportedAttr, av, cats);
                            } else if (hosts.isEmpty()) {
                                for (Map.Entry<String, String> pa : paths.entrySet()) {
                                    put(uniq, r, pkgsWithLinks, pkg, label, cname, scheme, null, null,
                                            pa.getKey(), pa.getValue(), perm, exportedAttr, av, cats);
                                }
                            } else {
                                for (Map.Entry<String, String> he : hosts.entrySet()) {
                                    String host = he.getValue();
                                    String port = ports.get(he.getKey());
                                    if (paths.isEmpty()) {
                                        put(uniq, r, pkgsWithLinks, pkg, label, cname, scheme, host, port,
                                                null, null, perm, exportedAttr, av, cats);
                                    } else {
                                        for (Map.Entry<String, String> pa : paths.entrySet()) {
                                            put(uniq, r, pkgsWithLinks, pkg, label, cname, scheme, host, port,
                                                    pa.getKey(), pa.getValue(), perm, exportedAttr, av, cats);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        r.entries.addAll(uniq.values());
        r.withLinks = pkgsWithLinks.size();

        // Colisao: esquema customizado (nao http/https) com mesmo host declarado
        // por mais de um pacote.
        Map<String, Set<String>> ownersByScheme = new HashMap<>();
        for (Entry e : r.entries) {
            if (e.http) {
                continue;
            }
            String key = e.scheme + "|" + (e.host == null ? "" : e.host);
            Set<String> s = ownersByScheme.get(key);
            if (s == null) {
                s = new HashSet<>();
                ownersByScheme.put(key, s);
            }
            s.add(e.pkg);
        }
        for (Entry e : r.entries) {
            if (e.http) {
                continue;
            }
            String key = e.scheme + "|" + (e.host == null ? "" : e.host);
            Set<String> s = ownersByScheme.get(key);
            int n = s == null ? 1 : s.size();
            e.owners = n;
            e.collision = n > 1;
        }

        if (Build.VERSION.SDK_INT >= 31) {
            markVerified(ctx, r.entries);
        }
        return r;
    }

    private static void put(Map<String, Entry> uniq, Result r, Set<String> pkgsWithLinks,
                            String pkg, String label, String cname, String scheme,
                            String host, String port, String path, String pathKind,
                            String perm, String exportedAttr, boolean av, List<String> cats) {
        String key = pkg + "|" + cname + "|" + scheme + "|" + host + "|" + port + "|" + path;
        if (uniq.containsKey(key)) {
            return;
        }
        Entry e = new Entry();
        e.pkg = pkg;
        e.appLabel = label;
        e.component = cname;
        e.scheme = scheme;
        e.host = host;
        e.port = port;
        e.path = path;
        e.pathKind = pathKind;
        e.permission = perm;
        e.autoVerify = av;
        e.http = "http".equals(scheme) || "https".equals(scheme);
        e.exported = exportedAttr == null ? true : "true".equals(exportedAttr);
        e.categories = new ArrayList<>(cats);
        uniq.put(key, e);
        pkgsWithLinks.add(pkg);
    }

    private static void addPath(Map<String, String> paths, String value, String kind) {
        if (value != null && !value.isEmpty() && !paths.containsKey(value)) {
            paths.put(value, kind);
        }
    }

    private static void markVerified(Context ctx, List<Entry> entries) {
        try {
            Object dvm = ctx.getSystemService("domain_verification");
            if (dvm == null) {
                return;
            }
            markVerifiedApi31(dvm, entries);
        } catch (Throwable ignored) {
        }
    }

    // Em metodo separado para o tipo da API 31 so' ser resolvido depois da
    // checagem de versao no chamador.
    private static void markVerifiedApi31(Object dvm, List<Entry> entries) {
        android.content.pm.verify.domain.DomainVerificationManager m =
                (android.content.pm.verify.domain.DomainVerificationManager) dvm;
        Map<String, android.content.pm.verify.domain.DomainVerificationUserState> cache = new HashMap<>();
        for (Entry e : entries) {
            if (!e.http || e.host == null) {
                continue;
            }
            try {
                android.content.pm.verify.domain.DomainVerificationUserState st = cache.get(e.pkg);
                if (st == null) {
                    st = m.getDomainVerificationUserState(e.pkg);
                    cache.put(e.pkg, st);
                }
                if (st == null) {
                    continue;
                }
                Map<String, Integer> hosts = st.getHostToStateMap();
                Integer s = hosts == null ? null : hosts.get(e.host);
                e.verified = s != null && s == android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_VERIFIED;
            } catch (Throwable ignored) {
            }
        }
    }

    private static String resolveName(String pkg, String name) {
        if (name.startsWith(".")) {
            return pkg + name;
        }
        if (name.indexOf('.') < 0) {
            return pkg + "." + name;
        }
        return name;
    }
}
