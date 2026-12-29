import java.util.*;
import processing.data.*;

/** Where the colors of an image come from: a fixed palette, a harmony around a base color, or a picture. */
public class ColorSetup {
  public static final int FIXED = 0, HARMONY = 1, IMAGE = 2;
  static final String[] SOURCES = { "fixed", "harmony", "image" };

  static final Settings.Control[] CONTROLS = {
    control("base_light",    "Lightness",         0, 1, 0.62f),
    control("harmony_count", "Number of colors",  3, 16, 7),
    control("hue_fan",       "Hue fan (deg)",     0, 60, 20),
    control("light_range",   "Lightness range",   0, 1, 0.6f),
    control("chroma_range",  "Saturation range",  0, 1, 0.3f),
    control("neutrals",      "Neutral colors",    0, 3, 0),
    control("base_hue",      "Hue",               0, 360, 25),
    control("base_chroma",   "Saturation",        0, 0.33f, 0.2f),
    control("image_count",   "Colors from image", 3, 24, 8),
    control("accents",       "Accents",           0, 1, 0.4f),
  };

  private static Settings.Control control(String key, String label, float min, float max, float value) {
    return new Settings.Control(key, label, min, max, value, false, Settings.BOTH);
  }

  public int source = FIXED;
  public Palette fixed = Palette.ALL[0];
  /** Index of the harmony rule. */
  public int rule = 1;
  public ImageColors image = null;
  /** Dark background for the relief style. The built-in palettes bring their own background. */
  public boolean darkGround = false;
  private final TreeMap<String, Float> values = new TreeMap<String, Float>();

  static Settings.Control control(String key) {
    for (Settings.Control c : CONTROLS) if (c.key.equals(key)) return c;
    throw new IllegalArgumentException("Unknown color control: " + key);
  }

  public float value(String key) { Float v = values.get(key); return v != null ? v : control(key).defaultValue; }

  public void set(String key, double v) {
    Settings.Control c = control(key);
    values.put(key, Settings.clamp((float) v, c.min, c.max));
  }

  public void setBase(int rgb) {
    double[] lch = OkColor.toLch(rgb);
    set("base_light", lch[0]);
    set("base_chroma", lch[1] < 0.002 ? 0 : lch[1]);
    if (lch[1] >= 0.002) set("base_hue", lch[2]);          // grey keeps the old hue
    source = HARMONY;
  }

  /** New harmony within pleasant ranges. */
  public void roll(Random r) {
    source = HARMONY;
    rule = r.nextInt(Harmony.RULES.length);
    set("base_hue", 360 * r.nextFloat());
    set("base_chroma", 0.08f + 0.18f * r.nextFloat());
    set("base_light", 0.45f + 0.35f * r.nextFloat());
    set("harmony_count", 5 + r.nextInt(8));
    set("hue_fan", 5 + 35 * r.nextFloat());
    set("light_range", 0.3f + 0.7f * r.nextFloat());
    set("chroma_range", 0.8f * r.nextFloat());
    set("neutrals", r.nextInt(4));
  }

  public boolean usesBuiltIn() { return source == FIXED && fixed.builtIn; }

  /** The palette the image is drawn with. */
  public Palette palette() {
    if (source == HARMONY) return Palette.of("Harmony " + Harmony.RULES[rule], Harmony.colors(this), darkGround);
    if (source == IMAGE) return Palette.of("Image " + image.name, image.palette(Math.round(value("image_count")), value("accents")), darkGround);
    return fixed.builtIn ? fixed : Palette.of(fixed.name, fixed.colors, darkGround);
  }

  void toJson(JSONObject o) {
    o.setString("color_source", SOURCES[source]);
    o.setString("palette", fixed.name);
    if (!fixed.builtIn) o.setJSONArray("palette_colors", Palette.hexList(fixed.colors));
    o.setBoolean("dark_ground", darkGround);
    JSONObject h = new JSONObject();
    h.setString("rule", Harmony.RULES[rule]);
    for (Map.Entry<String, Float> e : values.entrySet()) h.setFloat(e.getKey(), e.getValue());
    o.setJSONObject("harmony", h);
    if (image != null) o.setJSONObject("image", image.toJson());
    // For information only: the colors in use
    o.setJSONArray("colors_in_use", Palette.hexList(palette().colors));
  }

  static ColorSetup fromJson(JSONObject o) {
    ColorSetup c = new ColorSetup();
    String name = o.getString("palette", "Coral");
    c.fixed = o.hasKey("palette_colors") ? Palette.of(name, Palette.parseList(o.getJSONArray("palette_colors")), false) : Palette.find(name);
    c.darkGround = o.getBoolean("dark_ground", false);
    if (o.hasKey("harmony")) {
      JSONObject h = o.getJSONObject("harmony");
      for (Settings.Control k : CONTROLS) if (h.hasKey(k.key)) c.set(k.key, h.getFloat(k.key));
      for (int i = 0; i < Harmony.RULES.length; i++) if (Harmony.RULES[i].equals(h.getString("rule", ""))) c.rule = i;
    }
    if (o.hasKey("image")) c.image = ImageColors.fromJson(o.getJSONObject("image"));
    String source = o.getString("color_source", "fixed");
    for (int i = 0; i < SOURCES.length; i++) if (SOURCES[i].equals(source)) c.source = i;
    if (c.source == IMAGE && c.image == null) c.source = FIXED;
    return c;
  }
}
