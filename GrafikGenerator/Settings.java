import java.util.*;
import processing.data.*;

/** Alle Einstellungen eines Bildes. Laesst sich verlustfrei als JSON speichern und laden. */
public class Settings {
  public static final String VERSION = "0.1.0";

  /** Ein Einzelregler: Name im JSON, Beschriftung, Bereich, Standardwert. */
  public static class Regler {
    public final String key, label;
    public final float min, max, standard;
    /** true: folgt einem Hauptregler, solange der Wert nicht festgesetzt ist. */
    public final boolean gefuehrt;
    Regler(String key, String label, float min, float max, float standard, boolean gefuehrt) {
      this.key = key; this.label = label; this.min = min; this.max = max;
      this.standard = standard; this.gefuehrt = gefuehrt;
    }
  }

  public static final Regler[] REGLER = {
    new Regler("kante_mm",          "Kante weich (mm)",      0.02f, 15, 0, true),
    new Regler("ausfransung_mm",    "Ausfransung (mm)",      0, 20, 0, true),
    new Regler("deckkraft",         "Deckkraft",             0.1f, 1, 0, true),
    new Regler("koernung",          "Körnung",               0, 0.15f, 0, true),
    new Regler("schatten_staerke",  "Schatten Stärke",       0, 0.9f, 0, true),
    new Regler("schatten_laenge",   "Schatten Länge",        0, 4, 1.7f, false),
    new Regler("licht_grad",        "Lichtrichtung (Grad)",  0, 360, 40, false),
    new Regler("versatz",           "Versatz",               0, 1, 0, true),
    new Regler("drehung",           "Drehung",               0, 1, 0, true),
    new Regler("groessenstreuung",  "Größenstreuung",        0, 1, 0, true),
    new Regler("dichte",            "Dichte",                0, 1, 0, true),
    new Regler("aufloesung",        "Auflösung der Formen",  0, 1, 0, true),
    new Regler("formgroesse",       "Formgröße",             0.5f, 1.6f, 1, false),
    new Regler("linien",            "Linien",                0, 1, 0.7f, false),
  };

  public float auspraegung = 1;   // 0 diffus .. 1 konkret
  public float ordnung = 1;       // 0 Chaos  .. 1 Ordnung
  public int seedAnordnung = 1, seedFarbe = 1, seedTextur = 1;
  public float breiteMm = 420, hoeheMm = 594, randMm = 25;
  /** Passepartout: weisser Rand um das Bild, ein- und ausschaltbar. */
  public boolean passepartout = true;
  public int dpi = 360;
  public String palette = "Koralle";
  /** Von Hand gesetzte Einzelregler. Alles andere folgt Hauptregler oder Standard. */
  public final TreeMap<String, Float> fest = new TreeMap<String, Float>();

  public static Regler regler(String key) {
    for (Regler r : REGLER) if (r.key.equals(key)) return r;
    throw new IllegalArgumentException("Unbekannter Regler: " + key);
  }

  /** Wirksamer Wert: von Hand gesetzt oder aus dem Hauptregler abgeleitet. */
  public float wert(String key) {
    Float f = fest.get(key);
    if (f != null) return f;
    float diffus = 1 - auspraegung, chaos = 1 - ordnung;
    switch (key) {
      case "kante_mm":         return 0.05f + 9 * diffus * diffus;
      case "ausfransung_mm":   return 14 * diffus * diffus;
      case "deckkraft":        return 1 - 0.5f * diffus;
      case "koernung":         return 0.012f + 0.045f * diffus;
      case "schatten_staerke": return 0.5f - 0.32f * diffus;
      case "versatz":          return chaos * chaos;
      case "drehung":          return chaos * chaos;
      case "groessenstreuung": return chaos * chaos;
      case "dichte":           return chaos;
      case "aufloesung":       return Math.max(0, (chaos - 0.3f) / 0.7f) * 0.7f;
      default:                 return regler(key).standard;
    }
  }

  /** Wirksamer Rand in mm, 0 ohne Passepartout. */
  public float rand() { return passepartout ? Math.min(randMm, Math.min(breiteMm, hoeheMm) * 0.3f) : 0; }

  public Settings kopie() { return ausJson(alsJson()); }

  public JSONObject alsJson() {
    JSONObject o = new JSONObject();
    o.setString("version", VERSION);
    JSONObject seeds = new JSONObject();
    seeds.setInt("anordnung", seedAnordnung);
    seeds.setInt("farbe", seedFarbe);
    seeds.setInt("textur", seedTextur);
    o.setJSONObject("seeds", seeds);
    JSONObject format = new JSONObject();
    format.setFloat("breite_mm", breiteMm);
    format.setFloat("hoehe_mm", hoeheMm);
    format.setFloat("rand_mm", randMm);
    format.setBoolean("passepartout", passepartout);
    format.setInt("dpi", dpi);
    o.setJSONObject("format", format);
    JSONObject haupt = new JSONObject();
    haupt.setFloat("auspraegung", auspraegung);
    haupt.setFloat("ordnung", ordnung);
    o.setJSONObject("haupt", haupt);
    JSONObject f = new JSONObject();
    for (Map.Entry<String, Float> e : fest.entrySet()) f.setFloat(e.getKey(), e.getValue());
    o.setJSONObject("fest", f);
    o.setString("palette", palette);
    // Nur zur Information: alle wirksamen Werte. Beim Laden zaehlen "haupt" und "fest".
    JSONObject w = new JSONObject();
    for (Regler r : REGLER) w.setFloat(r.key, wert(r.key));
    o.setJSONObject("wirksam", w);
    return o;
  }

  public static Settings ausJson(JSONObject o) {
    Settings s = new Settings();
    JSONObject seeds = teil(o, "seeds"), format = teil(o, "format"), haupt = teil(o, "haupt"), fest = teil(o, "fest");
    s.seedAnordnung = seeds.getInt("anordnung", 1);
    s.seedFarbe = seeds.getInt("farbe", 1);
    s.seedTextur = seeds.getInt("textur", 1);
    s.breiteMm = grenzen(format.getFloat("breite_mm", 420), 50, 2000);
    s.hoeheMm = grenzen(format.getFloat("hoehe_mm", 594), 50, 2000);
    s.randMm = grenzen(format.getFloat("rand_mm", 25), 0, Math.min(s.breiteMm, s.hoeheMm) * 0.3f);
    s.passepartout = format.getBoolean("passepartout", true);
    s.dpi = (int) grenzen(format.getInt("dpi", 360), 72, 720);
    s.auspraegung = grenzen(haupt.getFloat("auspraegung", 1), 0, 1);
    s.ordnung = grenzen(haupt.getFloat("ordnung", 1), 0, 1);
    for (Regler r : REGLER)
      if (fest.hasKey(r.key)) s.fest.put(r.key, grenzen(fest.getFloat(r.key), r.min, r.max));
    s.palette = Palette.finde(o.getString("palette", "Koralle")).name;
    return s;
  }

  private static JSONObject teil(JSONObject o, String key) {
    return o.hasKey(key) ? o.getJSONObject(key) : new JSONObject();
  }

  static float grenzen(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
}
