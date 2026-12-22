package dev.linkkit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Leitor minimo do AndroidManifest.xml binario (AXML) dentro de um APK.
 *
 * O PackageManager nao entrega os intent filters de outro app:
 * GET_INTENT_FILTERS foi depreciado na API 31 e ActivityInfo/PackageInfo nao
 * tem campo de filtros. O que da para fazer sem root e' abrir o APK (os
 * arquivos em /data/app sao legiveis por outros apps) e ler o manifesto
 * binario no formato do AAPT: string pool, resource map e elementos com
 * atributos tipados.
 *
 * Cobre o que o LINK KIT le: manifest, application, activity, activity-alias,
 * intent-filter, action, category, data. Atributos desconhecidos sao
 * ignorados; o resto do formato (namespaces, end elements) so' e' pulado.
 */
public final class AxmParser {

    public static final class Node {
        public final String tag;
        public final Map<String, String> attrs = new LinkedHashMap<>();
        public final List<Node> children = new ArrayList<>();

        Node(String tag) {
            this.tag = tag;
        }

        public String attr(String n) {
            return attrs.get(n);
        }

        public List<Node> kids(String n) {
            List<Node> r = new ArrayList<>();
            for (Node c : children) {
                if (c.tag.equals(n)) {
                    r.add(c);
                }
            }
            return r;
        }
    }

    private static final int CHUNK_STRING_POOL = 0x0001;
    private static final int CHUNK_RESOURCE_MAP = 0x0180;
    private static final int CHUNK_START_ELEMENT = 0x0102;
    private static final int CHUNK_END_ELEMENT = 0x0103;
    private static final int FILE_TYPE_XML = 0x0003;
    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_HEX = 0x11;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    private AxmParser() {
    }

    /** Le o AndroidManifest.xml de um APK e devolve a arvore do manifest. */
    public static Node parseApkManifest(String apkPath) throws IOException {
        ZipFile zf = new ZipFile(apkPath);
        try {
            ZipEntry e = zf.getEntry("AndroidManifest.xml");
            if (e == null) {
                return null;
            }
            InputStream in = zf.getInputStream(e);
            try {
                ByteArrayOutputStream bo = new ByteArrayOutputStream(
                        (int) Math.max(4096, Math.min(e.getSize(), 1 << 20)));
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bo.write(buf, 0, n);
                }
                return parse(bo.toByteArray());
            } finally {
                in.close();
            }
        } finally {
            zf.close();
        }
    }

    /** Faz o parse de um buffer AXML ja' em memoria. */
    public static Node parse(byte[] data) {
        if (data == null || data.length < 8) {
            return null;
        }
        ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if ((bb.getShort(0) & 0xFFFF) != FILE_TYPE_XML) {
            return null;
        }
        String[] pool = null;
        int[] resMap = null;
        Node root = null;
        ArrayList<Node> stack = new ArrayList<>();
        int pos = bb.getShort(2) & 0xFFFF;
        if (pos < 8) {
            pos = 8;
        }
        while (pos + 8 <= data.length) {
            int type = bb.getShort(pos) & 0xFFFF;
            int size = bb.getInt(pos + 4);
            if (size < 8 || pos + size > data.length) {
                break;
            }
            if (type == CHUNK_STRING_POOL) {
                pool = readPool(bb, pos);
            } else if (type == CHUNK_RESOURCE_MAP) {
                resMap = readResMap(bb, pos);
            } else if (type == CHUNK_START_ELEMENT && pool != null) {
                Node node = readStart(bb, pos, pool, resMap);
                if (node != null) {
                    if (stack.isEmpty()) {
                        if (root == null) {
                            root = node;
                        }
                    } else {
                        stack.get(stack.size() - 1).children.add(node);
                    }
                    stack.add(node);
                }
            } else if (type == CHUNK_END_ELEMENT) {
                if (!stack.isEmpty()) {
                    stack.remove(stack.size() - 1);
                }
            }
            pos += size;
        }
        return root;
    }

    private static String[] readPool(ByteBuffer bb, int start) {
        int count = bb.getInt(start + 8);
        if (count < 0 || count > 500000) {
            return new String[0];
        }
        int flags = bb.getInt(start + 16);
        int stringsStart = bb.getInt(start + 20);
        boolean utf8 = (flags & 0x100) != 0;
        String[] out = new String[count];
        for (int i = 0; i < count; i++) {
            int off = bb.getInt(start + 28 + i * 4);
            out[i] = readPoolString(bb, start + stringsStart + off, utf8);
        }
        return out;
    }

    private static String readPoolString(ByteBuffer bb, int p, boolean utf8) {
        if (p < 0 || p + 4 >= bb.capacity()) {
            return "";
        }
        try {
            if (utf8) {
                int v = bb.get(p++) & 0xFF;
                if ((v & 0x80) != 0) {
                    p++;
                }
                v = bb.get(p++) & 0xFF;
                int byteLen;
                if ((v & 0x80) != 0) {
                    byteLen = ((v & 0x7F) << 8) | (bb.get(p++) & 0xFF);
                } else {
                    byteLen = v;
                }
                if (byteLen < 0 || byteLen > 1 << 20) {
                    return "";
                }
                byte[] b = new byte[byteLen];
                for (int i = 0; i < byteLen; i++) {
                    b[i] = bb.get(p + i);
                }
                return new String(b, StandardCharsets.UTF_8);
            } else {
                int v = bb.getShort(p) & 0xFFFF;
                p += 2;
                int charLen;
                if ((v & 0x8000) != 0) {
                    int low = bb.getShort(p) & 0xFFFF;
                    p += 2;
                    charLen = ((v & 0x7FFF) << 16) | low;
                } else {
                    charLen = v;
                }
                if (charLen < 0 || charLen > 1 << 20) {
                    return "";
                }
                byte[] b = new byte[charLen * 2];
                for (int i = 0; i < charLen * 2; i++) {
                    b[i] = bb.get(p + i);
                }
                return new String(b, StandardCharsets.UTF_16LE);
            }
        } catch (Throwable t) {
            return "";
        }
    }

    private static int[] readResMap(ByteBuffer bb, int start) {
        int hdr = bb.getShort(start + 2) & 0xFFFF;
        int size = bb.getInt(start + 4);
        int count = Math.max(0, (size - hdr) / 4);
        if (count > 100000) {
            count = 100000;
        }
        int[] out = new int[count];
        for (int i = 0; i < count; i++) {
            out[i] = bb.getInt(start + hdr + i * 4);
        }
        return out;
    }

    private static Node readStart(ByteBuffer bb, int cs, String[] pool, int[] resMap) {
        int attrExt = cs + 16;
        int nameIdx = bb.getInt(attrExt + 4);
        int attrStart = bb.getShort(attrExt + 8) & 0xFFFF;
        int attrSize = bb.getShort(attrExt + 10) & 0xFFFF;
        int attrCount = bb.getShort(attrExt + 12) & 0xFFFF;
        if (attrSize < 20) {
            attrSize = 20;
        }
        Node n = new Node(str(pool, nameIdx));
        int base = attrExt + attrStart;
        for (int i = 0; i < attrCount; i++) {
            int a = base + i * attrSize;
            if (a + 20 > bb.capacity()) {
                break;
            }
            int anIdx = bb.getInt(a + 4);
            int rawIdx = bb.getInt(a + 8);
            int dataType = bb.get(a + 15) & 0xFF;
            int data = bb.getInt(a + 16);
            String an = attrName(anIdx, pool, resMap);
            if (an == null) {
                continue;
            }
            String val;
            if (dataType == TYPE_STRING) {
                val = str(pool, data);
            } else if (dataType == TYPE_INT_BOOLEAN) {
                val = data != 0 ? "true" : "false";
            } else if (dataType == TYPE_INT_DEC || dataType == TYPE_INT_HEX) {
                val = Integer.toString(data);
            } else if (rawIdx >= 0) {
                val = str(pool, rawIdx);
            } else {
                val = "#" + dataType + ":" + data;
            }
            n.attrs.put(an, val);
        }
        return n;
    }

    private static String str(String[] pool, int i) {
        if (pool == null || i < 0 || i >= pool.length || pool[i] == null) {
            return "";
        }
        return pool[i];
    }

    /**
     * Nome do atributo. O resource map alinha com o string pool: o indice do
     * nome aponta para o id android:attr no mesmo indice. Sem mapa, vale o
     * proprio texto do pool.
     */
    private static String attrName(int idx, String[] pool, int[] resMap) {
        if (resMap != null && idx >= 0 && idx < resMap.length && resMap[idx] != 0) {
            String n = ATTRS.get(resMap[idx]);
            if (n != null) {
                return n;
            }
        }
        String s = str(pool, idx);
        if (s.isEmpty()) {
            return null;
        }
        int c = s.indexOf(':');
        return c >= 0 ? s.substring(c + 1) : s;
    }

    private static final Map<Integer, String> ATTRS = new LinkedHashMap<>();

    static {
        ATTRS.put(16842755, "name");
        ATTRS.put(16842768, "exported");
        ATTRS.put(16842758, "permission");
        ATTRS.put(16842759, "readPermission");
        ATTRS.put(16842760, "writePermission");
        ATTRS.put(16842790, "mimeType");
        ATTRS.put(16842791, "scheme");
        ATTRS.put(16842792, "host");
        ATTRS.put(16842793, "port");
        ATTRS.put(16842794, "path");
        ATTRS.put(16842795, "pathPrefix");
        ATTRS.put(16842796, "pathPattern");
        ATTRS.put(16844318, "pathSuffix");
        ATTRS.put(16844320, "pathAdvancedPattern");
        ATTRS.put(16843747, "ssp");
        ATTRS.put(16843748, "sspPrefix");
        ATTRS.put(16843749, "sspPattern");
        ATTRS.put(16844014, "autoVerify");
        ATTRS.put(16842780, "priority");
        ATTRS.put(16842753, "label");
        ATTRS.put(16842766, "enabled");
        ATTRS.put(16842781, "launchMode");
        ATTRS.put(16843266, "targetActivity");
        ATTRS.put(16842788, "value");
        ATTRS.put(16842789, "resource");
        ATTRS.put(16842770, "taskAffinity");
    }
}
