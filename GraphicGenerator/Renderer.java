import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/** Renders any region of the scene at any resolution, 16 bits per channel, in parallel tiles. */
public class Renderer {
  static final int TILE = 96;
  static final int SHADOW_STEPS = 14;           // Samples along the shadow
  static final int MOTION_STEPS = 12;            // Samples along the motion
  static final float RIM = 0.45f;        // Width of the rim light in mm

  final Scene scene;
  final Settings s;
  final float edge, fray, grain, shadow, lx, ly;
  /** Motion blur of the ground: length in mm and direction. Shapes carry their own. Then grey share and pigment mix. */
  final float motion, wx, wy, greyVeil, pigment;
  /** Progress 0..1, for display. */
  public volatile float progress = 0;
  public volatile boolean cancelled = false;

  public Renderer(Scene scene) {
    this.scene = scene; s = scene.s;
    edge = s.value("blur_mm"); fray = s.value("fray_mm"); grain = s.value("grain");
    shadow = s.value("shadow_strength");
    double w = Math.toRadians(s.value("light_deg"));
    motion = s.value("motion_mm") * Math.min(1, s.value("blurred_layers") * 1.5f); greyVeil = s.value("grey_veil"); pigment = s.value("pigment_mix");
    double wr = Math.toRadians(s.value("motion_deg"));
    wx = (float) Math.cos(wr); wy = (float) Math.sin(wr);
    // Direction in which the shadow falls. 0 degrees = right, 90 degrees = down.
    lx = (float) Math.cos(w) * s.value("shadow_length");
    ly = (float) Math.sin(w) * s.value("shadow_length");
  }

  /** Interleaved RGB, 16 bit. px = pixel size in mm, ox/oy = top left corner in mm. */
  public short[] render(final float ox, final float oy, final float px, final int w, final int h) {
    final short[] out = new short[Math.multiplyExact(Math.multiplyExact(w, h), 3)];
    final int kx = (w + TILE - 1) / TILE, ky = (h + TILE - 1) / TILE;
    final AtomicInteger done = new AtomicInteger();
    IntStream.range(0, kx * ky).parallel().forEach(k -> {
      if (cancelled) return;
      int x0 = (k % kx) * TILE, y0 = (k / kx) * TILE;
      renderTile(out, w, ox, oy, px, x0, y0, Math.min(w, x0 + TILE), Math.min(h, y0 + TILE));
      progress = done.incrementAndGet() / (float) (kx * ky);
    });
    return cancelled ? null : out;
  }

  private void renderTile(short[] out, int w, float ox, float oy, float px, int xa, int ya, int xe, int ye) {
    // Only shapes whose body or shadow touches the tile
    float ax = ox + xa * px, ay = oy + ya * px, ex = ox + xe * px, ey = oy + ye * px;
    ArrayList<Shape> near = new ArrayList<Shape>();
    for (Shape f : scene.shapes) {
      float r = f.radius() + edge + fray + px + f.elevation * 0.8f + f.motion * 2.4f;
      float sx = lx * f.elevation, sy = ly * f.elevation;
      if (f.cx + r + Math.max(0, sx) < ax || f.cx - r + Math.min(0, sx) > ex) continue;
      if (f.cy + r + Math.max(0, sy) < ay || f.cy - r + Math.min(0, sy) > ey) continue;
      near.add(f);
    }
    Shape[] fs = near.toArray(new Shape[0]);
    float[] c = new float[3];
    for (int y = ya; y < ye; y++) for (int x = xa; x < xe; x++) {
      shadePixel(c, fs, ox + (x + 0.5f) * px, oy + (y + 0.5f) * px, px);
      int o = (y * w + x) * 3;
      for (int i = 0; i < 3; i++) {
        float v = c[i];
        out[o + i] = (short) (int) (v <= 0 ? 0 : v >= 1 ? 65535 : v * 65535 + 0.5f);
      }
    }
  }

  private void shadePixel(float[] c, Shape[] fs, float x, float y, float px) {
    // White margin: clean, sharp image edge
    float inside = Math.min(Math.min(x - scene.x0, scene.x0 + scene.b - x), Math.min(y - scene.y0, scene.y0 + scene.h - y));
    float frame = s.margin() <= 0 ? 1 : clamp01(inside / px + 0.5f);
    if (frame <= 0) { c[0] = c[1] = c[2] = 1; return; }

    // Ground and floor
    float along = x * wx + y * wy, across = -x * wy + y * wx;
    float softness = Math.max(edge + motion * 0.35f, px);
    float t = smooth((y - scene.floorY) / (2 * softness) + 0.5f);
    float upper = clamp01((y - scene.y0) / (scene.floorY - scene.y0));
    float lower = clamp01((y - scene.floorY) / (scene.y0 + scene.h - scene.floorY));
    for (int i = 0; i < 3; i++) {
      float g = channel(scene.palette.ground, i) * (1.0f - 0.05f * upper);
      float b = channel(scene.palette.floor, i) * (1.0f - 0.04f * lower);
      c[i] = g + (b - g) * t;
    }
    if (motion > 0) {                      // Wide, faint brush strokes in the ground
      float stroke = (noise(across * 0.09f, along * 0.008f, s.seedTexture + 501) - 0.5f) * Math.min(1, motion / 40) * 0.11f;
      for (int i = 0; i < 3; i++) c[i] *= 1 + stroke;
    }

    float blur = Math.max(px, edge * 2);
    for (Shape f : fs) {
      float motion = f.motion, wx = f.wx, wy = f.wy;
      float motionShare = motion <= 0 ? 0 : 0.5f + 0.5f * Math.min(1, motion / 50);
      if (f.line) { line(c, f, x, y, px); continue; }
      float d = f.distance(x, y);
      if (fray > 0 && Math.abs(d) < fray + blur)
        d += (noise(x * 0.045f, y * 0.045f, s.seedTexture * 131 + f.id) - 0.5f) * 2 * fray;

      // Coverage: sharp core plus the veil left by the motion
      float core = coverage(d, blur, f.thickness()), a = core, streak = 0.5f;
      if (motion > 0 && d < motion * 2.4f + blur) {
        streak = noise((-x * wy + y * wx) * 0.35f, (x * wx + y * wy) * 0.006f, s.seedTexture * 37 + f.id);
        float travel = motion * f.momentum * (0.15f + 1.5f * streak), reach = Math.abs(travel);
        if (d > -reach - blur && d < reach + blur) {
          float sum = 0, weightSum = 0, bz = blur + reach / MOTION_STEPS * 1.6f;
          for (int i = 0; i < MOTION_STEPS; i++) {
            float q = (i + 0.5f) / MOTION_STEPS, w = (1 - q) * (1 - q * 0.4f);
            sum += w * coverage(f.distance(x - wx * travel * q, y - wy * travel * q), bz, f.thickness());
            weightSum += w;
          }
          a = core * (1 - motionShare) + sum / weightSum * motionShare;
        }
      }

      // Shadow: paler and softer along the light direction
      if (shadow > 0 && f.elevation > 0) {
        float range = f.elevation * (Math.abs(lx) + Math.abs(ly) + 0.8f) + blur + motion * 0.5f;
        if (d < range) {
          float lit = 1;
          float jitter = hash(Float.floatToIntBits(x), Float.floatToIntBits(y), 5);  // breaks up banding
          for (int i = 0; i < SHADOW_STEPS; i++) {
            float q = (i + jitter) / SHADOW_STEPS, lift = q * f.elevation;
            float ds = f.distance(x - lx * lift, y - ly * lift);
            float bw = blur + lift * 0.9f + motion * 0.7f;
            lit -= coverage(ds, bw, f.thickness()) * (1 - q) * 2 / SHADOW_STEPS;
          }
          // Hardly any shadow below the shape's own translucent area, otherwise mixed colors turn muddy
          float shade = 1 - shadow * (1 - 0.5f * Math.min(1, motion / 60)) * f.opacity * (1 - Math.max(0, lit)) * (1 - 0.85f * a);
          for (int i = 0; i < 3; i++) c[i] *= shade;
        }
      }
      if (a <= 0.0005f) continue;

      float v = f.gradient(x, y), rim = 0;
      // Rim light: narrow band, bright towards the light, dark away from it
      if (edge < 1 && motion < 8 && d < blur && d > -RIM * 2 && f.thickness() > 2) {
        float len = (float) Math.sqrt(lx * lx + ly * ly);
        if (len > 0) {
          float e = 0.2f, dn = (f.distance(x + lx / len * e, y + ly / len * e) - f.distance(x - lx / len * e, y - ly / len * e)) / (2 * e);
          dn = Math.max(-1, Math.min(1, dn));      // the distance jumps at cell borders
          rim = -dn * 0.16f * (1 - edge) * (1 - motion / 8) * clamp01(2 + d / RIM);
        }
      }
      float r0 = channel(f.color1, 0) + (channel(f.color2, 0) - channel(f.color1, 0)) * v;
      float g0 = channel(f.color1, 1) + (channel(f.color2, 1) - channel(f.color1, 1)) * v;
      float b0 = channel(f.color1, 2) + (channel(f.color2, 2) - channel(f.color1, 2)) * v;
      float luminance = 0.3f * r0 + 0.59f * g0 + 0.11f * b0;
      float desaturation = motion <= 0 ? 0 : greyVeil * (1 - 0.6f * a);          // the veil is greyer than the core
      float o = a * f.opacity * (motion > 0 ? (1 - 0.12f * Math.min(1, motion / 60)) * (1 - Math.min(0.5f, motion / 80) * (1 - streak)) : 1);
      for (int i = 0; i < 3; i++) {
        float q = i == 0 ? r0 : i == 1 ? g0 : b0;
        q += (luminance - q) * desaturation;
        q = rim > 0 ? q + (1 - q) * rim : q * (1 + rim);
        // Glaze: mixes like pigment, yellow over blue turns green. At full opacity the pure color remains.
        float below = Math.max(0.02f, c[i]), above = Math.max(0.02f, q);
        float plain = below + (q - below) * o, glaze = 1 / ((1 - o) / below + o / above);
        c[i] = plain + (glaze - plain) * pigment;
      }
    }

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

  /** Line: sharp only without motion. With motion it leaves a grey veil across its own direction. */
  private void line(float[] c, Shape f, float x, float y, float px) {
    float motion = f.motion;
    float sharpness = clamp01(1 - motion / 5);
    float a = 0;
    if (sharpness > 0) a = sharpness * coverage(f.distance(x, y), Math.max(px, Math.min(edge * 2, 0.5f)), f.thickness()) * f.opacity;
    if (motion > 0 && f.kind == Shape.RECTANGLE && f.radius() < scene.b * 0.4f) {
      boolean vertical = f.hh > f.hw;
      float across = vertical ? x - f.cx : y - f.cy, along = vertical ? y - f.cy : x - f.cx, half = Math.max(f.hw, f.hh);
      float n = noise(along * 0.3f, across * 0.02f, s.seedTexture * 53 + f.id);
      float reach = Math.min(motion, 45) * (0.5f + 0.7f * n) * (f.momentum < 0 ? -1 : 1);
      float t = across / reach;
      if (t > -0.08f && t < 1) {
        float endFade = smooth((half - Math.abs(along)) / (4 + motion * 0.3f) + 0.5f);
        float stroke = t < 0 ? 1 + t / 0.08f : (1 - t) * (1 - t);
        a = Math.max(a, stroke * endFade * 0.22f * Math.min(1, motion / 6));
      }
    }
    if (a <= 0) return;
    float luminance = 0.3f * channel(f.color1, 0) + 0.59f * channel(f.color1, 1) + 0.11f * channel(f.color1, 2);
    for (int i = 0; i < 3; i++) {
      float q = channel(f.color1, i);
      q += (luminance - q) * greyVeil;
      c[i] += (q - c[i]) * a;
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
