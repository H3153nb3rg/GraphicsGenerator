/** A flat shape in millimeters. Provides the signed distance to its outline (negative = inside). */
public class Shape {
  public static final int CIRCLE = 0, RECTANGLE = 1, ARCH = 2, TRIANGLE = 3, CORNER_TRIANGLE = 4,
    SEMICIRCLE = 5, QUARTER_CIRCLE = 6, RING = 7, ARC_BAND = 8, WAVE = 9, DIAMOND = 10, TRAPEZOID = 11, HEXAGON = 12;
  public static final int KIND_COUNT = 13;

  // Polygon corners, relative to the half extents
  private static final float[][] CORNERS = new float[KIND_COUNT][];
  static {
    CORNERS[TRIANGLE] = new float[] {0, -1, 1, 1, -1, 1};
    CORNERS[CORNER_TRIANGLE] = new float[] {-1, -1, 1, 1, -1, 1};
    CORNERS[DIAMOND] = new float[] {0, -1, 1, 0, 0, 1, -1, 0};
    CORNERS[TRAPEZOID] = new float[] {-0.5f, -1, 0.5f, -1, 1, 1, -1, 1};
    CORNERS[HEXAGON] = new float[] {-0.5f, -0.87f, 0.5f, -0.87f, 1, 0, 0.5f, 0.87f, -0.5f, 0.87f, -1, 0};
  }

  public int kind;
  public float cx, cy, hw, hh;        // Center and half extents
  public float rotation;              // Radians
  public float elevation;             // Height above the ground in mm, drives the shadow
  public int color1, color2;          // Gradient from top to bottom
  public float opacity = 1;
  public boolean line;                // Thin line: no rim light, no fraying
  public int quarterTurns;            // Quarter turns; odd values only if hw == hh
  public float momentum = 1;          // Length factor and sign of the motion
  public float motion;                // Motion blur of this shape in mm, 0 = crisp
  public float wx = 1, wy = 0;        // Direction of the motion
  public int group;                   // Shapes of one group move together
  public int id;                      // Seeds a noise field of its own for each shape

  // Missing cells while the shape explodes
  float cell;
  int nx, ny;
  boolean[] missing;

  float cos = 1, sin = 0;
  private float[] corners;

  /** Call after the size and rotation are final. */
  void prepare() {
    cos = (float) Math.cos(rotation);
    sin = (float) Math.sin(rotation);
    float[] e = CORNERS[kind];
    if (e == null) return;
    corners = new float[e.length];
    for (int i = 0; i < e.length; i += 2) { corners[i] = e[i] * hw; corners[i + 1] = e[i + 1] * hh; }
  }

  /** Smaller half extent, needed for correct coverage of very thin shapes. */
  float thickness() {
    if (kind == RING || kind == ARC_BAND) return hw * BAND / 2;
    if (kind == WAVE) return hh * 0.35f;
    return Math.min(hw, hh);
  }

  static final float BAND = 0.3f;    // Width of ring and arc band, relative to the radius

  float radius() { return (float) Math.sqrt(hw * hw + hh * hh); }

  float distance(float x, float y) {
    float dx = x - cx, dy = y - cy;
    float lx = dx * cos + dy * sin, ly = -dx * sin + dy * cos;
    float d = outline(lx, ly);
    return missing == null ? d : Math.max(d, gapDistance(lx, ly));
  }

  float outline(float lx, float ly) {
    for (int i = 0; i < quarterTurns; i++) { float t = lx; lx = ly; ly = -t; }
    if (corners != null) return polygon(lx, ly);
    if (kind == SEMICIRCLE) {          // Bulge at the top, height = half the width
      float y = ly - hh;
      return Math.max((float) Math.sqrt(lx * lx + y * y) - hw, y);
    }
    if (kind == QUARTER_CIRCLE) {
      float x = lx + hw, y = ly - hh;
      return Math.max((float) Math.sqrt(x * x + y * y) - 2 * hw, Math.max(-x, y));
    }
    if (kind == RING) {
      float b = hw * BAND / 2;
      return Math.abs((float) Math.sqrt(lx * lx + ly * ly) - hw + b) - b;
    }
    if (kind == ARC_BAND) {
      float b = hw * BAND / 2, y = ly - hh;
      return Math.max(Math.abs((float) Math.sqrt(lx * lx + y * y) - hw + b) - b, y);
    }
    if (kind == WAVE) {
      float a = hh * 0.65f, k = (float) Math.PI * 2 / Math.max(hh * 4, 1);
      float w = k * lx, s = a * (float) Math.sin(w), c = a * k * (float) Math.cos(w);
      return Math.max((Math.abs(ly - s) - hh * 0.35f) / (float) Math.sqrt(1 + c * c), Math.abs(lx) - hw);
    }
    if (kind == CIRCLE) return (float) Math.sqrt(lx * lx + ly * ly) - hw;
    if (kind == ARCH) {
      // Semicircle on top, straight sides below
      float my = -hh + hw;
      if (ly < my) return (float) Math.sqrt(lx * lx + (ly - my) * (ly - my)) - hw;
    }
    float ax = Math.abs(lx) - hw, ay = Math.abs(ly) - hh;
    if (kind == ARCH && ly < 0) ay = -1e6f;
    float ex = Math.max(ax, 0), ey = Math.max(ay, 0);
    return (float) Math.sqrt(ex * ex + ey * ey) + Math.min(Math.max(ax, ay), 0);
  }

  /** Exact distance to a closed polygon. */
  private float polygon(float x, float y) {
    float best = Float.MAX_VALUE;
    boolean inside = false;
    int n = corners.length;
    for (int i = 0, j = n - 2; i < n; j = i, i += 2) {
      float ex = corners[j] - corners[i], ey = corners[j + 1] - corners[i + 1];
      float wx = x - corners[i], wy = y - corners[i + 1];
      float t = Math.max(0, Math.min(1, (wx * ex + wy * ey) / (ex * ex + ey * ey)));
      float bx = wx - ex * t, by = wy - ey * t;
      best = Math.min(best, bx * bx + by * by);
      if ((corners[i + 1] > y) != (corners[j + 1] > y) && x < ex * (y - corners[i + 1]) / ey + corners[i]) inside = !inside;
    }
    float d = (float) Math.sqrt(best);
    return inside ? -d : d;
  }

  boolean isMissing(int i, int j) {
    // Outside the grid counts as empty, otherwise a hairline would remain along the outline
    return i < 0 || j < 0 || i >= nx || j >= ny || missing[j * nx + i];
  }

  /** Distance to the missing cells: positive in a gap, negative in cells that still stand. */
  float gapDistance(float lx, float ly) {
    float gx = (lx + nx * cell / 2) / cell, gy = (ly + ny * cell / 2) / cell;
    int i = (int) Math.floor(gx), j = (int) Math.floor(gy);
    boolean empty = isMissing(i, j);
    float fx = (gx - i) * cell, fy = (gy - j) * cell, m = cell;
    if (isMissing(i - 1, j) != empty) m = Math.min(m, fx);
    if (isMissing(i + 1, j) != empty) m = Math.min(m, cell - fx);
    if (isMissing(i, j - 1) != empty) m = Math.min(m, fy);
    if (isMissing(i, j + 1) != empty) m = Math.min(m, cell - fy);
    return empty ? m : -m;
  }

  /** Gradient position at a point, 0 at the top to 1 at the bottom. */
  float gradient(float x, float y) {
    float ly = -(x - cx) * sin + (y - cy) * cos;
    float t = 0.5f + ly / (2 * hh);
    return t < 0 ? 0 : t > 1 ? 1 : t;
  }
}
