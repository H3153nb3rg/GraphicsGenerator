/** Feste Farbpaletten. Reihenfolge: Grund, Boden, Linie, dann Formfarben (die letzte ist der helle Ton). */
public class Palette {
  public final String name;
  public final int grund, boden, linie;
  public final int[] formen;

  Palette(String name, int grund, int boden, int linie, int... formen) {
    this.name = name; this.grund = grund; this.boden = boden; this.linie = linie; this.formen = formen;
  }

  public static final Palette[] ALLE = {
    new Palette("Koralle", 0xF3E3C3, 0xFFF6DF, 0x2B3644, 0xE96A5C, 0xF6B24E, 0x5F93A8, 0x2F3C4C, 0xBDB19C, 0x6E6D6A, 0xFDFAF2),
    new Palette("Patina",  0xD9D6CB, 0xE6E1D4, 0x2A2420, 0xA9793F, 0x5B3A22, 0x3E5B58, 0x1F2B2B, 0x8FA39B, 0xC7A878, 0xEFEBE0),
    new Palette("Nacht",   0x1C2430, 0x263141, 0xE9DFC8, 0xD9694A, 0xE3B05A, 0x3F7C8C, 0x4B5A73, 0x8C4A5B, 0x10161F, 0xEDE4D0),
    new Palette("Graphit", 0xECEAE6, 0xF8F7F4, 0x1E1E1E, 0x2B2B2B, 0x6F6F6D, 0xA8A6A1, 0xC9382B, 0x4A4C50, 0xD4D1CA, 0xFFFFFF),
  };

  public static Palette finde(String name) {
    for (Palette p : ALLE) if (p.name.equals(name)) return p;
    return ALLE[0];
  }

  public int hell() { return formen[formen.length - 1]; }
}
