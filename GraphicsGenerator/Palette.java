import processing.data.*;

/**
 * The colors of an image. Built-in palettes list ground, floor, line, then shape colors (the last one is the light tone).
 * All other palettes are plain lists of colors, from which these roles are derived.
 */
public class Palette {
  public final String name;
  public final int ground, floor, line;
  public final int[] shapes;
  /** The colors as shown in the color panel. */
  public final int[] colors;
  public final boolean builtIn;

  Palette(String name, int ground, int floor, int line, int... shapes) {
    this.name = name; this.ground = ground; this.floor = floor; this.line = line; this.shapes = shapes;
    colors = shapes; builtIn = true;
  }

  private Palette(String name, int[] colors, boolean dark) {
    this.name = name; this.colors = colors; builtIn = false;
    int lightest = colors[0], darkest = colors[0];
    for (int c : colors) {
      if (OkColor.toLab(c)[0] > OkColor.toLab(lightest)[0]) lightest = c;
      if (OkColor.toLab(c)[0] < OkColor.toLab(darkest)[0]) darkest = c;
    }
    double[] light = OkColor.toLch(lightest), deep = OkColor.toLch(darkest);
    // A palette without a very light color gets a tint of its lightest one in addition
    boolean ownLight = light[0] > 0.88 && colors.length > 2;
    int tone = ownLight ? lightest : OkColor.fromLch(0.96, Math.min(light[1], 0.02), light[2]);
    shapes = new int[ownLight ? colors.length : colors.length + 1];
    int n = 0;
    boolean skipped = !ownLight;
    for (int c : colors) { if (!skipped && c == lightest) skipped = true; else shapes[n++] = c; }
    shapes[n] = tone;
    ground = dark ? OkColor.fromLch(0.24, Math.min(deep[1], 0.04), deep[2]) : OkColor.fromLch(0.92, Math.min(light[1], 0.03), light[2]);
    floor = dark ? OkColor.fromLch(0.30, Math.min(deep[1], 0.045), deep[2]) : OkColor.fromLch(0.965, Math.min(light[1], 0.02), light[2]);
    line = dark ? OkColor.fromLch(0.9, Math.min(light[1], 0.03), light[2]) : OkColor.fromLch(Math.min(deep[0], 0.32), Math.min(deep[1], 0.05), deep[2]);
  }

  /** Palette from a plain list of colors. */
  public static Palette of(String name, int[] colors, boolean darkGround) {
    if (colors.length == 0) throw new IllegalArgumentException("Palette without colors: " + name);
    return new Palette(name, colors, darkGround);
  }

  /** Palette file: a name and a list of hex colors, the same format as in the project Stripes. */
  public static Palette fromJson(JSONObject o) { return of(o.getString("name", "Palette"), parseList(o.getJSONArray("colors")), false); }

  public static JSONObject toJson(String name, int[] colors) {
    JSONObject o = new JSONObject();
    o.setString("name", name);
    o.setJSONArray("colors", hexList(colors));
    o.setString("interpolation", "oklab");
    return o;
  }

  static JSONArray hexList(int[] colors) {
    JSONArray list = new JSONArray();
    for (int c : colors) list.append(OkColor.hex(c));
    return list;
  }

  static int[] parseList(JSONArray list) {
    int[] out = new int[Math.min(64, list.size())];
    for (int i = 0; i < out.length; i++) {
      Integer c = OkColor.parseHex(list.getString(i));
      if (c == null) throw new IllegalArgumentException("Not a color: " + list.getString(i));
      out[i] = c;
    }
    return out;
  }

  public static final Palette[] ALL = {
    new Palette("Coral", 0xF3E3C3, 0xFFF6DF, 0x2B3644, 0xE96A5C, 0xF6B24E, 0x5F93A8, 0x2F3C4C, 0xBDB19C, 0x6E6D6A, 0xFDFAF2),
    new Palette("Patina",  0xD9D6CB, 0xE6E1D4, 0x2A2420, 0xA9793F, 0x5B3A22, 0x3E5B58, 0x1F2B2B, 0x8FA39B, 0xC7A878, 0xEFEBE0),
    new Palette("Night",   0x1C2430, 0x263141, 0xE9DFC8, 0xD9694A, 0xE3B05A, 0x3F7C8C, 0x4B5A73, 0x8C4A5B, 0x10161F, 0xEDE4D0),
    new Palette("Graphite", 0xECEAE6, 0xF8F7F4, 0x1E1E1E, 0x2B2B2B, 0x6F6F6D, 0xA8A6A1, 0xC9382B, 0x4A4C50, 0xD4D1CA, 0xFFFFFF),
    new Palette("Spectrum", 0xDDE6F0, 0xF4EFE6, 0x0B2A33, 0xE8262E, 0xFFB31F, 0x0F7F8C, 0x1A78B0, 0xF07A24, 0x06323A, 0xF0ECFA),
  };

  private float[][][][] ramps;

  /** Color ramps for the prism style, dark to light in five steps: [0] cool tones, [1] warm tones, at least two each. */
  synchronized float[][][][] ramps() {
    if (ramps != null) return ramps;
    int[][][] steps = new int[2][][];
    if (name.equals("Spectrum") && builtIn) {
      steps[0] = new int[][] { {0x03181A, 0x06444A, 0x0E8090, 0x74BFC6, 0xDDF0F2}, {0x051526, 0x0A4672, 0x1880BA, 0xA3B6EC, 0xE8E6FC} };
      steps[1] = new int[][] { {0x241006, 0x8C3E10, 0xF58E18, 0xFFCB40, 0xFFF3CC}, {0x22070C, 0x7C1420, 0xEC2430, 0xFF8A5C, 0xFFDDCA} };
    } else if (builtIn) {
      // The two coolest and the two warmest shape colors, without the light tone
      Integer[] sorted = byWarmth(shapes, shapes.length - 1);
      int n = sorted.length;
      steps[0] = new int[][] { mixedRamp(sorted[0]), mixedRamp(sorted[1]) };
      steps[1] = new int[][] { mixedRamp(sorted[n - 1]), mixedRamp(sorted[n - 2]) };
    } else {
      // All colors take part: the cooler half and the warmer half. Greys only if there are too few real colors.
      int[] used = new int[colors.length];
      int n = 0;
      for (int c : colors) if (OkColor.toLch(c)[1] > 0.035) used[n++] = c;
      if (n < 4) { used = colors; n = colors.length; }
      Integer[] sorted = byWarmth(used, n);
      int half = Math.max(2, (n + 1) / 2);
      for (int g = 0; g < 2; g++) {
        steps[g] = new int[half][];
        for (int i = 0; i < half; i++) steps[g][i] = evenRamp(sorted[g == 0 ? Math.min(i, n - 1) : Math.max(0, n - 1 - i)]);
      }
    }
    float[][][][] out = new float[2][][][];
    for (int g = 0; g < 2; g++) {
      out[g] = new float[steps[g].length][5][3];
      for (int i = 0; i < steps[g].length; i++) for (int j = 0; j < 5; j++) for (int k = 0; k < 3; k++) out[g][i][j][k] = Renderer.channel(steps[g][i][j], k);
    }
    return ramps = out;
  }

  private int[] mixedRamp(int c) {
    return new int[] {Scene.mix(c, 0x05080C, 0.85f), Scene.mix(c, 0x05080C, 0.5f), c, Scene.mix(c, lightTone(), 0.55f), Scene.mix(c, 0xFFFFFF, 0.85f)};
  }

  /** Ramp of one hue with even steps of lightness; the middle step is the color itself unless it is very dark or very light. */
  private static int[] evenRamp(int color) {
    double[] c = OkColor.toLch(color);
    double middle = Math.max(0.5, Math.min(0.78, c[0]));
    return new int[] { OkColor.fromLch(0.19, c[1] * 0.4, c[2]), OkColor.fromLch(middle * 0.62, c[1] * 0.85, c[2]), OkColor.fromLch(middle, c[1], c[2]),
      OkColor.fromLch(middle + (0.97 - middle) * 0.55, c[1] * 0.75, c[2]), OkColor.fromLch(0.955, c[1] * 0.25, c[2]) };
  }

  private static Integer[] byWarmth(int[] list, int count) {
    Integer[] sorted = new Integer[count];
    for (int i = 0; i < count; i++) sorted[i] = list[i];
    java.util.Arrays.sort(sorted, (a, b) -> warmth(a) - warmth(b));
    return sorted;
  }

  private static int warmth(int c) { return ((c >> 16) & 255) - (c & 255); }

  public static Palette find(String name) {
    for (Palette p : ALL) if (p.name.equals(name)) return p;
    return ALL[0];
  }

  public int lightTone() { return shapes[shapes.length - 1]; }
}
