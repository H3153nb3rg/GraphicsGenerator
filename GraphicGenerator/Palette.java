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
  };

  public static Palette find(String name) {
    for (Palette p : ALL) if (p.name.equals(name)) return p;
    return ALL[0];
  }

  public int lightTone() { return shapes[shapes.length - 1]; }
}
