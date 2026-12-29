import java.util.*;

/**
 * Builds the list of shapes from the settings, in millimeters and without pixels.
 * The ordered composition comes first and is then disturbed.
 * All random values depend on the seeds only, never on the controls, so the motif stays recognizable while a slider moves.
 */
public class Scene {
  public final Settings s;
  public final Palette palette;
  public final ArrayList<Shape> shapes = new ArrayList<Shape>();
  /** Image area without the white margin. */
  public final float x0, y0, b, h;
  public final float floorY;

  private final Random random;
  private int nextId = 0;

  public Scene(Settings s) {
    this.s = s;
    palette = Palette.find(s.palette);
    x0 = s.margin(); y0 = s.margin();
    b = s.widthMm - 2 * s.margin();
    h = s.heightMm - 2 * s.margin();
    random = new Random(s.seedLayout * 7919L + 17);
    floorY = y0 + h * z(0.74f, 0.82f);
    ArrayList<Shape> base = composition();
    assignMotion(base);
    disturb(base);
  }

  private float z(float a, float e) { return a + (e - a) * random.nextFloat(); }
  private int n(int a, int e) { return a + random.nextInt(e - a + 1); }

  // ---------- ordered composition ----------

  private ArrayList<Shape> composition() {
    ArrayList<Shape> back = new ArrayList<Shape>(), block = new ArrayList<Shape>(), front = new ArrayList<Shape>(), lines = new ArrayList<Shape>();
    float m = Math.min(b, h * 0.7f) / 12;                 // Grid module
    boolean mirrored = random.nextBoolean();

    // Block of rectangles standing on the floor line
    float bw = m * n(7, 9), bh = m * n(6, 9);
    float bx = x0 + m * Math.round((b - bw) / m * z(0.35f, 0.65f));
    float by = floorY - bh;
    split(block, bx, by, bw, bh, m, 0);
    // Remove some fields at the top to form a silhouette
    for (int i = block.size() - 1; i >= 0; i--) {
      Shape f = block.get(i);
      boolean atTop = f.cy - f.hh < by + m * 0.5f;
      if (random.nextFloat() < 0.45f && atTop && block.size() > 5) block.remove(i);
    }
    float topEdge = floorY;
    for (Shape f : block) topEdge = Math.min(topEdge, f.cy - f.hh);

    // Large circles and an arch as a counterweight
    float r = m * z(2.3f, 3.0f);
    float kx = mirrored ? bx + bw - r * 0.7f : bx + r * 0.7f;
    float direction = mirrored ? -1 : 1;
    back.add(createShape(Shape.CIRCLE, kx, topEdge - r * z(0.2f, 0.7f), r, r, z(3, 5), 5));
    float archW = m * 1.5f * n(1, 2);
    float archH = (floorY - topEdge + m * z(1.5f, 2.5f)) / 2;   // stands on the floor line
    back.add(createShape(Shape.ARCH, kx - direction * r * 0.4f, floorY - archH, archW, Math.max(archH, archW), z(4, 7), 2));
    float r2 = r * z(0.55f, 0.68f);
    float ax = kx + direction * r * z(0.75f, 1.0f), ay = topEdge - r2 * z(0.1f, 0.5f);
    front.add(createShape(Shape.CIRCLE, ax, ay, r2, r2, z(12, 16), 1));
    float r3 = r2 * z(0.38f, 0.48f);
    front.add(createShape(Shape.CIRCLE, ax - direction * r2 * 0.45f, ay + r2 * 0.95f, r3, r3, z(17, 21), -1));
    float r4 = m * z(0.7f, 1.0f);
    float ex = mirrored ? x0 + b * z(0.08f, 0.2f) : x0 + b * z(0.8f, 0.92f);
    front.add(createShape(Shape.CIRCLE, ex, topEdge - m * z(1.5f, 4), r4, r4, z(8, 12), 3));

    // Small raised boxes on the grid lines
    int q = n(2, 3);
    for (int i = 0; i < q; i++) {
      float g = m * (random.nextBoolean() ? 1 : 0.5f);
      front.add(createShape(Shape.RECTANGLE, bx + m * n(1, Math.round(bw / m) - 1), floorY - m * n(1, 4), g, g * (random.nextBoolean() ? 1 : 0.6f), z(14, 24), 99));
    }

    // Small objects on the floor
    int k = n(3, 5);
    for (int i = 0; i < k; i++) {
      float g = m * z(0.35f, 0.8f), ox = x0 + b * z(0.06f, 0.94f);
      boolean inFront = random.nextFloat() < 0.6f;
      float oy = floorY + (inFront ? (y0 + h - floorY) * z(0.15f, 0.5f) : 0) - g;
      front.add(createShape(n(0, 2), ox, oy, g, g, z(6, 10), 99));
    }

    // Floor line, vertical and horizontal line groups
    lines.add(createLine(x0 + b / 2, floorY, b, 0.45f, false));
    int groups = 5;
    for (int i = 0; i < groups; i++) {
      boolean horizontal = i == 3;
      int count = horizontal ? n(2, 3) : i == 4 ? 1 : n(4, 7);
      float spacing = m * (horizontal ? 0.4f : z(0.3f, 0.5f));
      float gx = i == 4 ? ex : bx + m * n(0, Math.round(bw / m));
      float gy = horizontal ? floorY - m * n(1, 4) : floorY - m * z(1, 5);
      float len = m * z(3.5f, 6);
      for (int j = 0; j < count; j++) {
        float l = len * z(0.75f, 1.15f), v = m * z(-0.3f, 0.3f);
        Shape f = horizontal ? createLine(gx + v, gy + j * spacing, l * 1.4f, 0.35f, false) : createLine(gx + (j - count / 2f) * spacing, gy + v, l, 0.35f, true);
        f.opacity = i / (float) groups;                // Rank: from which value of the lines control it is visible
        lines.add(f);
      }
    }
    for (int i = 0; i < 3; i++) {
      Shape p = createShape(Shape.CIRCLE, x0 + b * z(0.05f, 0.95f), y0 + h * z(0.08f, 0.4f), 1.1f, 1.1f, 0, 0);
      p.color1 = p.color2 = palette.line; p.line = true; p.opacity = 0;
      lines.add(p);
    }

    ArrayList<Shape> all = new ArrayList<Shape>();
    ArrayList<Shape> far = new ArrayList<Shape>(), near = new ArrayList<Shape>();
    extras(far, near, bx + bw / 2, (topEdge - r + floorY) / 2, bw, floorY - topEdge + r, m);
    all.addAll(back); all.addAll(far); all.addAll(block); all.addAll(inlays(block, m));
    all.addAll(near); all.addAll(front); all.addAll(lines);
    return all;
  }

  private static final int[] BASIC_KINDS = {Shape.CIRCLE, Shape.RECTANGLE, Shape.RECTANGLE, Shape.ARCH};
  private static final int[] VARIED_KINDS = {Shape.TRIANGLE, Shape.TRIANGLE, Shape.CORNER_TRIANGLE, Shape.SEMICIRCLE, Shape.SEMICIRCLE, Shape.QUARTER_CIRCLE,
    Shape.RING, Shape.ARC_BAND, Shape.WAVE, Shape.WAVE, Shape.DIAMOND, Shape.TRAPEZOID, Shape.HEXAGON};

  /** Fits aspect ratio and orientation to the kind of shape. g = half width. */
  private static void fit(Shape f, int kind, float g, Random q) {
    f.kind = kind; f.hw = g; f.hh = g;
    float v = q.nextFloat();
    int turn = q.nextInt(4);
    if (kind == Shape.RECTANGLE) { if (v < 0.4f) f.hh = g * 0.5f; else if (v < 0.7f) f.hw = g * 0.4f; }
    else if (kind == Shape.ARCH) f.hh = g * (1 + v);
    else if (kind == Shape.SEMICIRCLE || kind == Shape.ARC_BAND) { f.hh = g / 2; f.quarterTurns = turn & 2; }
    else if (kind == Shape.WAVE) { f.hw = g * 1.7f; f.hh = g * 0.32f; }
    else if (kind == Shape.TRAPEZOID) { f.hh = g * 0.6f; f.quarterTurns = turn & 2; }
    else if (kind == Shape.TRIANGLE && v < 0.4f) { f.hh = g * 1.6f; f.quarterTurns = turn & 2; }
    else if (kind == Shape.TRIANGLE || kind == Shape.CORNER_TRIANGLE || kind == Shape.QUARTER_CIRCLE) f.quarterTurns = turn;
  }

  /** Random sequence of its own per object: adding objects does not change the existing ones. */
  private Random ownRandom(int id) {
    Random q = new Random(s.seedLayout * 49979687L + id * 6151L);
    q.nextInt();
    return q;
  }

  /** Extra overlapping objects around the block, aligned to half the grid module. */
  private void extras(ArrayList<Shape> far, ArrayList<Shape> near, float mx, float my, float bw, float bh, float m) {
    float count = s.value("count"), variety = s.value("variety");
    ArrayList<Shape> added = new ArrayList<Shape>();
    for (int i = 0; i < count; i++) {
      Random q = ownRandom(20000 + i);
      float growth = Math.min(1, count - i);
      // Few large shapes, many small ones
      float g = m * (0.35f + 2.6f * (float) Math.pow(q.nextFloat(), 2.2));
      float gx = (float) q.nextGaussian(), gy = (float) q.nextGaussian();
      int[] pool = q.nextFloat() < variety ? VARIED_KINDS : BASIC_KINDS;
      int kind = pool[q.nextInt(pool.length)];
      float spread = 0.42f + 0.2f * Math.min(1, count / 120);
      float cx = mx + gx * bw * spread, cy = my + gy * bh * spread * 0.85f;
      cx = x0 + Math.round((cx - x0) / (m / 2)) * m / 2;
      cy = floorY - Math.round((floorY - cy) / (m / 2)) * m / 2;
      cx = Settings.clamp(cx, x0 + m / 2, x0 + b - m / 2);
      cy = Settings.clamp(cy, y0 + m, y0 + h - m);
      Shape f = createShape(kind, cx, cy, g, g, 2 + 14 * q.nextFloat(), 99, 20000 + i);
      fit(f, kind, g * growth, q);
      added.add(f);
      // Concentric circles
      if (kind == Shape.CIRCLE && g > m && q.nextFloat() < 0.6f * variety) {
        Shape k = createShape(Shape.CIRCLE, cx, cy, g * 0.55f * growth, g * 0.55f * growth, 3, 99, 40000 + i);
        k.group = f.id;
        added.add(k);
      }
    }
    for (Shape f : added) (f.hw * f.hh > m * m * 1.4f ? far : near).add(f);
  }

  /** Figures inside the block fields: quarter circles, triangles, waves. */
  private ArrayList<Shape> inlays(ArrayList<Shape> block, float m) {
    ArrayList<Shape> out = new ArrayList<Shape>();
    float variety = s.value("variety");
    int[] kinds = {Shape.QUARTER_CIRCLE, Shape.CORNER_TRIANGLE, Shape.SEMICIRCLE, Shape.TRIANGLE, Shape.WAVE, Shape.RING, Shape.DIAMOND};
    for (Shape field : block) {
      Random q = ownRandom(30000 + field.id);
      if (q.nextFloat() > variety * 0.6f) continue;
      int kind = kinds[q.nextInt(kinds.length)];
      float g = Math.min(field.hw, field.hh);
      Shape f = createShape(kind, field.cx, field.cy, g, g, 2 + 3 * q.nextFloat(), 99, 30000 + field.id);
      fit(f, kind, g, q);
      if (kind == Shape.WAVE) { f.hw = field.hw; f.hh = Math.min(g * 0.4f, m * 0.4f); }
      if (kind == Shape.TRIANGLE) { f.hw = f.hh = g; }
      if (kind == Shape.RING || kind == Shape.DIAMOND) { f.hw *= 0.75f; f.hh *= 0.75f; }
      f.group = field.id;
      if (f.color1 == field.color1) { f.color1 = mix(f.color1, 0x000000, 0.25f); f.color2 = mix(f.color2, 0x000000, 0.25f); }
      out.add(f);
    }
    return out;
  }

  /** Splits a rectangle into fields on the module grid, preferably close to the golden ratio. */
  private void split(ArrayList<Shape> target, float x, float y, float w, float hgt, float m, int depth) {
    int nx = Math.round(w / m), ny = Math.round(hgt / m);
    boolean canX = nx >= 3, canY = ny >= 3;
    if (depth >= 4 || (!canX && !canY) || (depth >= 2 && random.nextFloat() < 0.35f)) {
      target.add(createShape(Shape.RECTANGLE, x + w / 2, y + hgt / 2, w / 2, hgt / 2, z(2, 11), 99));
      return;
    }
    boolean vertical = canX && (!canY || nx > ny || (nx == ny && random.nextBoolean()));
    float g = random.nextBoolean() ? 0.618f : 0.382f;
    if (vertical) {
      float t = m * Math.max(1, Math.min(nx - 1, Math.round(nx * g)));
      split(target, x, y, t, hgt, m, depth + 1);
      split(target, x + t, y, w - t, hgt, m, depth + 1);
    } else {
      float t = m * Math.max(1, Math.min(ny - 1, Math.round(ny * g)));
      split(target, x, y, w, t, m, depth + 1);
      split(target, x, y + t, w, hgt - t, m, depth + 1);
    }
  }

  private Shape createLine(float cx, float cy, float len, float strokeWidth, boolean vertical) {
    Shape f = new Shape();
    f.kind = Shape.RECTANGLE; f.line = true; f.id = nextId++; f.group = f.id;
    f.cx = cx; f.cy = cy;
    f.hw = (vertical ? strokeWidth : len) / 2;
    f.hh = (vertical ? len : strokeWidth) / 2;
    f.color1 = f.color2 = palette.line;
    f.opacity = 0;
    return f;
  }

  /** role: palette color index, -1 = light tone, 99 = picked at random. */
  private Shape createShape(int kind, float cx, float cy, float hw, float hh, float elevation, int role) {
    return createShape(kind, cx, cy, hw, hh, elevation, role, nextId++);
  }

  private Shape createShape(int kind, float cx, float cy, float hw, float hh, float elevation, int role, int id) {
    Shape f = new Shape();
    f.kind = kind; f.cx = cx; f.cy = cy; f.hw = hw; f.hh = hh; f.elevation = elevation; f.id = id; f.group = id;
    Random pick = new Random(s.seedColor * 104729L + f.id * 31L);
    pick.nextInt();
    int c, k = palette.shapes.length;
    if (role == -1) c = palette.lightTone();
    else if (role == 99) c = pick.nextFloat() < (id >= 20000 ? 0.12f : 0.28f) ? palette.lightTone() : palette.shapes[pick.nextInt(k)];
    else c = palette.shapes[(role + (s.seedColor - 1) * 2) % k];
    float contrast = 0.04f + 0.10f * pick.nextFloat();
    f.color1 = mix(c, 0xFFFFFF, contrast);
    f.color2 = mix(c, 0x000000, contrast * 0.7f);
    if (c != palette.lightTone() && pick.nextFloat() < 0.3f) f.color2 = mix(c, palette.shapes[pick.nextInt(k)], 0.45f);
    return f;
  }

  static int mix(int a, int b, float t) {
    int r = 0;
    for (int sh = 16; sh >= 0; sh -= 8) {
      float va = (a >> sh) & 255, vb = (b >> sh) & 255;
      r |= Math.round(va + (vb - va) * t) << sh;
    }
    return r;
  }

  // ---------- motion per layer ----------

  private static final int ANGLE_LAYERS = 3;

  /**
   * Blurs the lower layers and keeps the upper ones crisp. The deeper a shape lies, the stronger its motion.
   * The blurred part is split into three layers, each turned by the angle step against the one below.
   */
  private void assignMotion(ArrayList<Shape> base) {
    float motion = s.value("motion_mm"), share = s.value("blurred_layers");
    float angle = s.value("motion_deg"), step = s.value("angle_step");
    if (motion <= 0 || share <= 0) return;
    ArrayList<Shape> solids = new ArrayList<Shape>(), lines = new ArrayList<Shape>();
    for (Shape f : base) (f.line ? lines : solids).add(f);

    // A group takes the depth of its lowest member, so inlays stay with their field
    HashMap<Integer, Float> depth = new HashMap<Integer, Float>();
    for (int i = 0; i < solids.size(); i++)
      if (!depth.containsKey(solids.get(i).group)) depth.put(solids.get(i).group, i / (float) solids.size());

    int top = 0;
    for (int i = 0; i < solids.size(); i++) {
      Shape f = solids.get(i);
      float below = share - depth.get(f.group);
      if (below <= 0) continue;
      top = i + 1;
      f.motion = motion * (share >= 1 ? 1 : Math.min(1, 0.45f + 1.2f * below / share));
      int layer = Math.min(ANGLE_LAYERS - 1, (int) (ANGLE_LAYERS * depth.get(f.group) / share));
      double a = Math.toRadians(angle + layer * step);
      f.wx = (float) Math.cos(a); f.wy = (float) Math.sin(a);
    }
    // Lines become grey veils: they belong to the blurred part, below the crisp shapes
    for (Shape f : lines) f.motion = motion;
    base.clear();
    base.addAll(solids.subList(0, top)); base.addAll(lines); base.addAll(solids.subList(top, solids.size()));
  }

  // ---------- disturbance ----------

  private void disturb(ArrayList<Shape> base) {
    float offset = s.value("offset"), turn = s.value("rotation"), sizeSpread = s.value("size_spread");
    float explosion = s.value("explosion"), scale = s.value("shape_size");
    float lines = s.value("lines"), baseOpacity = s.value("opacity");
    float size = Math.min(b, h);

    for (Shape f : base) {
      // Shapes of one group (field and inlay, concentric circles) move together
      Random q = new Random(s.seedLayout * 32452843L + f.group * 977L);
      q.nextInt();
      float gx = (float) q.nextGaussian(), gy = (float) q.nextGaussian(), gr = (float) q.nextGaussian(), gs = (float) q.nextGaussian(), ga = q.nextFloat();
      f.momentum = (0.5f + 0.9f * q.nextFloat()) * (q.nextFloat() < 0.75f ? 1 : -1);
      if (f.line) {
        boolean isFloorLine = f.hw > b * 0.4f;
        if (!isFloorLine && f.opacity >= lines) continue;
        f.opacity = 0.92f;
        // Lines stay straight and only shift across their own direction
        if (!isFloorLine) { if (f.hh > f.hw) f.cx += gx * offset * size * 0.05f; else f.cy += gx * offset * size * 0.05f; }
      } else {
        f.opacity = baseOpacity;
        float g = scale * (float) Math.exp(gs * 0.5f * sizeSpread);
        f.hw *= g; f.hh *= g;
        // mostly sideways
        f.cx += gx * offset * size * 0.11f;
        f.cy += gy * offset * size * 0.05f;
        f.rotation = gr * turn * 0.8f;
      }
      f.prepare();
      float a = f.line ? 0 : Settings.clamp(explosion * 1.5f - ga * 0.7f, 0, 1);
      ArrayList<Shape> fragments = a > 0 ? explode(f, a, q, size) : null;
      shapes.add(f);
      if (fragments != null) shapes.addAll(fragments);
    }
  }

  /** Breaks a shape into cells, starting from one side. Released cells drift away as fragments. */
  private ArrayList<Shape> explode(Shape f, float a, Random q, float size) {
    float len = Math.max(f.hw, f.hh);
    float cell = Math.max(f.line ? 4 : 2.2f, 2 * len / (f.line ? 12 : 9 + q.nextInt(5)));
    f.cell = cell;
    f.nx = Math.max(1, (int) Math.ceil(2 * f.hw / cell));
    f.ny = Math.max(1, (int) Math.ceil(2 * f.hh / cell));
    f.missing = new boolean[f.nx * f.ny];
    double wi = q.nextFloat() * 2 * Math.PI;
    float rx = (float) Math.cos(wi), ry = (float) Math.sin(wi);
    ArrayList<Shape> fragments = new ArrayList<Shape>();
    for (int j = 0; j < f.ny; j++) for (int i = 0; i < f.nx; i++) {
      float h1 = q.nextFloat(), h2 = q.nextFloat(), h3 = q.nextFloat(), h4 = q.nextFloat(), h5 = q.nextFloat();
      float lx = (i + 0.5f - f.nx / 2f) * cell, ly = (j + 0.5f - f.ny / 2f) * cell;
      float side = 0.5f + 0.5f * (lx * rx + ly * ry) / f.radius();   // 1 = the side that breaks up first
      float release = a * 1.25f - (1 - side) * 0.9f - h1 * 0.35f;
      if (release <= 0) continue;
      f.missing[j * f.nx + i] = true;
      if (f.outline(lx, ly) > 0 || h2 > 0.7f) continue;    // some disappear completely
      Shape t = new Shape();
      t.kind = f.kind == Shape.CIRCLE && h3 < 0.35f ? Shape.CIRCLE : Shape.RECTANGLE;
      float g = cell / 2 * (1 - 0.55f * Math.min(1, release) * h4);
      t.hw = Math.min(g, f.hw); t.hh = Math.min(g, f.hh);
      float spread = release * release * size * 0.3f * (0.3f + h5) + release * cell * 0.4f;
      double ri = wi + (h3 - 0.5f) * 1.6;
      t.cx = f.cx + lx * f.cos - ly * f.sin + spread * (float) Math.cos(ri + f.rotation);
      t.cy = f.cy + lx * f.sin + ly * f.cos + spread * (float) Math.sin(ri + f.rotation);
      t.rotation = f.rotation + (h2 - 0.35f) * release * 3;
      t.elevation = f.line ? 0 : f.elevation * (0.3f + 0.7f * h4);
      int c = mix(f.color1, f.color2, Settings.clamp(0.5f + ly / (2 * f.hh), 0, 1));
      t.color1 = t.color2 = c;
      t.momentum = f.momentum; t.motion = f.motion; t.wx = f.wx; t.wy = f.wy; t.opacity = f.opacity; t.line = f.line; t.id = f.id * 1009 + j * f.nx + i;
      t.prepare();
      fragments.add(t);
    }
    return fragments;
  }
}
