/**
 * Colors computed from one base color by the classic harmony rules, as in the project Stripes.
 * No randomness: the same settings give the same colors, and the base color is always the first one.
 */
public final class Harmony {
  private Harmony() { }

  public static final String[] RULES = {
    "Analogous", "Complementary", "Split complementary", "Triad", "Tetrad", "Square", "Monochrome", "Golden angle"
  };
  static final int ANALOGOUS = 0, MONOCHROME = 6, GOLDEN = 7;
  private static final double[][] ANCHORS = { {0}, {0, 180}, {0, 150, 210}, {0, 120, 240}, {0, 60, 180, 240}, {0, 90, 180, 270}, {0}, {0} };

  public static int base(ColorSetup c) { return OkColor.fromLch(c.value("base_light"), c.value("base_chroma"), c.value("base_hue")); }

  public static int[] colors(ColorSetup c) {
    int rule = c.rule, count = Math.round(c.value("harmony_count")), neutrals = Math.round(c.value("neutrals"));
    double l0 = c.value("base_light"), c0 = c.value("base_chroma"), h0 = c.value("base_hue");
    double fanWidth = c.value("hue_fan"), lightRange = c.value("light_range"), chromaRange = c.value("chroma_range");
    double[] anchors = ANCHORS[rule];
    // Lightness window around the base, moved inwards if it would leave the usable range
    double span = 0.75 * lightRange, low = Math.max(0.2, Math.min(0.96 - span, l0 - span / 2));

    int[] out = new int[count + neutrals];
    out[0] = base(c);
    for (int k = 1; k < count; k++) {
      int ring = k / anchors.length;                  // 0 = the main hues themselves
      double h = h0;
      if (rule == GOLDEN) h = h0 + k * 137.508;
      else if (rule != MONOCHROME) {
        int rings = (count - 1) / anchors.length;
        double fan = ring == 0 ? 0 : (ring % 2 == 1 ? 1 : -1) * ((ring + 1) / 2) / (double) ((rings + 1) / 2);
        h = h0 + anchors[k % anchors.length] + fan * fanWidth * (rule == ANALOGOUS ? 1.5 : 1);
      }
      double l = lightRange > 0 ? low + span * ((k * 0.6180339887) % 1) : l0;
      if (ring == 0 && rule != MONOCHROME && rule != GOLDEN) l = (l + l0) / 2;
      out[k] = OkColor.fromLch(l, c0 * (1 - 0.85 * chromaRange * ((k * 0.7548776662) % 1)), h);
    }
    double[][] neutral = { {0.96, 0.012}, {0.24, 0.03}, {0.66, 0.02} };
    for (int k = 0; k < neutrals; k++) out[count + k] = OkColor.fromLch(neutral[k][0], Math.min(c0, neutral[k][1]), h0);
    return out;
  }
}
