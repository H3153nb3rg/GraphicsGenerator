import java.util.*;

/**
 * Builds the layers of the prism style: centers with discs, rings, wedges and needles, on top of large faint shapes.
 * Every layer takes its color from the zone it lies in, shifted a little, so hundreds of overlaps stay in harmony.
 */
public class PrismScene {
  public final Settings s;
  public final Palette palette;
  public final ArrayList<Layer> layers = new ArrayList<Layer>();
  final ArrayList<Zone> zones;
  final float x0, y0, b, h, size;
  private final float lightContrast, warmCool, order, opacity, scale, softness;

  public PrismScene(Settings s) {
    this.s = s;
    palette = s.colors.palette();
    zones = s.activeZones();
    x0 = s.margin(); y0 = s.margin();
    b = s.widthMm - 2 * s.margin(); h = s.heightMm - 2 * s.margin();
    size = Math.min(b, h);
    lightContrast = s.value("light_contrast"); warmCool = s.value("warm_cool");
    opacity = s.value("layer_opacity"); scale = s.value("shape_size"); softness = s.value("softness_mm");
    order = s.order;
    build();
  }

  // ---------- zones ----------

  /** Writes warmth (-1..1), light (0..1) and hue (0..1) at a point in mm. The borders of the zones are slightly warped. */
  void zoneAt(float x, float y, float[] out) {
    int n = s.seedColor * 17;
    float wx = x + (Renderer.noise(x * 0.012f, y * 0.012f, n + 1) - 0.5f) * size * 0.22f;
    float wy = y + (Renderer.noise(x * 0.012f, y * 0.012f, n + 9) - 0.5f) * size * 0.22f;
    float sum = 1e-6f, warmth = 0, light = 0.5e-6f;
    for (Zone z : zones) {
      float dx = (wx - x0 - z.x * b) / size, dy = (wy - y0 - z.y * h) / size;
      float w = (float) Math.exp(-(dx * dx + dy * dy) / (2 * z.size * z.size)) + 1e-5f / (0.01f + dx * dx + dy * dy);
      sum += w; warmth += w * z.warmth; light += w * z.light;
    }
    out[0] = Settings.clamp(warmth / sum * warmCool, -1.2f, 1.2f);
    out[1] = Settings.clamp(0.5f + (light / sum - 0.5f) * lightContrast, 0, 1);
    out[2] = Renderer.clamp01((Renderer.noise(x * 0.009f, y * 0.009f, n + 40) - 0.5f) * 2.2f + 0.5f);
  }

  /** Color for warmth, light and hue from the ramps of the palette. */
  void color(float warmth, float light, float hue, float[] out) {
    float[][][][] ramps = palette.ramps();
    float t = Renderer.clamp01(light) * 4, w = Renderer.smooth(0.5f + warmth * 1.05f), u = Renderer.clamp01(hue);
    int i = Math.min(3, (int) t);
    t -= i;
    for (int k = 0; k < 3; k++) {
      float cool = tone(ramps[0], i, t, u, k);
      float warm = tone(ramps[1], i, t, u, k);
      out[k] = lerp(cool, warm, w);
    }
  }

  /** Blends between neighboring ramps (hue 0..1) and between two steps of lightness. */
  private static float tone(float[][][] ramps, int step, float t, float hue, int channel) {
    float v = hue * (ramps.length - 1);
    int m = Math.min(ramps.length - 2, (int) v);
    return lerp(lerp(ramps[m][step][channel], ramps[m][step + 1][channel], t), lerp(ramps[m + 1][step][channel], ramps[m + 1][step + 1][channel], t), v - m);
  }

  static float lerp(float a, float b, float t) { return a + (b - a) * t; }

  // ---------- layers ----------

  private Random own(int id) {
    Random q = new Random(s.seedLayout * 67867967L + id * 7177L);
    q.nextInt();
    return q;
  }

  private void build() {
    float count = s.value("layers"), rays = s.value("rays"), glow = s.value("glow");
    int hubs = Math.round(s.value("hubs"));

    // Centers: random with a minimum distance, pulled onto a grid by the order control
    float[] hx = new float[hubs], hy = new float[hubs], hr = new float[hubs];
    int columns = Math.max(1, Math.round((float) Math.sqrt(hubs * b / h))), rows = (hubs + columns - 1) / columns;
    for (int i = 0; i < hubs; i++) {
      Random q = own(100 + i);
      float best = -1;
      for (int k = 0; k < 8; k++) {
        float x = x0 + b * (-0.03f + 1.06f * q.nextFloat()), y = y0 + h * (-0.03f + 1.06f * q.nextFloat()), near = 1e9f;
        for (int j = 0; j < i; j++) near = Math.min(near, (float) Math.hypot(x - hx[j], y - hy[j]));
        if (near > best) { best = near; hx[i] = x; hy[i] = y; }
      }
      hr[i] = size * scale * (0.025f + 0.21f * (float) Math.pow(q.nextFloat(), 2.0));
    }
    float pull = Math.max(0, order - 0.6f) / 0.4f;
    for (int i = 0; i < hubs; i++) {
      hx[i] = lerp(hx[i], x0 + b * (i % columns + 0.5f) / columns, pull);
      hy[i] = lerp(hy[i], y0 + h * (i / columns + 0.5f) / rows, pull);
    }

    ArrayList<Layer> glows = new ArrayList<Layer>();
    for (int i = 0; i < count; i++) {
      Random q = own(10000 + i);
      float growth = Math.min(1, count - i);
      Layer a;
      float kind = i / 60f < 1 ? q.nextFloat() * 0.999f : 2;       // the first layers are the large ground shapes
      if (kind < 1) {
        a = wedge(q, x0 + b * (-0.1f + 1.2f * q.nextFloat()), y0 + h * (-0.1f + 1.2f * q.nextFloat()), size * scale * (0.25f + 0.55f * q.nextFloat()), 0.45f, 0.2f, 1.3f);
        a.opacity = 0.10f + 0.22f * q.nextFloat();
        tint(a, q, 0.35f, 0.26f);
      } else {
        // Centers listed first carry more layers
        int c = Math.min(hubs - 1, (int) (hubs * Math.pow(q.nextFloat(), 1.4)));
        float r = hr[c], pick = q.nextFloat();
        boolean loose = q.nextFloat() < 0.3f;
        float x = loose ? x0 + b * q.nextFloat() : hx[c], y = loose ? y0 + h * q.nextFloat() : hy[c];
        if (loose) r = size * scale * (0.008f + 0.07f * (float) Math.pow(q.nextFloat(), 2.5));
        if (pick < rays * 0.35f) {
          // Needles: long and narrow
          a = wedge(q, x, y, Math.min(size * 0.75f, r * (1.2f + 4.5f * q.nextFloat()) + size * 0.03f), 0, 0.006f, 0.075f);
          if (q.nextFloat() < 0.5f) reverse(a);
          else if (q.nextFloat() < 0.25f) a.inner = a.outer * (0.1f + 0.5f * q.nextFloat());
          a.opacity = 0.16f + 0.5f * q.nextFloat() * q.nextFloat();
          tint(a, q, 0.45f, 0.5f);
        } else if (pick < rays) {
          a = wedge(q, x, y, Math.min(size * 0.7f, r * (0.8f + 2.4f * q.nextFloat()) + size * 0.02f), 0, 0.1f, 1.1f);
          if (q.nextFloat() < 0.35f) a.inner = a.outer * (0.15f + 0.55f * q.nextFloat());
          a.opacity = 0.12f + 0.75f * q.nextFloat() * q.nextFloat();
          tint(a, q, 0.4f, 0.4f);
        } else {
          // Discs and rings
          float spread = q.nextFloat() < 0.35f ? 0 : r * 1.3f;       // only some are concentric
          a = wedge(q, x + spread * (float) q.nextGaussian(), y + spread * (float) q.nextGaussian(), r * (0.25f + 1.15f * q.nextFloat()), 1, 0, 0);
          if (q.nextFloat() < 0.1f) a.inner = a.outer * (0.5f + 0.45f * q.nextFloat());
          a.opacity = 0.08f + 0.4f * q.nextFloat() * q.nextFloat();
          tint(a, q, 0.4f, 0.35f);
        }
      }
      a.opacity = Math.min(0.95f, a.opacity * opacity) * growth;
      layers.add(a);
    }

    // Clear discs on some centers: accents that give the eye a hold, some of them glowing
    for (int c = 0; c < hubs; c++) {
      Random q = own(500 + c);
      if (q.nextFloat() > 0.75f) continue;
      float r = Math.min(size * 0.17f, hr[c] * (0.3f + 0.75f * q.nextFloat())) + size * 0.008f;
      Layer a = wedge(q, hx[c], hy[c], r, 1, 0, 0);
      boolean accent = q.nextFloat() < 0.4f && r < size * 0.07f;
      a.mode = Layer.NORMAL;
      a.opacity = Math.min(0.97f, (accent ? 0.85f : 0.42f + 0.2f * q.nextFloat()) * (float) Math.sqrt(opacity));
      a.fadeIn = accent ? 1 : 0.75f + 0.25f * q.nextFloat(); a.fadeOut = 1;
      boolean lit = q.nextFloat() < 0.5f;
      a.light = lit ? 0.35f : accent ? 0.02f : -0.12f;
      a.warmth = accent ? (q.nextFloat() < 0.75f ? 1.3f : -1.3f) : 0.5f * (q.nextFloat() - 0.5f);
      a.hue = accent ? (q.nextFloat() - 0.4f) * 1.6f : 0;
      if (accent) a.ownLight = lerp(a.ownLight, lit ? 0.75f : 0.5f, 0.85f);
      layers.add(layers.size() - (int) (layers.size() * 0.15f * q.nextFloat()), a);
      if (lit && glow > 0) {
        Layer g = wedge(q, hx[c], hy[c], r * (2.6f + 2 * q.nextFloat()), 1, 0, 0);
        g.halo = true; g.mode = Layer.SCREEN; g.opacity = Math.min(1, glow * (accent ? 1.1f : 0.5f));
        g.fadeIn = g.fadeOut = 1; g.light = 0.35f; g.warmth = a.warmth * 0.5f;
        glows.add(g);
      }
    }
    layers.addAll(glows);
    for (Layer a : layers) a.done();
  }

  /** fullShare: probability of a full disc. The half opening angle lies between narrow and wide, in radians. */
  private Layer wedge(Random q, float x, float y, float r, float fullShare, float narrow, float wide) {
    Layer a = new Layer();
    a.cx = x; a.cy = y; a.outer = r;
    a.full = q.nextFloat() < fullShare;
    float step = (float) Math.PI / 6, angle = q.nextFloat() * 2 * (float) Math.PI;
    // High order snaps the directions to steps of 30 degrees
    a.angle = lerp(angle, Math.round(angle / step) * step, Math.max(0, order - 0.6f) / 0.4f);
    a.halfAngle = narrow + (wide - narrow) * q.nextFloat() * q.nextFloat();
    float side = q.nextFloat();
    a.fadeIn = side < 0.4f ? 0.15f + 0.5f * q.nextFloat() : 1;
    a.fadeOut = side > 0.6f ? 0.1f + 0.5f * q.nextFloat() : 1;
    // Some layers stay crisp even when the image gets soft
    a.blur = softness * (float) Math.pow(q.nextFloat(), 1.5) * 1.6f;
    float[] zone = new float[3];
    zoneAt(x, y, zone);
    a.ownWarmth = zone[0]; a.ownLight = zone[1];
    return a;
  }

  /** Turns a needle around: the wide end sits at the center, the tip points outwards. */
  private static void reverse(Layer a) {
    a.cx += Math.cos(a.angle) * a.outer; a.cy += Math.sin(a.angle) * a.outer;
    a.angle += Math.PI;
  }

  private void tint(Layer a, Random q, float warm, float light) {
    a.warmth = (float) q.nextGaussian() * warm * warmCool;
    a.light = (float) q.nextGaussian() * light * (0.4f + 0.6f * lightContrast);
    a.hue = (float) q.nextGaussian() * 0.4f;
    float m = q.nextFloat();
    a.mode = m < 0.6f ? Layer.NORMAL : a.light < 0 ? Layer.MULTIPLY : Layer.SCREEN;
  }
}
