import java.util.concurrent.atomic.*;
import java.util.stream.*;

/** Renders any region of an image at any resolution, 16 bits per channel, in parallel tiles. Each style has its own subclass. */
public abstract class Renderer {
  final Settings s;
  final float grain;
  /** Progress 0..1, for display. */
  public volatile float progress = 0;
  public volatile boolean cancelled = false;

  Renderer(Settings s) {
    this.s = s;
    grain = s.value("grain");
  }

  public static Renderer create(Settings s) {
    return s.isPrism() ? new PrismRenderer(new PrismScene(s)) : new ReliefRenderer(new Scene(s));
  }

  abstract void renderTile(short[] out, int w, float ox, float oy, float px, int xa, int ya, int xe, int ye);

  int tileSize(float px) { return 96; }

  /** Interleaved RGB, 16 bit. px = pixel size in mm, ox/oy = top left corner in mm. */
  public short[] render(final float ox, final float oy, final float px, final int w, final int h) {
    final short[] out = new short[Math.multiplyExact(Math.multiplyExact(w, h), 3)];
    final int tile = tileSize(px);
    final int kx = (w + tile - 1) / tile, ky = (h + tile - 1) / tile;
    final AtomicInteger done = new AtomicInteger();
    IntStream.range(0, kx * ky).parallel().forEach(k -> {
      if (cancelled) return;
      int x0 = (k % kx) * tile, y0 = (k / kx) * tile;
      renderTile(out, w, ox, oy, px, x0, y0, Math.min(w, x0 + tile), Math.min(h, y0 + tile));
      progress = done.incrementAndGet() / (float) (kx * ky);
    });
    return cancelled ? null : out;
  }

  /** Share of the image at this pixel: 0 on the white margin, 1 inside, with a clean, sharp edge. */
  float frame(float x, float y, float px) {
    float m = s.margin();
    if (m <= 0) return 1;
    float inside = Math.min(Math.min(x - m, s.widthMm - m - x), Math.min(y - m, s.heightMm - m - y));
    return clamp01(inside / px + 0.5f);
  }

  /** Adds grain and the white margin. */
  void finish(float[] c, float x, float y, float px, float frame) {
    // Grain is sized in mm so that preview and print match
    if (grain > 0) {
      float kg = Math.max(0.12f, px);
      int ix = (int) (x / kg), iy = (int) (y / kg);
      float g = (hash(ix, iy, s.seedTexture) - 0.5f) + (noise(x * 1.3f, y * 1.3f, s.seedTexture + 77) - 0.5f) * 0.8f;
      g *= grain * (0.12f / kg * 0.5f + 0.5f);
      for (int i = 0; i < 3; i++) c[i] += g;
    }
    for (int i = 0; i < 3; i++) c[i] = 1 + (clamp01(c[i]) - 1) * frame;
  }

  static void store(short[] out, int o, float[] c) {
    for (int i = 0; i < 3; i++) {
      float v = c[i];
      out[o + i] = (short) (int) (v <= 0 ? 0 : v >= 1 ? 65535 : v * 65535 + 0.5f);
    }
  }

  /** Coverage at distance d with transition width b. Shapes thinner than the transition get paler accordingly. */
  static float coverage(float d, float b, float thickness) {
    if (d >= b * 0.5f) return 0;
    float v = smooth(0.5f - d / b);
    if (thickness * 2 < b) v = Math.max(0, v - smooth(0.5f - (d + 2 * thickness) / b));
    return v;
  }

  static float clamp01(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  static float smooth(float t) { t = clamp01(t); return t * t * (3 - 2 * t); }
  static float channel(int c, int i) { return ((c >> (16 - 8 * i)) & 255) / 255f; }

  static float hash(int x, int y, int n) {
    int q = x * 374761393 + y * 668265263 + n * 1274126177;
    q = (q ^ (q >>> 13)) * 1274126177;
    q = (q ^ (q >>> 15)) * 0x5bd1e995;
    return ((q ^ (q >>> 16)) & 0xffff) / 65535f;
  }

  static float value(float x, float y, int n) {
    int i = (int) Math.floor(x), j = (int) Math.floor(y);
    float u = smooth(x - i), v = smooth(y - j);
    float a = hash(i, j, n), b = hash(i + 1, j, n), c = hash(i, j + 1, n), d = hash(i + 1, j + 1, n);
    return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v;
  }

  /** Noise from four octaves, 0..1. */
  static float noise(float x, float y, int n) {
    return (value(x, y, n) * 8 + value(x * 2.1f, y * 2.1f, n + 1) * 4 + value(x * 4.3f, y * 4.3f, n + 2) * 2 + value(x * 8.9f, y * 8.9f, n + 3)) / 15;
  }
}
