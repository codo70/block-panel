package local.blockpanel;
import android.app.*;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.hardware.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
/** Fernbedienung fuer Block MHF-900 und andere UNDOK-Geraete. Ein Arbeitsthread, damit nie zwei Anfragen gleichzeitig laufen. */
public final class Main extends Activity {
    private static final String P = "netRemote.";
    interface Io { void los(Fs f) throws IOException; }
    private final Handler h = new Handler(Looper.getMainLooper());
    private ScheduledExecutorService io; private SharedPreferences ein; private volatile Fs fs;
    private TextView kopf, titel, text, zahl; private Button aus, spiel, stumm; private View wurzel; private GridLayout quellen; private SeekBar laut;
    private final Map<String, Button> knoepfe = new HashMap<>();
    private LinearLayout irListe; private final List<Button> irKnoepfe = new ArrayList<>(); private volatile long stoebertBis;
    private Dialog stoeber; private TextView stoeberTitel; private ArrayAdapter<String> stoeberAdapter; private final List<String[]> eintraege = new ArrayList<>(); private final ArrayDeque<String> pfad = new ArrayDeque<>();
    private int an, status, vol, still; private boolean zieht, dunkel, schluckt, vorn; private long wachBis;
    private final Naehe naehe = new Naehe();
    private final SensorEventListener nah = new SensorEventListener() {
        public void onSensorChanged(SensorEvent e) { if (naehe.wechsel(e.values[0])) { wachBis = SystemClock.elapsedRealtime() + 30000; nacht(); } }
        public void onAccuracyChanged(Sensor s, int a) { }
    };
    private final Runnable sekunde = new Runnable() { public void run() { nacht(); h.postDelayed(this, 1000); } }; private AlertDialog offen; private String version = "?";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ein = getSharedPreferences("ein", MODE_PRIVATE);
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException x) { /* bleibt ? */ }
        LinearLayout l = senkrecht(); l.setBackgroundColor(Color.BLACK); l.setPadding(24, 16, 24, 16);
        LinearLayout oben = new LinearLayout(this); oben.setGravity(Gravity.CENTER_VERTICAL);
        kopf = tv(18, Color.GRAY); oben.addView(kopf, new LinearLayout.LayoutParams(0, -2, 1));
        aus = knopf("Ein", 20, v -> { boolean neu = an != 1; tu(f -> f.set(P + "sys.power", neu ? 1 : 0)); }); oben.addView(aus);
        l.addView(oben);
        LinearLayout info = senkrecht(); info.setGravity(Gravity.CENTER_VERTICAL);
        titel = tv(30, Color.WHITE); titel.setMaxLines(2); text = tv(18, Color.LTGRAY); text.setMaxLines(2);
        info.addView(titel); info.addView(text); info.setOnLongClickListener(v -> { fragen(); return true; });
        l.addView(info);
        LinearLayout irKopf = new LinearLayout(this); irKopf.setGravity(Gravity.CENTER_VERTICAL); irKopf.setPadding(0, 16, 0, 0);
        TextView irT = tv(22, 0xFFFFA726); irT.setText("Internetradio"); irKopf.addView(irT, gleich()); irKopf.addView(knopf("Sender suchen", 18, v -> stoebern()));
        l.addView(irKopf);
        irListe = senkrecht(); ScrollView irRolle = new ScrollView(this); irRolle.addView(irListe); l.addView(irRolle, new LinearLayout.LayoutParams(-1, 0, 1));
        quellen = new GridLayout(this); quellen.setColumnCount(getResources().getDisplayMetrics().widthPixels >= 700 ? 4 : 3); l.addView(quellen);
        LinearLayout st = new LinearLayout(this);
        st.addView(knopf("|◀", 26, v -> tu(f -> f.set(P + "play.control", 4))), gleich());
        spiel = knopf("▶", 26, v -> { boolean laeuft = status == 2; tu(f -> pause(f, laeuft)); }); st.addView(spiel, gleich());
        st.addView(knopf("▶|", 26, v -> tu(f -> f.set(P + "play.control", 3))), gleich());
        st.addView(knopf("Sender", 20, v -> sender()), gleich());
        l.addView(st);
        LinearLayout lr = new LinearLayout(this); lr.setGravity(Gravity.CENTER_VERTICAL);
        lr.addView(knopf("−", 26, v -> lauter(-1)));
        laut = new SeekBar(this); laut.setPadding(32, 24, 32, 24);
        laut.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) zahl.setText(String.valueOf(p)); }
            public void onStartTrackingTouch(SeekBar s) { zieht = true; }
            public void onStopTrackingTouch(SeekBar s) { zieht = false; int p = s.getProgress(); vol = p; tu(f -> f.set(P + "sys.audio.volume", p)); }
        });
        lr.addView(laut, new LinearLayout.LayoutParams(0, -2, 1));
        lr.addView(knopf("+", 26, v -> lauter(1)));
        stumm = knopf("Stumm", 18, v -> { int neu = still == 1 ? 0 : 1; still = neu; stumm.setTextColor(neu == 1 ? 0xFFFFA726 : Color.WHITE); tu(f -> f.set(P + "sys.audio.mute", neu)); }); lr.addView(stumm);
        zahl = tv(22, Color.WHITE); zahl.setMinEms(2); zahl.setGravity(Gravity.CENTER); lr.addView(zahl);
        l.addView(lr);
        LinearLayout fuss = new LinearLayout(this);
        TextView ver = tv(12, Color.GRAY); ver.setText("Version " + version); fuss.addView(ver, gleich());
        TextView gruss = tv(12, Color.GRAY); gruss.setText("Weihnachtsedition für Andrea und Andi 2026"); gruss.setGravity(Gravity.END); fuss.addView(gruss, gleich());
        l.addView(fuss);
        wurzel = l; setContentView(l); wach(); irZeigen();
        verbinden();
        if (fs == null) fragen();
    }
    private LinearLayout senkrecht() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout.LayoutParams gleich() { return new LinearLayout.LayoutParams(0, -2, 1); }
    private TextView tv(float g, int farbe) { TextView t = new TextView(this); t.setTextSize(g); t.setTextColor(farbe); return t; }
    private Button knopf(String s, float g, View.OnClickListener c) { Button b = new Button(this); b.setText(s); b.setTextSize(g); b.setAllCaps(false); b.setOnClickListener(c); return b; }

    /** Radiostreams kennen oft kein Pause, dann Stopp. */
    private static void pause(Fs f, boolean laeuft) throws IOException {
        if (!laeuft) { f.set(P + "play.control", 1); return; }
        try { f.set(P + "play.control", 2); } catch (IOException x) { f.set(P + "play.control", 0); }
    }
    private void lauter(int d) {
        int max = laut.getMax(), n = Math.max(0, Math.min(max, vol + d)); vol = n; laut.setProgress(n); zahl.setText(String.valueOf(n));
        tu(f -> f.set(P + "sys.audio.volume", n));
    }
    /** Befehl im Arbeitsthread, danach sofort neu lesen. */
    private void tu(Io x) {
        ScheduledExecutorService e = io; Fs f = fs; if (e == null || f == null) return;
        try {
            e.execute(() -> {
                try { x.los(f); } catch (IOException | RuntimeException y) { h.post(() -> meld(y)); }
                lesen();
            });
        } catch (RejectedExecutionException y) { /* App geht gerade in den Hintergrund */ }
    }
    private void meld(Exception e) {
        String m = String.valueOf(e.getMessage());
        if (stoeber != null) stoeberTitel.setText("Hat nicht geklappt. Zurück oder Schließen.");
        Toast.makeText(this, m.equals("FS_NODE_BLOCKED") || m.equals("FS_FAIL") ? "Geht in dieser Quelle gerade nicht" : "Fehler: " + m, Toast.LENGTH_LONG).show();
    }
    /** Im Arbeitsthread: Zustand holen und anzeigen. */
    private void lesen() {
        Fs f = fs; if (f == null) return;
        try {
            if (f.modi == null) {
                f.schritte = f.zahl(P + "sys.caps.volumeSteps"); f.name = f.still(P + "sys.info.friendlyName");
                f.modi = f.liste(P + "sys.caps.validModes"); Map<String, Map<String, String>> m = f.modi;
                h.post(() -> { if (f == fs) quellen(m); });
            }
            int a = f.zahl(P + "sys.power"), mo = f.zahl(P + "sys.mode"), v = f.zahl(P + "sys.audio.volume"), mu = "1".equals(f.still(P + "sys.audio.mute")) ? 1 : 0;
            String irk = Fs.ir(f.modi); long jetzt = SystemClock.elapsedRealtime();
            if (a == 1 && String.valueOf(mo).equals(irk) && jetzt > stoebertBis && (f.zuletzt != mo || jetzt - f.irZeit > 300000)) {
                f.irZeit = jetzt; // Senderspeicher gibt es nur in der laufenden Quelle: beim Internetradio merken, damit sie immer am Startbildschirm stehen
                try { f.set(P + "nav.state", 1); String g = Fs.merke(f.liste(P + "nav.presets")); h.post(() -> { if (f == fs && !g.equals(ein.getString("ir", ""))) { ein.edit().putString("ir", g).apply(); irZeigen(); } }); }
                catch (IOException x) { f.irZeit = jetzt - 290000; } // Menue noch nicht bereit: in 10 s nochmal
            }
            f.zuletzt = mo;
            String s = a == 1 ? f.still(P + "play.status") : "", n = a == 1 ? f.still(P + "play.info.name") : "", t = a == 1 ? f.still(P + "play.info.text") : "";
            h.post(() -> { if (f == fs) zeigen(f, a, mo, v, mu, s.equals("2") ? 2 : 0, n, t); });
        } catch (IOException | RuntimeException e) {
            String m = "PIN falsch".equals(e.getMessage()) ? "PIN falsch" : "nicht erreichbar";
            h.post(() -> { if (f == fs) { kopf.setText(f.ip + ": " + m); titel.setText("Keine Verbindung"); text.setText("Lange hier drücken für Einstellungen"); } });
        }
    }
    private void quellen(Map<String, Map<String, String>> m) {
        quellen.removeAllViews(); knoepfe.clear();
        for (Map.Entry<String, Map<String, String>> e : m.entrySet()) {
            if ("0".equals(e.getValue().get("selectable"))) continue;
            String k = e.getKey(), n = e.getValue().get("label");
            Button b = knopf(n == null || n.isEmpty() ? k : n, 18, v -> { boolean ein = an != 1; tu(f -> { if (ein) f.set(P + "sys.power", 1); f.set(P + "sys.mode", k); }); });
            b.setSingleLine(); b.setEllipsize(android.text.TextUtils.TruncateAt.END);
            GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)); p.width = 0;
            quellen.addView(b, p); knoepfe.put(k, b);
        }
    }
    private void zeigen(Fs f, int a, int mo, int v, int mu, int s, String n, String t) {
        an = a; status = s; still = mu; stumm.setTextColor(mu == 1 ? 0xFFFFA726 : Color.WHITE);
        Map<String, String> q = f.modi == null ? null : f.modi.get(String.valueOf(mo));
        String quelle = q == null ? "" : q.get("label");
        kopf.setText((f.name == null || f.name.isEmpty() ? f.ip : f.name) + (a == 1 ? (quelle == null || quelle.isEmpty() ? "" : " · " + quelle) : " · Standby"));
        aus.setText(a == 1 ? "Aus" : "Ein");
        titel.setText(a != 1 ? "Standby" : n.isEmpty() ? (quelle == null ? "" : quelle) : n);
        text.setText(a == 1 ? t : "");
        for (Map.Entry<String, Button> e : knoepfe.entrySet()) e.getValue().setTextColor(a == 1 && e.getKey().equals(String.valueOf(mo)) ? 0xFFFFA726 : Color.WHITE);
        spiel.setText(s == 2 ? "II" : "▶");
        boolean irLaeuft = a == 1 && String.valueOf(mo).equals(Fs.ir(f.modi));
        for (Button b : irKnoepfe) b.setTextColor(irLaeuft && n.trim().equalsIgnoreCase(String.valueOf(b.getTag())) ? 0xFFFFA726 : Color.WHITE);
        laut.setMax(Math.max(1, f.schritte - 1));
        if (!zieht) { vol = v; laut.setProgress(v); zahl.setText(String.valueOf(v)); }
    }
    /** Gespeicherte Sender der aktuellen Quelle (Internetradio, DAB, UKW). */
    private void sender() {
        tu(f -> {
            f.set(P + "nav.state", 1);
            List<String> k = new ArrayList<>(), n = new ArrayList<>();
            for (Map.Entry<String, Map<String, String>> e : f.liste(P + "nav.presets").entrySet()) {
                String x = e.getValue().get("name"); if (x != null && !x.trim().isEmpty()) { k.add(e.getKey()); n.add(x.trim()); }
            }
            h.post(() -> {
                if (isFinishing() || f != fs) return;
                if (k.isEmpty()) { Toast.makeText(this, "Keine gespeicherten Sender in dieser Quelle", Toast.LENGTH_LONG).show(); return; }
                new AlertDialog.Builder(this).setTitle("Sender").setItems(n.toArray(new String[0]), (d, i) -> tu(g -> { g.set(P + "nav.state", 1); g.set(P + "nav.action.selectPreset", k.get(i)); }))
                    .setNegativeButton("Abbrechen", null).show();
            });
        });
    }
    /** Die gemerkten Internetradio-Sender als Knoepfe. Ein Tipp schaltet ein, auf Internetradio und auf den Sender. */
    private void irZeigen() {
        irListe.removeAllViews(); irKnoepfe.clear();
        List<String[]> l = Fs.sender(ein.getString("ir", ""));
        if (l.isEmpty()) { TextView t = tv(18, Color.GRAY); t.setText("Noch keine gespeicherten Sender bekannt. Einmal am Block Internetradio wählen, dann erscheinen sie hier. Neue Sender: „Sender suchen“."); irListe.addView(t); return; }
        for (String[] s : l) {
            Button b = knopf(s[1], 20, v -> tu(f -> { f.zuIr(); f.set(P + "nav.action.selectPreset", s[0]); }));
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL); b.setSingleLine(); b.setEllipsize(android.text.TextUtils.TruncateAt.END); b.setTag(s[1]);
            irListe.addView(b, new LinearLayout.LayoutParams(-1, -2)); irKnoepfe.add(b);
        }
    }
    /** Menue des Internetradios im Vollbild: Ordner oeffnen, Sender abspielen, nach Namen suchen. */
    private void stoebern() {
        if (fs == null) { fragen(); return; }
        Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar_Fullscreen); stoeber = d;
        LinearLayout l = senkrecht(); l.setPadding(24, 16, 24, 16); l.setBackgroundColor(Color.BLACK);
        LinearLayout k = new LinearLayout(this); k.setGravity(Gravity.CENTER_VERTICAL);
        k.addView(knopf("◀ Zurück", 20, v -> hoch()));
        stoeberTitel = tv(20, Color.WHITE); stoeberTitel.setPadding(24, 0, 24, 0); stoeberTitel.setMaxLines(2); k.addView(stoeberTitel, gleich());
        k.addView(knopf("Schließen", 20, v -> d.dismiss()));
        l.addView(k);
        stoeberAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1) {
            @Override public View getView(int i, View c, ViewGroup g) { TextView t = (TextView) super.getView(i, c, g); t.setTextSize(22); t.setTextColor(Color.WHITE); t.setPadding(16, 22, 16, 22); return t; }
        };
        ListView lv = new ListView(this); lv.setAdapter(stoeberAdapter); lv.setOnItemClickListener((a, v, i, id) -> waehle(i));
        l.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));
        d.setContentView(l); d.setOnDismissListener(x -> { if (stoeber == d) { stoeber = null; stoebertBis = 0; } });
        pfad.clear(); eintraege.clear(); stoeberTitel.setText("Lädt …"); d.show();
        d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        stoebertBis = SystemClock.elapsedRealtime() + 120000;
        tu(f -> { f.zuIr(); f.set(P + "nav.state", 0); f.set(P + "nav.state", 1); f.bereit(); laden(f, "Internetradio", false); }); // aus und an: Menue beginnt oben
    }
    /** Im Arbeitsthread: aktuelle Menueebene holen und anzeigen. */
    private void laden(Fs f, String neu, boolean hoch) throws IOException {
        stoebertBis = SystemClock.elapsedRealtime() + 120000;
        Map<String, Map<String, String>> m = f.liste(P + "nav.list", 300);
        List<String[]> l = new ArrayList<>();
        for (Map.Entry<String, Map<String, String>> e : m.entrySet()) l.add(new String[]{e.getKey(), String.valueOf(e.getValue().get("name")).trim(), String.valueOf(e.getValue().get("type"))});
        boolean mehr = m.size() >= 300;
        h.post(() -> {
            if (stoeber == null || f != fs) return;
            if (neu != null) pfad.addLast(neu);
            if (hoch && pfad.size() > 1) pfad.removeLast();
            eintraege.clear(); eintraege.addAll(l); stoeberAdapter.clear();
            for (String[] e : l) stoeberAdapter.add(e[2].equals("0") ? e[1] + "  ›" : e[2].equals("2") ? "Suchen: " + e[1] : e[2].equals("5") ? e[1] : "▶  " + e[1]);
            if (mehr) stoeberAdapter.add("… weitere nicht angezeigt, bitte die Suche nutzen");
            if (l.isEmpty()) stoeberAdapter.add("(leer)");
            stoeberTitel.setText(String.join(" › ", pfad));
        });
    }
    private void waehle(int i) {
        if (i >= eintraege.size()) return;
        String[] e = eintraege.get(i); stoebertBis = SystemClock.elapsedRealtime() + 120000;
        if (e[2].equals("0")) { stoeberTitel.setText("Lädt …"); tu(f -> { f.set(P + "nav.action.navigate", e[0]); f.bereit(); laden(f, e[1], false); }); }
        else if (e[2].equals("2")) suchFrage(e);
        else if (e[2].equals("5")) Toast.makeText(this, e[1], Toast.LENGTH_LONG).show();
        else { tu(f -> f.set(P + "nav.action.selectItem", e[0])); if (stoeber != null) stoeber.dismiss(); }
    }
    private void suchFrage(String[] e) {
        EditText t = new EditText(this); t.setSingleLine(); t.setHint("Sendername, z. B. Ö3");
        new AlertDialog.Builder(this).setTitle(e[1]).setView(t).setNegativeButton("Abbrechen", null).setPositiveButton("Suchen", (d, w) -> {
            String q = t.getText().toString().trim(); if (q.isEmpty() || stoeber == null) return;
            stoeberTitel.setText("Sucht …"); stoebertBis = SystemClock.elapsedRealtime() + 120000;
            tu(f -> {
                boolean rein = true;
                try { f.set(P + "nav.action.navigate", e[0]); f.bereit(); } catch (IOException x) { rein = false; } // manche Geraete suchen ohne Hineingehen
                f.set(P + "nav.searchTerm", q); f.bereit(); laden(f, rein ? "Suche „" + q + "“" : null, false);
            });
        }).show();
    }
    /** Eine Ebene hoch; ganz oben schliesst es. */
    private void hoch() {
        if (pfad.size() <= 1) { if (stoeber != null) stoeber.dismiss(); return; }
        stoeberTitel.setText("Lädt …");
        tu(f -> { f.set(P + "nav.action.navigate", "0xffffffff"); f.bereit(); laden(f, null, true); });
    }
    private void verbinden() {
        String ip = ein.getString("ip", ""); fs = ip.isEmpty() ? null : new Fs(ip, ein.getString("pin", "1234"));
        quellen.removeAllViews(); knoepfe.clear(); kopf.setText(ip.isEmpty() ? "" : ip + ": verbinde …"); titel.setText(ip.isEmpty() ? "Kein Gerät eingestellt" : ""); text.setText(ip.isEmpty() ? "Lange hier drücken für Einstellungen" : "");
        tu(f -> { });
    }
    private void fragen() {
        if (offen != null && offen.isShowing()) return;
        LinearLayout l = senkrecht(); l.setPadding(48, 16, 48, 0);
        EditText ip = new EditText(this); ip.setSingleLine(); ip.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI); ip.setHint("IP, z. B. 192.168.0.60"); ip.setText(ein.getString("ip", "")); l.addView(ip);
        EditText pin = new EditText(this); pin.setSingleLine(); pin.setInputType(InputType.TYPE_CLASS_NUMBER); pin.setHint("PIN (ab Werk 1234)"); pin.setText(ein.getString("pin", "1234")); l.addView(pin);
        Button su = new Button(this); su.setText("Gerät suchen"); su.setOnClickListener(v -> suchen(su, ip)); l.addView(su);
        CheckBox w = haken(l, "Bildschirm immer an", "wach"), au = haken(l, "Nach Neustart automatisch öffnen", "auto"), na = haken(l, "Nachts dunkel (Antippen macht 30 s hell)", "nacht"), ne = haken(l, "Nachts auch bei Annäherung 30 s hell", "naehe");
        int[] zt = {ein.getInt("von", 1320), ein.getInt("bis", 360)};
        Button von = new Button(this), bis = new Button(this); zeit(von, "Von ", zt, 0); zeit(bis, "Bis ", zt, 1);
        LinearLayout z = new LinearLayout(this); z.addView(von, gleich()); z.addView(bis, gleich()); l.addView(z);
        TextView t = new TextView(this); t.setText("PIN am Gerät: Menü › Systemeinstellungen › Interneteinstellungen › NetRemote-PIN. Während diese App verbindet, kann die UNDOK-App getrennt werden."); l.addView(t);
        ScrollView r = new ScrollView(this); r.addView(l);
        offen = new AlertDialog.Builder(this).setTitle("Block Panel " + version).setView(r).setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", (d, i) -> {
                String p = pin.getText().toString().trim();
                String neu = Suche.sauber(ip.getText().toString()); boolean anders = !neu.equals(ein.getString("ip", ""));
                ein.edit().putString("ip", neu).putString("pin", p.isEmpty() ? "1234" : p).putString("ir", anders ? "" : ein.getString("ir", "")) // anderes Geraet: andere Sender
                    .putBoolean("wach", w.isChecked()).putBoolean("auto", au.isChecked()).putBoolean("nacht", na.isChecked()).putBoolean("naehe", ne.isChecked()).putInt("von", zt[0]).putInt("bis", zt[1]).apply();
                verbinden(); wach(); naeherung(); nacht(); irZeigen();
            }).show();
    }
    private CheckBox haken(LinearLayout l, String s, String k) { CheckBox c = new CheckBox(this); c.setText(s); c.setChecked(ein.getBoolean(k, false)); l.addView(c); return c; }
    private void zeit(Button b, String vor, int[] w, int i) {
        b.setText(vor + Nacht.text(w[i]));
        b.setOnClickListener(v -> new TimePickerDialog(this, (p, st, mi) -> { w[i] = st * 60 + mi; b.setText(vor + Nacht.text(w[i])); }, w[i] / 60, w[i] % 60, true).show());
    }
    private void wach() {
        if (ein.getBoolean("wach", false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    /** Meldet den Naeherungssensor nur an, wenn er gebraucht wird. */
    private void naeherung() {
        SensorManager m = getSystemService(SensorManager.class); if (m == null) return;
        m.unregisterListener(nah); naehe.neu();
        Sensor s = m.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        if (vorn && s != null && ein.getBoolean("nacht", false) && ein.getBoolean("naehe", false)) m.registerListener(nah, s, SensorManager.SENSOR_DELAY_NORMAL, h);
    }
    /** Dunkel in der Nachtzeit, ausser kurz nach einer Beruehrung oder bei offenem Fenster. Dunkel verschiebt sich das Bild gegen Einbrennen. */
    private void nacht() {
        Calendar k = Calendar.getInstance();
        boolean d = ein.getBoolean("nacht", false) && Nacht.dunkel(k.get(Calendar.HOUR_OF_DAY) * 60 + k.get(Calendar.MINUTE), ein.getInt("von", 1320), ein.getInt("bis", 360))
            && SystemClock.elapsedRealtime() >= wachBis && !(offen != null && offen.isShowing()) && stoeber == null;
        int[] x = d ? Nacht.versatz(System.currentTimeMillis()) : new int[]{0, 0}; wurzel.setTranslationX(x[0]); wurzel.setTranslationY(x[1]);
        if (d == dunkel) return;
        dunkel = d; wurzel.setAlpha(d ? 0.35f : 1f);
        WindowManager.LayoutParams a = getWindow().getAttributes();
        a.screenBrightness = d ? 0.01f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(a);
    }
    /** Die Beruehrung, die den Bildschirm hell macht, loest sonst nichts aus. */
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        boolean war = dunkel; wachBis = SystemClock.elapsedRealtime() + 30000;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { schluckt = war; nacht(); }
        return schluckt || super.dispatchTouchEvent(e);
    }
    private void suchen(Button b, EditText feld) {
        b.setEnabled(false); b.setText("Suche läuft …");
        new Thread(() -> {
            List<String[]> l; try { l = Suche.los(); } catch (Exception x) { l = new ArrayList<>(); }
            List<String[]> funde = l;
            h.post(() -> {
                b.setEnabled(true); b.setText("Gerät suchen");
                if (isFinishing() || isDestroyed()) return;
                if (funde.isEmpty()) { new AlertDialog.Builder(this).setTitle("Nichts gefunden").setMessage("Im selben Netz antwortet kein UNDOK-Gerät. Ist der Block eingeschaltet und im WLAN?").setPositiveButton("OK", null).show(); return; }
                String[] t = new String[funde.size()]; for (int i = 0; i < t.length; i++) t[i] = funde.get(i)[1] + "\n" + funde.get(i)[0];
                new AlertDialog.Builder(this).setTitle("Gefunden").setItems(t, (d, i) -> feld.setText(funde.get(i)[0])).setNegativeButton("Abbrechen", null).show();
            });
        }).start();
    }
    @Override protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        io = Executors.newSingleThreadScheduledExecutor(); io.scheduleWithFixedDelay(this::lesen, 0, 2, TimeUnit.SECONDS);
        vorn = true; naeherung(); h.removeCallbacks(sekunde); h.post(sekunde);
    }
    @Override protected void onPause() { super.onPause(); if (io != null) io.shutdownNow(); io = null; vorn = false; naeherung(); h.removeCallbacks(sekunde); }
}
