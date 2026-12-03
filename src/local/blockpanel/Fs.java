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
    /** Eintraege einer Liste in Reihenfolge: Schluessel -> Feldname -> Text. */
    Map<String, Map<String, String>> liste(String node) throws IOException {
        Map<String, Map<String, String>> l = new LinkedHashMap<>();
        for (int start = -1, runde = 0; runde < 40; start += 50, runde++) {
            Document d = rufe("LIST_GET_NEXT/" + node + "/" + start, "&maxItems=50");
            NodeList it = d.getElementsByTagName("item");
            for (int i = 0; i < it.getLength(); i++) {
                Element e = (Element) it.item(i); Map<String, String> f = new HashMap<>();
                NodeList fl = e.getElementsByTagName("field");
                for (int j = 0; j < fl.getLength(); j++) { Element x = (Element) fl.item(j); f.put(x.getAttribute("name"), x.getTextContent().trim()); }
                l.put(e.getAttribute("key"), f);
            }
            if (it.getLength() == 0 || d.getElementsByTagName("listend").getLength() > 0) break;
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
