package local.blockpanel;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
/** Frontier-Silicon-Schnittstelle (die der UNDOK-App) ueber HTTP. Nur aus einem Thread benutzen. */
final class Fs {
    final String ip, pin; private String sid;
    Map<String, Map<String, String>> modi; int schritte; String name; // je Verbindung einmal gelesen
    int zuletzt = -1; long irZeit; // wann die Internetradio-Sender zuletzt gelesen wurden
    Fs(String ip, String pin) { this.ip = ip; this.pin = pin; }

    String get(String node) throws IOException {
        NodeList v = rufe("GET/" + node, "").getElementsByTagName("value");
        return v.getLength() == 0 ? "" : v.item(0).getTextContent().trim();
    }
    /** Wie get, aber "" wenn der Wert gerade nicht lesbar ist (z. B. in Standby). */
    String still(String node) { try { return get(node); } catch (IOException x) { return ""; } }
    int zahl(String node) throws IOException {
        try { return (int) Long.parseLong(get(node)); } catch (NumberFormatException x) { throw new IOException("Keine Zahl bei " + node); }
    }
    void set(String node, Object w) throws IOException { rufe("SET/" + node, "&value=" + URLEncoder.encode(String.valueOf(w), "UTF-8")); }
    /** Wartet, bis das Menue des Geraets geladen ist (hoechstens etwa 15 s). */
    void bereit() throws IOException {
        for (int i = 0; i < 60; i++) {
            String s = still("netRemote.nav.status");
            if (s.equals("1") || s.equals("4") || (s.isEmpty() && i >= 4)) return; // ohne Statusknoten: kurz warten, dann weiter
            if (s.equals("2") || s.equals("3")) throw new IOException("Menü des Geräts nicht verfügbar");
            try { Thread.sleep(250); } catch (InterruptedException x) { Thread.currentThread().interrupt(); throw new IOException("abgebrochen"); }
        }
        throw new IOException("Gerät antwortet zu langsam");
    }
    /** Schluessel der Quelle Internetradio, null wenn das Geraet keine hat. */
    static String ir(Map<String, Map<String, String>> modi) {
        if (modi == null) return null;
        for (Map.Entry<String, Map<String, String>> e : modi.entrySet()) if ("IR".equalsIgnoreCase(e.getValue().get("id"))) return e.getKey();
        for (Map.Entry<String, Map<String, String>> e : modi.entrySet()) if (String.valueOf(e.getValue().get("label")).toLowerCase(Locale.ROOT).contains("internet")) return e.getKey();
        return null;
    }
    /** Schaltet ein, auf Internetradio und das Menue frei. */
    void zuIr() throws IOException {
        if (modi == null) throw new IOException("noch nicht verbunden");
        String k = ir(modi); if (k == null) throw new IOException("Keine Quelle Internetradio gefunden");
        if (!"1".equals(still("netRemote.sys.power"))) { set("netRemote.sys.power", 1); schlaf(1500); }
        if (!k.equals(still("netRemote.sys.mode"))) { set("netRemote.sys.mode", k); schlaf(1000); }
        set("netRemote.nav.state", 1); bereit();
    }
    private static void schlaf(long ms) throws IOException { try { Thread.sleep(ms); } catch (InterruptedException x) { Thread.currentThread().interrupt(); throw new IOException("abgebrochen"); } }
    /** Senderspeicher als Text zum Merken: je Zeile Schluessel, Tab, Name; leere Plaetze fallen weg. */
    static String merke(Map<String, Map<String, String>> presets) {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<String, Map<String, String>> e : presets.entrySet()) {
            String n = String.valueOf(e.getValue().get("name")).replaceAll("\\s+", " ").trim();
            if (e.getValue().get("name") != null && !n.isEmpty()) s.append(e.getKey()).append('\t').append(n).append('\n');
        }
        return s.toString();
    }
    static List<String[]> sender(String gemerkt) {
        List<String[]> l = new ArrayList<>();
        for (String z : gemerkt.split("\n")) { int t = z.indexOf('\t'); if (t > 0) l.add(new String[]{z.substring(0, t), z.substring(t + 1)}); }
        return l;
    }
    /** Eintraege einer Liste in Reihenfolge: Schluessel -> Feldname -> Text. */
    Map<String, Map<String, String>> liste(String node) throws IOException { return liste(node, 2000); }
    Map<String, Map<String, String>> liste(String node, int max) throws IOException {
        Map<String, Map<String, String>> l = new LinkedHashMap<>();
        for (int start = -1; l.size() < max; start += 50) {
            Document d = rufe("LIST_GET_NEXT/" + node + "/" + start, "&maxItems=50");
            NodeList it = d.getElementsByTagName("item"); int vorher = l.size();
            for (int i = 0; i < it.getLength(); i++) {
                Element e = (Element) it.item(i); Map<String, String> f = new HashMap<>();
                NodeList fl = e.getElementsByTagName("field");
                for (int j = 0; j < fl.getLength(); j++) { Element x = (Element) fl.item(j); f.put(x.getAttribute("name"), x.getTextContent().trim()); }
                l.put(e.getAttribute("key"), f);
            }
            if (it.getLength() == 0 || l.size() == vorher || d.getElementsByTagName("listend").getLength() > 0) break; // gleiche Eintraege nochmal: Ende
        }
        return l;
    }
    private Document rufe(String pfad, String extra) throws IOException { return rufe(pfad, extra, true); }
    private Document rufe(String pfad, String extra, boolean nochmal) throws IOException {
        int[] code = {0};
        String b = hole("http://" + ip + "/fsapi/" + pfad + "?pin=" + URLEncoder.encode(pin, "UTF-8") + (sid == null ? "" : "&sid=" + sid) + extra, code);
        if (code[0] == 403) throw new IOException("PIN falsch");
        if (code[0] == 404 && nochmal) { // manche Geraete wollen eine Sitzung (wirft die UNDOK-App raus)
            sid = null; NodeList s = rufe("CREATE_SESSION", "", false).getElementsByTagName("sessionId");
            if (s.getLength() > 0) sid = s.item(0).getTextContent().trim();
            return rufe(pfad, extra, false);
        }
        if (code[0] != 200) throw new IOException("Antwort " + code[0]);
        Document d = xml(b); NodeList st = d.getElementsByTagName("status");
        String s = st.getLength() == 0 ? "" : st.item(0).getTextContent().trim();
        if (s.equals("FS_OK") || s.equals("FS_LIST_END")) return d;
        throw new IOException(s.isEmpty() ? "Unbekannte Antwort" : s);
    }
    static Document xml(String s) throws IOException {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setExpandEntityReferences(false);
            try { f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception x) { /* Android: kennt die Option nicht, laedt aber ohnehin keine DTD */ }
            return f.newDocumentBuilder().parse(new InputSource(new StringReader(s)));
        } catch (Exception x) { throw new IOException("Kaputte Antwort"); }
    }
    /** Laedt eine Seite; code[0] bekommt den HTTP-Status. Hoechstens 1 MB. */
    static String hole(String u, int[] code) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(1500); c.setReadTimeout(6000); c.setUseCaches(false); c.setInstanceFollowRedirects(false);
        try {
            code[0] = c.getResponseCode(); if (code[0] != 200) return "";
            try (InputStream i = c.getInputStream()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n;
                while ((n = i.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 1 << 20) throw new IOException("zu gross"); }
                return o.toString("UTF-8");
            }
        } finally { c.disconnect(); }
    }
}
