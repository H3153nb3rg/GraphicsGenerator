/** Conversions between sRGB and Oklab / OKLCH, where equal steps look about equally large. */
public final class OkColor {
  private OkColor() { }

  static double toLinear(int channel) {
    double v = channel / 255.0;
    return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
  }

  static int toChannel(double v) {
    v = Math.max(0, Math.min(1, v));
    return (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055));
  }

  /** Lightness 0..1, a, b. */
  public static double[] toLab(int rgb) {
    double r = toLinear(rgb >> 16 & 255), g = toLinear(rgb >> 8 & 255), b = toLinear(rgb & 255);
    double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
    double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
    double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
    return new double[] {
      0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
      1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
      0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s };
  }

  private static double[] linear(double light, double a, double b) {
    double l = light + 0.3963377774 * a + 0.2158037573 * b, m = light - 0.1055613458 * a - 0.0638541728 * b, s = light - 0.0894841775 * a - 1.2914855480 * b;
    l = l * l * l; m = m * m * m; s = s * s * s;
    return new double[] {
      4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
      -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
      -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s };
  }

  static boolean inGamut(double light, double a, double b) {
    for (double v : linear(light, a, b)) if (v < -0.0005 || v > 1.0005) return false;
    return true;
  }

  /** Lightness, chroma and hue in degrees. */
  public static double[] toLch(int rgb) {
    double[] lab = toLab(rgb);
    return new double[] { lab[0], Math.hypot(lab[1], lab[2]), (Math.toDegrees(Math.atan2(lab[2], lab[1])) + 360) % 360 };
  }

  /** The strongest chroma sRGB can show at this lightness and hue. */
  public static double maxChroma(double light, double hue) {
    double c = Math.cos(Math.toRadians(hue)), s = Math.sin(Math.toRadians(hue)), low = 0, high = 0.4;
    for (int k = 0; k < 14; k++) {
      double middle = (low + high) / 2;
      if (inGamut(light, middle * c, middle * s)) low = middle; else high = middle;
    }
    return low;
  }

  /** Chroma is reduced until the color fits into sRGB; lightness and hue stay. */
  public static int fromLch(double light, double chroma, double hue) {
    light = Math.max(0, Math.min(1, light));
    double c = Math.cos(Math.toRadians(hue)), s = Math.sin(Math.toRadians(hue));
    if (!inGamut(light, chroma * c, chroma * s)) chroma = Math.min(chroma, maxChroma(light, hue));
    double[] v = linear(light, chroma * c, chroma * s);
    return toChannel(v[0]) << 16 | toChannel(v[1]) << 8 | toChannel(v[2]);
  }

  public static String hex(int rgb) { return String.format("#%06X", rgb & 0xFFFFFF); }

  /** Null if the text is not a color such as #D7263D. */
  public static Integer parseHex(String text) {
    String t = text == null ? "" : text.trim();
    if (t.startsWith("#")) t = t.substring(1);
    return t.matches("[0-9a-fA-F]{6}") ? Integer.valueOf(Integer.parseInt(t, 16)) : null;
  }
}
