package local.blockpanel;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
/** Sucht im eigenen Netz (/24) nach Geraeten mit UNDOK-Schnittstelle. Liest nur /device (ohne PIN). */
final class Suche {
    /** Blockiert, etwa 10 s. Ergebnis: {IP, Name}, nach Adresse sortiert. */
    static List<String[]> los() throws SocketException, InterruptedException {
        Set<String> ziele = new LinkedHashSet<>();
        for (String ich : eigene()) { String n = ich.substring(0, ich.lastIndexOf('.') + 1); for (int i = 1; i < 255; i++) if (!(n + i).equals(ich)) ziele.add(n + i); }
        List<String[]> funde = Collections.synchronizedList(new ArrayList<>());
        ExecutorService x = Executors.newFixedThreadPool(48);
        for (String ip : ziele) x.execute(() -> {
            try { String n = name(Fs.hole("http://" + ip + "/device", new int[1])); if (n != null) funde.add(new String[]{ip, n}); } catch (IOException | RuntimeException e) { /* kein Treffer */ }
        });
        x.shutdown(); x.awaitTermination(60, TimeUnit.SECONDS); x.shutdownNow();
        List<String[]> l; synchronized (funde) { l = new ArrayList<>(funde); }
        Collections.sort(l, (a, b) -> Long.compare(nr(a[0]), nr(b[0])));
        return l;
    }
    /** Name aus der /device-Antwort, null wenn es kein UNDOK-Geraet ist. */
    static String name(String xml) {
        if (!xml.contains("<webfsapi>")) return null;
        Matcher m = Pattern.compile("<friendlyName>([^<]*)</friendlyName>").matcher(xml);
        return m.find() ? m.group(1).replace("&amp;", "&").trim() : "UNDOK-Gerät";
    }
    /** Erlaubt auch eingefuegte Adressen wie http://192.168.0.60/ */
    static String sauber(String s) { return s.trim().replaceFirst("(?i)^https?://", "").replaceFirst("/.*$", "").trim(); }
    private static long nr(String ip) { long n = 0; for (String s : ip.split("\\.")) n = n * 256 + Integer.parseInt(s); return n; }
    /** Eigene private IPv4-Adressen in WLAN und LAN, ohne VPN. */
    private static List<String> eigene() throws SocketException {
        List<String> l = new ArrayList<>(); Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
        while (e != null && e.hasMoreElements()) {
            NetworkInterface n = e.nextElement();
            if (!n.isUp() || n.isLoopback() || n.isPointToPoint() || !n.getName().matches("(wl|eth|en).*")) continue;
            for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) l.add(a.getHostAddress());
        }
        return l;
    }
}
