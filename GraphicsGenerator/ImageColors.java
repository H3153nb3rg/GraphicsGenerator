import java.util.*;
import processing.data.*;

/**
 * The colors of a picture, reduced to at most 64 real colors with the share of the picture each stands for.
 * The settings keep this summary, not the picture. Same method as in the project Stripes.
 */
public final class ImageColors {
  static final int MAX = 64;
  private static final double CELL = 0.03;            // Oklab grid for the first grouping

  public final String name;
  public final int[] colors;
  public final double[] shares;
  private final double[][] labs;

  private ImageColors(String name, int[] colors, double[] shares) {
    this.name = name; this.colors = colors; this.shares = shares;
    labs = new double[colors.length][];
    for (int k = 0; k < colors.length; k++) labs[k] = OkColor.toLab(colors[k]);
  }

  private static final class Cell { double n, r, g, b; }

  /** Pixels as 0xAARRGGBB; mostly transparent ones are left out. */
  public static ImageColors of(String name, int[] argb) {
    LinkedHashMap<Long, Cell> grid = new LinkedHashMap<Long, Cell>();
    HashMap<Integer, Cell> seen = new HashMap<Integer, Cell>();   // same color, same cell: saves the conversion
    double total = 0;
    for (int p : argb) {
      if (p >>> 24 < 128) continue;
      Cell c = seen.get(p & 0xFFFFFF);
      if (c == null) {
        double[] lab = OkColor.toLab(p & 0xFFFFFF);
        long key = Math.round(lab[0] / CELL) * 1000000 + (Math.round(lab[1] / CELL) + 500) * 1000 + Math.round(lab[2] / CELL) + 500;
        c = grid.get(key);
        if (c == null) { c = new Cell(); grid.put(key, c); }
        seen.put(p & 0xFFFFFF, c);
      }
      c.n++; c.r += p >> 16 & 255; c.g += p >> 8 & 255; c.b += p & 255;
      total++;
    }
    if (total == 0) throw new IllegalArgumentException("the picture has no visible colors");
    int n = grid.size(), at = 0;
    int[] rgb = new int[n];
    double[][] lab = new double[n][];
    double[] weight = new double[n];
    for (Cell c : grid.values()) {
      rgb[at] = (int) Math.round(c.r / c.n) << 16 | (int) Math.round(c.g / c.n) << 8 | (int) Math.round(c.b / c.n);
      lab[at] = OkColor.toLab(rgb[at]);
      weight[at++] = c.n / total;
    }

    // k-means from the picked colors; each group is shown by the real color nearest its mean
    int[] picked = pick(lab, weight, MAX, 0.5);
    double[][] mean = new double[picked.length][];
    for (int k = 0; k < picked.length; k++) mean[k] = lab[picked[k]];
    double[] share = new double[picked.length];
    for (int round = 0; round < 6; round++) {
      double[][] sum = new double[picked.length][3];
      share = new double[picked.length];
      for (int q = 0; q < n; q++) {
        int m = nearest(mean, lab[q]);
        share[m] += weight[q];
        for (int x = 0; x < 3; x++) sum[m][x] += weight[q] * lab[q][x];
      }
      for (int m = 0; m < mean.length; m++)
        if (share[m] > 0) mean[m] = new double[] { sum[m][0] / share[m], sum[m][1] / share[m], sum[m][2] / share[m] };
    }
    ArrayList<Integer> groups = new ArrayList<Integer>();
    for (int m = 0; m < mean.length; m++) if (share[m] > 0) groups.add(m);
    final double[] s = share;
    groups.sort((a, b) -> Double.compare(s[b], s[a]));
    int[] colors = new int[groups.size()];
    double[] shares = new double[colors.length];
    for (int k = 0; k < colors.length; k++) {
      colors[k] = rgb[nearest(lab, mean[groups.get(k)])];
      shares[k] = share[groups.get(k)];
    }
    return new ImageColors(name, colors, shares);
  }

  /** Largest area first, then the color that adds most. Accent 0 goes by area, 1 only by how different a color is. */
  public int[] palette(int count, double accent) {
    int[] picked = pick(labs, shares, count, accent), out = new int[picked.length];
    for (int k = 0; k < out.length; k++) out[k] = colors[picked[k]];
    return out;
  }

  private static int[] pick(double[][] lab, double[] weight, int count, double accent) {
    int n = Math.min(count, lab.length), next = 0;
    for (int k = 1; k < lab.length; k++) if (weight[k] > weight[next]) next = k;
    double[] near = new double[lab.length];
    Arrays.fill(near, 9);
    int[] out = new int[n];
    for (int i = 0; i < n; i++) {
      out[i] = next;
      double best = -1;
      int q = 0;
      for (int k = 0; k < lab.length; k++) {
        near[k] = Math.min(near[k], distance(lab[k], lab[out[i]]));
        double score = near[k] * Math.pow(weight[k], 1 - accent);
        if (score > best) { best = score; q = k; }
      }
      if (best <= 0) return Arrays.copyOf(out, i + 1);     // nothing new left
      next = q;
    }
    return out;
  }

  private static int nearest(double[][] set, double[] x) {
    int best = 0;
    for (int k = 1; k < set.length; k++) if (distance(set[k], x) < distance(set[best], x)) best = k;
    return best;
  }

  private static double distance(double[] a, double[] b) {
    double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
    return x * x + y * y + z * z;
  }

  JSONObject toJson() {
    JSONObject o = new JSONObject();
    JSONArray c = new JSONArray(), s = new JSONArray();
    for (int k = 0; k < colors.length; k++) { c.append(OkColor.hex(colors[k])); s.append(shares[k]); }
    o.setString("name", name);
    o.setJSONArray("colors", c);
    o.setJSONArray("shares", s);
    return o;
  }

  static ImageColors fromJson(JSONObject o) {
    JSONArray c = o.getJSONArray("colors"), s = o.getJSONArray("shares");
    int n = Math.min(MAX, Math.min(c.size(), s.size()));
    if (n == 0) throw new IllegalArgumentException("Image without colors");
    int[] colors = new int[n];
    double[] shares = new double[n];
    for (int k = 0; k < n; k++) { colors[k] = OkColor.parseHex(c.getString(k)); shares[k] = s.getDouble(k); }
    return new ImageColors(o.getString("name", "Image"), colors, shares);
  }
}
