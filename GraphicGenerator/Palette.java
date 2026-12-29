/** Fixed palettes. Order: ground, floor, line, then shape colors (the last one is the light tone). */
public class Palette {
  public final String name;
  public final int ground, floor, line;
  public final int[] shapes;

  Palette(String name, int ground, int floor, int line, int... shapes) {
    this.name = name; this.ground = ground; this.floor = floor; this.line = line; this.shapes = shapes;
  }

  public static final Palette[] ALL = {
    new Palette("Coral", 0xF3E3C3, 0xFFF6DF, 0x2B3644, 0xE96A5C, 0xF6B24E, 0x5F93A8, 0x2F3C4C, 0xBDB19C, 0x6E6D6A, 0xFDFAF2),
    new Palette("Patina",  0xD9D6CB, 0xE6E1D4, 0x2A2420, 0xA9793F, 0x5B3A22, 0x3E5B58, 0x1F2B2B, 0x8FA39B, 0xC7A878, 0xEFEBE0),
    new Palette("Night",   0x1C2430, 0x263141, 0xE9DFC8, 0xD9694A, 0xE3B05A, 0x3F7C8C, 0x4B5A73, 0x8C4A5B, 0x10161F, 0xEDE4D0),
    new Palette("Graphite", 0xECEAE6, 0xF8F7F4, 0x1E1E1E, 0x2B2B2B, 0x6F6F6D, 0xA8A6A1, 0xC9382B, 0x4A4C50, 0xD4D1CA, 0xFFFFFF),
    new Palette("Spectrum", 0xDDE6F0, 0xF4EFE6, 0x0B2A33, 0xE8262E, 0xFFB31F, 0x0F7F8C, 0x1A78B0, 0xF07A24, 0x06323A, 0xF0ECFA),
  };

  private float[][][] ramps;

  /**
   * Color ramps for the prism style, dark to light in five steps:
   * [0] first cool, [1] second cool, [2] first warm, [3] second warm tone.
   */
  synchronized float[][][] ramps() {
    if (ramps != null) return ramps;
    int[][] steps = new int[4][];
    if (name.equals("Spectrum")) {
      steps[0] = new int[] {0x03181A, 0x06444A, 0x0E8090, 0x74BFC6, 0xDDF0F2};
      steps[1] = new int[] {0x051526, 0x0A4672, 0x1880BA, 0xA3B6EC, 0xE8E6FC};
      steps[2] = new int[] {0x241006, 0x8C3E10, 0xF58E18, 0xFFCB40, 0xFFF3CC};
      steps[3] = new int[] {0x22070C, 0x7C1420, 0xEC2430, 0xFF8A5C, 0xFFDDCA};
    } else {
      // The two coolest and the two warmest shape colors, without the light tone
      Integer[] sorted = new Integer[shapes.length - 1];
      for (int i = 0; i < sorted.length; i++) sorted[i] = shapes[i];
      java.util.Arrays.sort(sorted, (a, b) -> warmth(a) - warmth(b));
      int[] picks = {sorted[0], sorted[1], sorted[sorted.length - 1], sorted[sorted.length - 2]};
      for (int i = 0; i < 4; i++) {
        int c = picks[i];
        steps[i] = new int[] {Scene.mix(c, 0x05080C, 0.85f), Scene.mix(c, 0x05080C, 0.5f), c, Scene.mix(c, lightTone(), 0.55f), Scene.mix(c, 0xFFFFFF, 0.85f)};
      }
    }
    float[][][] out = new float[4][5][3];
    for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++) for (int k = 0; k < 3; k++) out[i][j][k] = Renderer.channel(steps[i][j], k);
    return ramps = out;
  }

  private static int warmth(int c) { return ((c >> 16) & 255) - (c & 255); }

  public static Palette find(String name) {
    for (Palette p : ALL) if (p.name.equals(name)) return p;
    return ALL[0];
  }

  public int lightTone() { return shapes[shapes.length - 1]; }
}
