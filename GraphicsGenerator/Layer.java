/** One translucent layer of the prism style: a disc, a ring, or a wedge of either, measured from its center. */
public class Layer {
  public static final int NORMAL = 0, MULTIPLY = 1, SCREEN = 2;

  public float cx, cy;               // Center in mm
  public float inner, outer;         // Radii in mm
  public boolean full = true;        // Full circle, no wedge
  public float angle, halfAngle;     // Wedge direction and half opening in radians, at most a quarter turn
  public float opacity;
  public float fadeIn = 1, fadeOut = 1;   // Opacity factors at the inner and the outer radius
  public boolean halo;               // Soft glow without an edge
  public float blur;                 // Width of the edge transition in mm
  public int mode = NORMAL;
  public float warmth, light, hue;   // Offsets against the zone colors
  public float ownWarmth, ownLight;  // Zone values at the center

  private float cos, sin, cosHalf, sinHalf;

  void done() {
    cos = (float) Math.cos(angle); sin = (float) Math.sin(angle);
    cosHalf = (float) Math.cos(halfAngle); sinHalf = (float) Math.sin(halfAngle);
  }

  /** Signed distance to the outline, never larger than the true distance outside. */
  float distance(float dx, float dy, float r) {
    float d = r - outer;
    if (inner > 0) d = Math.max(d, inner - r);
    if (!full) d = Math.max(d, Math.abs(dy * cos - dx * sin) * cosHalf - (dx * cos + dy * sin) * sinHalf);
    return d;
  }

  /** Width of the shape at radius r, so that thin needles get paler instead of thicker. */
  float width(float r) { return full ? outer - inner : Math.min(outer - inner, 2 * r * sinHalf); }
}
