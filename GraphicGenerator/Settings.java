import java.util.*;
import processing.data.*;

/** All settings of one image. Can be saved to and loaded from JSON without loss. */
public class Settings {
  public static final String VERSION = "0.3.1";

  /** A detail control: JSON key, label, range, default value. */
  public static class Control {
    public final String key, label;
    public final float min, max, defaultValue;
    /** true: follows a master control as long as the value is not pinned. */
    public final boolean followsMaster;
    Control(String key, String label, float min, float max, float defaultValue, boolean followsMaster) {
      this.key = key; this.label = label; this.min = min; this.max = max;
      this.defaultValue = defaultValue; this.followsMaster = followsMaster;
    }
  }

  public static final Control[] CONTROLS = {
    new Control("count",            "Extra objects",   0, 120, 0, true),
    new Control("variety",          "Shape variety",        0, 1, 0.6f, false),
    new Control("shape_size",       "Shape size",             0.5f, 1.6f, 1, false),
    new Control("size_spread",  "Size spread",        0, 1, 0, true),
    new Control("offset",           "Offset",               0, 1, 0, true),
    new Control("opacity",         "Opacity",             0.1f, 1, 0, true),
    new Control("pigment_mix",      "Pigment mix",          0, 1, 0.8f, false),
    new Control("shadow_strength",  "Shadow strength",       0, 0.9f, 0, true),
    new Control("shadow_length",   "Shadow length",        0, 4, 1.7f, false),
    new Control("light_deg",        "Light angle (deg)",  0, 360, 40, false),
    new Control("motion_mm",        "Motion (mm)",         0, 120, 0, true),
    new Control("motion_deg",     "Motion angle (deg)",     0, 180, 90, false),
    new Control("angle_step",        "Angle step per layer",  0, 90, 0, false),
    new Control("blurred_layers",    "Blurred layers",        0, 1, 0, true),
    new Control("grey_veil",          "Grey veil",          0, 1, 0, true),
    new Control("grain",          "Grain",               0, 0.15f, 0, true),
    new Control("lines",            "Lines",                0, 1, 0.7f, false),
    new Control("rotation",           "Option: rotation",       0, 1, 0, false),
    new Control("explosion",        "Option: explosion",     0, 1, 0, false),
    new Control("blur_mm",          "Option: blur (mm)",     0.02f, 15, 0.05f, false),
    new Control("fray_mm",    "Option: fray (mm)",   0, 20, 0, false),
  };

  public float definition = 0.7f;   // 0 diffuse .. 1 crisp
  public float order = 0.6f;       // 0 chaos .. 1 order
  public int seedLayout = 1, seedColor = 1, seedTexture = 1;
  public float widthMm = 420, heightMm = 594, marginMm = 25;
  /** Passepartout: white margin around the image, can be switched on and off. */
  public boolean passepartout = true;
  public int dpi = 360;
  /** Bits per channel of the exported files: 8 or 16. */
  public int bits = 8;
  /** Also write a TIFF next to the PNG. */
  public boolean tiff = false;
  public String palette = "Coral";
  /** Detail controls pinned by hand. Everything else follows a master control or its default. */
  public final TreeMap<String, Float> pinned = new TreeMap<String, Float>();

  public static Control control(String key) {
    for (Control r : CONTROLS) if (r.key.equals(key)) return r;
    throw new IllegalArgumentException("Unknown control: " + key);
  }

  /** Effective value: pinned by hand or derived from a master control. */
  public float value(String key) {
    Float f = pinned.get(key);
    if (f != null) return f;
    float diffusion = 1 - definition, chaos = 1 - order;
    switch (key) {
      case "count":           return 42 * chaos;
      case "offset":          return chaos;
      case "size_spread":     return 0.6f * chaos;
      case "opacity":         return 1 - 0.36f * Math.min(1, chaos * 1.6f);
      case "shadow_strength": return 0.5f - 0.15f * chaos;
      case "motion_mm":       return 75 * (float) Math.pow(diffusion, 0.8);
      case "blurred_layers":   return Math.min(1, 0.35f + 0.85f * diffusion);
      case "grey_veil":       return 0.55f * diffusion;
      case "grain":           return 0.012f + 0.03f * diffusion;
      default:                return control(key).defaultValue;
    }
  }

  /** Effective margin in mm, 0 without passepartout. */
  public float margin() { return passepartout ? Math.min(marginMm, Math.min(widthMm, heightMm) * 0.3f) : 0; }

  public Settings copy() { return fromJson(toJson()); }

  public JSONObject toJson() {
    JSONObject o = new JSONObject();
    o.setString("version", VERSION);
    JSONObject seeds = new JSONObject();
    seeds.setInt("layout", seedLayout);
    seeds.setInt("color", seedColor);
    seeds.setInt("texture", seedTexture);
    o.setJSONObject("seeds", seeds);
    JSONObject format = new JSONObject();
    format.setFloat("width_mm", widthMm);
    format.setFloat("height_mm", heightMm);
    format.setFloat("margin_mm", marginMm);
    format.setBoolean("passepartout", passepartout);
    format.setInt("dpi", dpi);
    o.setJSONObject("format", format);
    JSONObject export = new JSONObject();
    export.setInt("bits", bits);
    export.setBoolean("tiff", tiff);
    o.setJSONObject("export", export);
    JSONObject master = new JSONObject();
    master.setFloat("definition", definition);
    master.setFloat("order", order);
    o.setJSONObject("master", master);
    JSONObject f = new JSONObject();
    for (Map.Entry<String, Float> e : pinned.entrySet()) f.setFloat(e.getKey(), e.getValue());
    o.setJSONObject("pinned", f);
    o.setString("palette", palette);
    // For information only: all effective values. Loading uses "master" and "pinned".
    JSONObject w = new JSONObject();
    for (Control r : CONTROLS) w.setFloat(r.key, value(r.key));
    o.setJSONObject("effective", w);
    return o;
  }

  public static Settings fromJson(JSONObject o) {
    if (!o.hasKey("master")) throw new IllegalArgumentException("Not a settings file of this program");
    Settings s = new Settings();
    JSONObject seeds = part(o, "seeds"), format = part(o, "format"), master = part(o, "master"), pinned = part(o, "pinned");
    s.seedLayout = seeds.getInt("layout", 1);
    s.seedColor = seeds.getInt("color", 1);
    s.seedTexture = seeds.getInt("texture", 1);
    s.widthMm = clamp(format.getFloat("width_mm", 420), 50, 2000);
    s.heightMm = clamp(format.getFloat("height_mm", 594), 50, 2000);
    s.marginMm = clamp(format.getFloat("margin_mm", 25), 0, Math.min(s.widthMm, s.heightMm) * 0.3f);
    s.passepartout = format.getBoolean("passepartout", true);
    s.dpi = (int) clamp(format.getInt("dpi", 360), 72, 720);
    JSONObject export = part(o, "export");
    s.bits = export.getInt("bits", 8) == 16 ? 16 : 8;
    s.tiff = export.getBoolean("tiff", false);
    s.definition = clamp(master.getFloat("definition", 1), 0, 1);
    s.order = clamp(master.getFloat("order", 1), 0, 1);
    for (Control r : CONTROLS)
      if (pinned.hasKey(r.key)) s.pinned.put(r.key, clamp(pinned.getFloat(r.key), r.min, r.max));
    String version = o.getString("version", "");
    // The default motion angle was 0 up to 0.3.0
    if ((version.startsWith("0.2") || version.equals("0.3.0")) && !s.pinned.containsKey("motion_deg")) s.pinned.put("motion_deg", 0f);
    if (version.startsWith("0.2")) {
      // 0.2 blurred every layer and used other curves: keep those images close to what they were
      JSONObject old = part(o, "effective");
      for (String key : new String[] {"count", "motion_mm"})
        if (!s.pinned.containsKey(key) && old.hasKey(key)) s.pinned.put(key, clamp(old.getFloat(key), control(key).min, control(key).max));
      s.pinned.put("blurred_layers", 1f);
    }
    s.palette = Palette.find(o.getString("palette", "Coral")).name;
    return s;
  }

  private static JSONObject part(JSONObject o, String key) {
    return o.hasKey(key) ? o.getJSONObject(key) : new JSONObject();
  }

  static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
}
