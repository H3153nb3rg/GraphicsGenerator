import java.util.*;

/** Draws the prism style: hundreds of translucent layers over zones of light, shadow, warm and cool. */
public class PrismRenderer extends Renderer {
  static final float CELL_MM = 7;    // Colors are computed at the tile corners and interpolated in between

  final PrismScene scene;
  final float texture, saturation;

  public PrismRenderer(PrismScene scene) {
    super(scene.s);
    this.scene = scene;
    texture = s.value("texture");
    saturation = s.value("saturation");
  }

  @Override int tileSize(float px) { return Math.max(4, Math.min(96, Math.round(CELL_MM / px))); }

  @Override void renderTile(short[] out, int w, float ox, float oy, float px, int xa, int ya, int xe, int ye) {
    // Always span the full tile, so that neighboring tiles share the same corner colors
    int tile = tileSize(px);
    float ax = ox + xa * px, ay = oy + ya * px, span = tile * px;
    float half = span * 0.7072f, mx = ax + span / 2, my = ay + span / 2;

    float[][] zone = new float[4][3], ground = new float[4][3];
    for (int k = 0; k < 4; k++) {
      scene.zoneAt(ax + (k & 1) * span, ay + (k >> 1) * span, zone[k]);
      scene.color(zone[k][0], zone[k][1], zone[k][2], ground[k]);
    }

    ArrayList<Layer> near = new ArrayList<Layer>();
    for (Layer a : scene.layers) {
      float dx = mx - a.cx, dy = my - a.cy;
      if (a.distance(dx, dy, (float) Math.sqrt(dx * dx + dy * dy)) < half + a.blur + px) near.add(a);
    }
    int n = near.size();
    Layer[] layers = near.toArray(new Layer[0]);
    float[][][] colors = new float[n][4][3];
    for (int i = 0; i < n; i++) for (int k = 0; k < 4; k++) {
      Layer a = layers[i];
      // Half the zone at the center of the layer, half the zone at the pixel: large shapes keep the zones visible
      scene.color((zone[k][0] + a.ownWarmth) / 2 + a.warmth, (zone[k][1] + a.ownLight) / 2 + a.light, zone[k][2] + a.hue, colors[i][k]);
    }

    float[] c = new float[3];
    for (int yi = ya; yi < ye; yi++) for (int xi = xa; xi < xe; xi++) {
      float x = ox + (xi + 0.5f) * px, y = oy + (yi + 0.5f) * px;
      float frame = frame(x, y, px);
      if (frame <= 0) { c[0] = c[1] = c[2] = 1; store(out, (yi * w + xi) * 3, c); continue; }
      float u = (x - ax) / span, v = (y - ay) / span;
      for (int j = 0; j < 3; j++) c[j] = bilinear(ground, j, u, v);

      // Paint texture: cloudy brush marks that also modulate the layers
      float cloud = 0, brush = 0;
      if (texture > 0) {
        cloud = noise(x * 0.07f, y * 0.07f, s.seedTexture + 300) - 0.5f;
        brush = noise(x * 0.9f + y * 0.35f, y * 0.14f - x * 0.05f, s.seedTexture + 310) - 0.5f;
      }
      float wear = 1 + texture * (1.4f * cloud + 0.35f * brush);

      for (int i = 0; i < n; i++) {
        Layer a = layers[i];
        float dx = x - a.cx, dy = y - a.cy, r = (float) Math.sqrt(dx * dx + dy * dy);
        float o;
        if (a.halo) {
          float t = r / a.outer;
          if (t >= 1) continue;
          o = (1 - t) * (1 - t) * (1 - t) * a.opacity;
        } else {
          float blur = Math.max(px, a.blur), d = a.distance(dx, dy, r);
          if (d >= blur * 0.5f) continue;
          float t = (r - a.inner) / (a.outer - a.inner);
          t = clamp01(t);
          o = coverage(d, blur, Math.max(0.01f, a.width(r) / 2)) * a.opacity * (a.fadeIn + (a.fadeOut - a.fadeIn) * t) * wear;
        }
        if (o <= 0) continue;
        if (o > 1) o = 1;
        float[][] q = colors[i];
        for (int j = 0; j < 3; j++) {
          float col = bilinear(q, j, u, v);
          if (a.mode == Layer.MULTIPLY) c[j] *= 1 - o + o * (0.25f + 0.75f * col) ;
          else if (a.mode == Layer.SCREEN) c[j] = 1 - (1 - c[j]) * (1 - o * col * 0.8f);
          else c[j] += (col - c[j]) * o;
        }
      }

      // Tone curve: deeper shadows, brighter lights
      for (int j = 0; j < 3; j++) c[j] = curve(clamp01(c[j]));
      float grey = 0.3f * c[0] + 0.59f * c[1] + 0.11f * c[2], tone = 1 + texture * 0.2f * (brush * 0.5f + cloud);
      for (int j = 0; j < 3; j++) c[j] = clamp01((grey + (c[j] - grey) * saturation * 1.18f) * tone);
      finish(c, x, y, px, frame);
      store(out, (yi * w + xi) * 3, c);
    }
  }

  private static float curve(float v) { return v + 0.62f * (smooth(v * 1.04f) - v); }

  private static float bilinear(float[][] q, int j, float u, float v) {
    float top = q[0][j] + (q[1][j] - q[0][j]) * u, bottom = q[2][j] + (q[3][j] - q[2][j]) * u;
    return top + (bottom - top) * v;
  }
}
