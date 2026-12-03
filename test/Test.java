package local.blockpanel;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;
/** Prueft Fs und Suche gegen ein nachgebautes UNDOK-Geraet. */
public class Test {
 static int ok = 0, nok = 0; static boolean mitSitzung; static List<String> gesetzt = new ArrayList<>(); static int warte; static String navStatus = "1";
 static void p(String n, Object a, Object b) { if (Objects.equals(a, b)) ok++; else { nok++; System.out.println("FEHLER " + n + ": " + a + " statt " + b); } }
 static String r(String inhalt) { return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><fsapiResponse><status>FS_OK</status>" + inhalt + "</fsapiResponse>"; }
 static String item(int k, String... f) { StringBuilder s = new StringBuilder("<item key=\"" + k + "\">"); for (int i = 0; i < f.length; i += 2) s.append("<field name=\"" + f[i] + "\"><c8_array>" + f[i + 1] + "</c8_array></field>"); return s + "</item>"; }
 public static void main(String[] z) throws Exception {
  HttpServer sv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
  sv.createContext("/", x -> {
   String q = x.getRequestURI().getRawQuery(), pf = x.getRequestURI().getPath(); int code = 200; String b;
   if (pf.equals("/device")) b = "<netRemote><friendlyName>Block MHF-900 &amp; Co</friendlyName><webfsapi>http://x/fsapi</webfsapi></netRemote>";
   else if (!q.startsWith("pin=1234")) { code = 403; b = ""; }
   else if (pf.endsWith("CREATE_SESSION")) b = r("<sessionId>77</sessionId>");
   else if (mitSitzung && !q.contains("sid=77")) { code = 404; b = ""; }
   else if (pf.endsWith("sys.power")) b = r("<value><u8>1</u8></value>");
   else if (pf.endsWith("play.info.name")) b = r("<value><c8_array>Ö1 &lt;live&gt;</c8_array></value>");
   else if (pf.endsWith("nav.status")) b = r("<value><e8>" + (warte-- > 0 ? "0" : navStatus) + "</e8></value>");
   else if (pf.endsWith("play.status")) b = "<fsapiResponse><status>FS_NODE_BLOCKED</status></fsapiResponse>";
   else if (pf.startsWith("/fsapi/SET/")) { gesetzt.add(pf.substring(11) + "=" + q.replaceFirst(".*value=", "")); b = r(""); }
   else if (pf.contains("LIST_GET_NEXT/netRemote.sys.caps.validModes/-1")) { StringBuilder s = new StringBuilder(); for (int i = 0; i < 50; i++) s.append(item(i, "id", "M" + i, "selectable", "1", "label", "Quelle " + i)); b = r(s.toString()); }
   else if (pf.contains("LIST_GET_NEXT/netRemote.sys.caps.validModes/49")) b = r(item(50, "id", "CD", "label", "CD") + item(51, "id", "IR", "label", "Internet Radio") + "<listend/>");
   else if (pf.contains("LIST_GET_NEXT/netRemote.nav.presets")) b = "<fsapiResponse><status>FS_LIST_END</status></fsapiResponse>";
   else b = "<fsapiResponse><status>FS_NODE_DOES_NOT_EXIST</status></fsapiResponse>";
   byte[] y = b.getBytes("UTF-8"); x.sendResponseHeaders(code, y.length == 0 ? -1 : y.length); if (y.length > 0) x.getResponseBody().write(y); x.close();
  });
  sv.start(); String ip = "127.0.0.1:" + sv.getAddress().getPort();
  Fs f = new Fs(ip, "1234");
  p("zahl", f.zahl("netRemote.sys.power"), 1); p("text mit Umlaut und Zeichen", f.get("netRemote.play.info.name"), "Ö1 <live>");
  p("still blockiert", f.still("netRemote.play.status"), "");
  try { f.get("netRemote.play.status"); p("blockiert", "durch", "Fehler"); } catch (IOException e) { p("blockiert", e.getMessage(), "FS_NODE_BLOCKED"); }
  f.set("netRemote.sys.mode", "3"); f.set("netRemote.nav.action.selectPreset", 5); p("set", gesetzt, Arrays.asList("netRemote.sys.mode=3", "netRemote.nav.action.selectPreset=5"));
  Map<String, Map<String, String>> m = f.liste("netRemote.sys.caps.validModes");
  p("liste 2 seiten", m.size(), 52); p("liste max", f.liste("netRemote.sys.caps.validModes", 10).size(), 50); p("liste feld", m.get("50").get("label"), "CD"); p("liste reihenfolge", m.keySet().iterator().next(), "0");
  p("liste leer", f.liste("netRemote.nav.presets").size(), 0);
  p("ir quelle", Fs.ir(m), "51"); p("ir ohne", Fs.ir(new HashMap<>()), null);
  Map<String, Map<String, String>> nur = new LinkedHashMap<>(); nur.put("3", new HashMap<>(Collections.singletonMap("label", "Internetradio"))); p("ir am namen", Fs.ir(nur), "3");
  warte = 3; f.bereit(); p("bereit wartet", warte, -1);
  navStatus = "2"; try { f.bereit(); p("menue fehlt", "durch", "Fehler"); } catch (IOException e) { ok++; } navStatus = "1";
  try { f.zuIr(); p("ohne modi", "durch", "Fehler"); } catch (IOException e) { p("ohne modi", e.getMessage(), "noch nicht verbunden"); }
  f.modi = m; gesetzt.clear(); f.zuIr(); p("zu ir", gesetzt, Arrays.asList("netRemote.sys.mode=51", "netRemote.nav.state=1"));
  Map<String, Map<String, String>> ps = new LinkedHashMap<>(); ps.put("0", new HashMap<>(Collections.singletonMap("name", " Ö3  Hitradio "))); ps.put("1", new HashMap<>(Collections.singletonMap("name", ""))); ps.put("2", new HashMap<>()); ps.put("4", new HashMap<>(Collections.singletonMap("name", "FM4")));
  String g = Fs.merke(ps); p("merke", g, "0\tÖ3 Hitradio\n4\tFM4\n"); List<String[]> sl = Fs.sender(g); p("sender", sl.size(), 2); p("sender name", sl.get(1)[1], "FM4"); p("sender leer", Fs.sender("").size(), 0);
  try { new Fs(ip, "0000").get("netRemote.sys.power"); p("pin", "durch", "Fehler"); } catch (IOException e) { p("pin", e.getMessage(), "PIN falsch"); }
  mitSitzung = true; Fs s = new Fs(ip, "1234"); p("sitzung", s.zahl("netRemote.sys.power"), 1); p("sitzung bleibt", s.zahl("netRemote.sys.power"), 1);
  try { new Fs("127.0.0.1:1", "1234").get("x"); p("offline", "durch", "Fehler"); } catch (IOException e) { ok++; }
  p("device", Suche.name(Fs.hole("http://" + ip + "/device", new int[1])), "Block MHF-900 & Co"); p("kein undok", Suche.name("<html>"), null);
  p("sauber", Suche.sauber(" http://192.168.0.60/fsapi "), "192.168.0.60");
  p("nacht ueber mitternacht", Nacht.dunkel(23 * 60, 1320, 360), true); p("nacht frueh", Nacht.dunkel(5 * 60, 1320, 360), true); p("tag", Nacht.dunkel(12 * 60, 1320, 360), false);
  p("nacht ende", Nacht.dunkel(360, 1320, 360), false); p("gleich aus", Nacht.dunkel(100, 100, 100), false); p("zeit", Nacht.text(65), "01:05");
  Naehe ne = new Naehe(); p("erster wert", ne.wechsel(5), false); p("gleich", ne.wechsel(5), false); p("wechsel", ne.wechsel(0), true);
  sv.stop(0); System.out.println(ok + " ok, " + nok + " Fehler"); if (nok > 0) System.exit(1);
 }
}
