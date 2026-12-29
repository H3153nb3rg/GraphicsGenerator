import java.util.*;

/**
 * Baut aus Settings die Liste der Formen, in Millimetern und ohne Pixel.
 * Zuerst entsteht die geordnete Komposition, danach wird sie gestoert.
 * Alle Zufallswerte haengen nur an den Seeds, nie an den Reglern: So bleibt das Motiv beim Schieben erkennbar.
 */
public class Szene {
  public final Settings s;
  public final Palette palette;
  public final ArrayList<Form> formen = new ArrayList<Form>();
  /** Bildflaeche ohne weissen Rand. */
  public final float x0, y0, b, h;
  public final float bodenY;

  private final Random zufall;
  private int nummer = 0;

  public Szene(Settings s) {
    this.s = s;
    palette = Palette.finde(s.palette);
    x0 = s.rand(); y0 = s.rand();
    b = s.breiteMm - 2 * s.rand();
    h = s.hoeheMm - 2 * s.rand();
    zufall = new Random(s.seedAnordnung * 7919L + 17);
    bodenY = y0 + h * z(0.74f, 0.82f);
    ArrayList<Form> basis = komposition();
    stoeren(basis);
  }

  private float z(float a, float e) { return a + (e - a) * zufall.nextFloat(); }
  private int n(int a, int e) { return a + zufall.nextInt(e - a + 1); }

  // ---------- geordnete Komposition ----------

  private ArrayList<Form> komposition() {
    ArrayList<Form> hinten = new ArrayList<Form>(), block = new ArrayList<Form>(), vorn = new ArrayList<Form>(), linien = new ArrayList<Form>();
    float m = Math.min(b, h * 0.7f) / 12;                 // Modul des Rasters
    boolean spiegel = zufall.nextBoolean();

    // Block aus Rechtecken, der auf der Bodenlinie steht
    float bw = m * n(7, 9), bh = m * n(6, 9);
    float bx = x0 + m * Math.round((b - bw) / m * z(0.35f, 0.65f));
    float by = bodenY - bh;
    teile(block, bx, by, bw, bh, m, 0);
    // Einzelne Felder oben entfernen, damit eine Silhouette entsteht
    for (int i = block.size() - 1; i >= 0; i--) {
      Form f = block.get(i);
      boolean oben = f.cy - f.hh < by + m * 0.5f;
      if (zufall.nextFloat() < 0.45f && oben && block.size() > 5) block.remove(i);
    }
    float oberkante = bodenY;
    for (Form f : block) oberkante = Math.min(oberkante, f.cy - f.hh);

    // Grosse Kreise und ein Bogen als Gegengewicht
    float r = m * z(2.3f, 3.0f);
    float kx = spiegel ? bx + bw - r * 0.7f : bx + r * 0.7f;
    float richtung = spiegel ? -1 : 1;
    hinten.add(form(Form.KREIS, kx, oberkante - r * z(0.2f, 0.7f), r, r, z(3, 5), 5));
    float bogenB = m * 1.5f * n(1, 2);
    float bogenH = (bodenY - oberkante + m * z(1.5f, 2.5f)) / 2;   // steht auf der Bodenlinie
    hinten.add(form(Form.BOGEN, kx - richtung * r * 0.4f, bodenY - bogenH, bogenB, Math.max(bogenH, bogenB), z(4, 7), 2));
    float r2 = r * z(0.55f, 0.68f);
    float ax = kx + richtung * r * z(0.75f, 1.0f), ay = oberkante - r2 * z(0.1f, 0.5f);
    vorn.add(form(Form.KREIS, ax, ay, r2, r2, z(12, 16), 1));
    float r3 = r2 * z(0.38f, 0.48f);
    vorn.add(form(Form.KREIS, ax - richtung * r2 * 0.45f, ay + r2 * 0.95f, r3, r3, z(17, 21), -1));
    float r4 = m * z(0.7f, 1.0f);
    float ex = spiegel ? x0 + b * z(0.08f, 0.2f) : x0 + b * z(0.8f, 0.92f);
    vorn.add(form(Form.KREIS, ex, oberkante - m * z(1.5f, 4), r4, r4, z(8, 12), 3));

    // Vorspringende kleine Quader auf den Rasterlinien
    int q = n(2, 3);
    for (int i = 0; i < q; i++) {
      float g = m * (zufall.nextBoolean() ? 1 : 0.5f);
      vorn.add(form(Form.RECHTECK, bx + m * n(1, Math.round(bw / m) - 1), bodenY - m * n(1, 4), g, g * (zufall.nextBoolean() ? 1 : 0.6f), z(14, 24), 99));
    }

    // Kleine Objekte am Boden
    int k = n(3, 5);
    for (int i = 0; i < k; i++) {
      float g = m * z(0.35f, 0.8f), ox = x0 + b * z(0.06f, 0.94f);
      boolean davor = zufall.nextFloat() < 0.6f;
      float oy = bodenY + (davor ? (y0 + h - bodenY) * z(0.15f, 0.5f) : 0) - g;
      vorn.add(form(n(0, 2), ox, oy, g, g, z(6, 10), 99));
    }

    // Bodenlinie, senkrechte und waagerechte Liniengruppen
    linien.add(strich(x0 + b / 2, bodenY, b, 0.45f, false));
    int gruppen = 5;
    for (int i = 0; i < gruppen; i++) {
      boolean waag = i == 3;
      int anzahl = waag ? n(2, 3) : i == 4 ? 1 : n(4, 7);
      float abst = m * (waag ? 0.4f : z(0.3f, 0.5f));
      float gx = i == 4 ? ex : bx + m * n(0, Math.round(bw / m));
      float gy = waag ? bodenY - m * n(1, 4) : bodenY - m * z(1, 5);
      float lang = m * z(3.5f, 6);
      for (int j = 0; j < anzahl; j++) {
        float l = lang * z(0.75f, 1.15f), v = m * z(-0.3f, 0.3f);
        Form f = waag ? strich(gx + v, gy + j * abst, l * 1.4f, 0.35f, false) : strich(gx + (j - anzahl / 2f) * abst, gy + v, l, 0.35f, true);
        f.deckkraft = i / (float) gruppen;                // Rang: ab welchem Linienregler sichtbar
        linien.add(f);
      }
    }
    for (int i = 0; i < 3; i++) {
      Form p = form(Form.KREIS, x0 + b * z(0.05f, 0.95f), y0 + h * z(0.08f, 0.4f), 1.1f, 1.1f, 0, 0);
      p.farbe1 = p.farbe2 = palette.linie; p.linie = true; p.deckkraft = 0;
      linien.add(p);
    }

    ArrayList<Form> alle = new ArrayList<Form>();
    alle.addAll(hinten); alle.addAll(block); alle.addAll(vorn); alle.addAll(linien);
    return alle;
  }

  /** Teilt ein Rechteck auf dem Modulraster in Felder, bevorzugt nahe am Goldenen Schnitt. */
  private void teile(ArrayList<Form> ziel, float x, float y, float w, float hoch, float m, int tiefe) {
    int nx = Math.round(w / m), ny = Math.round(hoch / m);
    boolean kannX = nx >= 3, kannY = ny >= 3;
    if (tiefe >= 4 || (!kannX && !kannY) || (tiefe >= 2 && zufall.nextFloat() < 0.35f)) {
      ziel.add(form(Form.RECHTECK, x + w / 2, y + hoch / 2, w / 2, hoch / 2, z(2, 11), 99));
      return;
    }
    boolean senkrecht = kannX && (!kannY || nx > ny || (nx == ny && zufall.nextBoolean()));
    float g = zufall.nextBoolean() ? 0.618f : 0.382f;
    if (senkrecht) {
      float t = m * Math.max(1, Math.min(nx - 1, Math.round(nx * g)));
      teile(ziel, x, y, t, hoch, m, tiefe + 1);
      teile(ziel, x + t, y, w - t, hoch, m, tiefe + 1);
    } else {
      float t = m * Math.max(1, Math.min(ny - 1, Math.round(ny * g)));
      teile(ziel, x, y, w, t, m, tiefe + 1);
      teile(ziel, x, y + t, w, hoch - t, m, tiefe + 1);
    }
  }

  private Form strich(float cx, float cy, float laenge, float staerke, boolean senkrecht) {
    Form f = new Form();
    f.typ = Form.RECHTECK; f.linie = true; f.id = nummer++;
    f.cx = cx; f.cy = cy;
    f.hw = (senkrecht ? staerke : laenge) / 2;
    f.hh = (senkrecht ? laenge : staerke) / 2;
    f.farbe1 = f.farbe2 = palette.linie;
    f.deckkraft = 0;
    return f;
  }

  /** rolle: Index der Palettenfarbe, -1 = heller Ton, 99 = frei gewuerfelt. */
  private Form form(int typ, float cx, float cy, float hw, float hh, float hoehe, int rolle) {
    Form f = new Form();
    f.typ = typ; f.cx = cx; f.cy = cy; f.hw = hw; f.hh = hh; f.hoehe = hoehe; f.id = nummer++;
    Random farbe = new Random(s.seedFarbe * 104729L + f.id * 31L);
    farbe.nextInt();
    int c, k = palette.formen.length;
    if (rolle == -1) c = palette.hell();
    else if (rolle == 99) c = farbe.nextFloat() < 0.28f ? palette.hell() : palette.formen[farbe.nextInt(k)];
    else c = palette.formen[(rolle + (s.seedFarbe - 1) * 2) % k];
    float hub = 0.04f + 0.10f * farbe.nextFloat();
    f.farbe1 = misch(c, 0xFFFFFF, hub);
    f.farbe2 = misch(c, 0x000000, hub * 0.7f);
    if (c != palette.hell() && farbe.nextFloat() < 0.3f) f.farbe2 = misch(c, palette.formen[farbe.nextInt(k)], 0.45f);
    return f;
  }

  static int misch(int a, int b, float t) {
    int r = 0;
    for (int sh = 16; sh >= 0; sh -= 8) {
      float va = (a >> sh) & 255, vb = (b >> sh) & 255;
      r |= Math.round(va + (vb - va) * t) << sh;
    }
    return r;
  }

  // ---------- Stoerung ----------

  private void stoeren(ArrayList<Form> basis) {
    float versatz = s.wert("versatz"), dreh = s.wert("drehung"), streu = s.wert("groessenstreuung");
    float dichte = s.wert("dichte"), aufl = s.wert("aufloesung"), gross = s.wert("formgroesse");
    float linien = s.wert("linien"), deck = s.wert("deckkraft");
    float mass = Math.min(b, h);

    // Zusaetzliche Formen: Kopien aus der Komposition, die mit der Dichte nacheinander aufwachsen
    ArrayList<Form> alle = new ArrayList<Form>();
    Random extra = new Random(s.seedAnordnung * 15485863L + 3);
    int anzahl = basis.size();
    for (int i = 0; i < anzahl; i++) {
      Form f = basis.get(i);
      alle.add(f);
      for (int j = 0; j < 2; j++) {
        float ab = extra.nextFloat() * 0.95f, qx = extra.nextFloat(), qy = extra.nextFloat(), qs = 0.25f + 0.6f * extra.nextFloat(), qh = extra.nextFloat();
        float wuchs = Settings.grenzen((dichte - ab) / 0.12f, 0, 1);
        if (wuchs <= 0 || (f.linie && f.hw > b * 0.4f)) continue;
        Form e = kopie(f);
        e.id = 10000 + i * 10 + j;
        e.cx = x0 + b * (0.04f + 0.92f * qx);
        e.cy = y0 + h * (0.05f + 0.9f * qy);
        e.hoehe = f.linie ? 0 : 3 + 22 * qh;
        if (f.linie) {                                    // Strichstaerke behalten, nur Laenge aendern
          if (e.hw > e.hh) e.hw *= wuchs * 1.2f; else e.hh *= wuchs * 1.2f;
        } else { e.hw *= qs * wuchs; e.hh *= qs * wuchs; }
        alle.add(e);
      }
    }

    for (Form f : alle) {
      Random q = new Random(s.seedAnordnung * 32452843L + f.id * 977L);
      q.nextInt();
      float gx = (float) q.nextGaussian(), gy = (float) q.nextGaussian(), gr = (float) q.nextGaussian(), gs = (float) q.nextGaussian(), ga = q.nextFloat();
      boolean bodenlinie = f.linie && f.hw > b * 0.4f;
      if (f.linie) {
        if (!bodenlinie && f.deckkraft >= linien) continue;
        f.deckkraft = 0.92f;
      } else {
        f.deckkraft = deck;
        f.hw *= gross; f.hh *= gross;
        float g = (float) Math.exp(gs * 0.5f * streu);
        f.hw *= g; f.hh *= g;
      }
      f.cx += gx * versatz * mass * 0.13f * (bodenlinie ? 0 : 1);
      f.cy += gy * versatz * mass * 0.13f * (bodenlinie ? 0.3f : 1);
      f.drehung = gr * dreh * (bodenlinie ? 0.12f : 0.8f);
      f.fertig();

      float a = Settings.grenzen(aufl * 1.5f - ga * 0.7f, 0, 1);
      ArrayList<Form> splitter = a > 0 ? aufloesen(f, a, q, mass) : null;
      formen.add(f);
      if (splitter != null) formen.addAll(splitter);
    }
  }

  private static Form kopie(Form f) {
    Form e = new Form();
    e.typ = f.typ; e.hw = f.hw; e.hh = f.hh; e.farbe1 = f.farbe1; e.farbe2 = f.farbe2;
    e.linie = f.linie; e.deckkraft = f.deckkraft;
    return e;
  }

  /** Loest eine Form von einer Seite her in Zellen auf. Herausgefallene Zellen treiben als Splitter weg. */
  private ArrayList<Form> aufloesen(Form f, float a, Random q, float mass) {
    float laenge = Math.max(f.hw, f.hh);
    float zelle = Math.max(f.linie ? 4 : 2.2f, 2 * laenge / (f.linie ? 12 : 9 + q.nextInt(5)));
    f.zelle = zelle;
    f.nx = Math.max(1, (int) Math.ceil(2 * f.hw / zelle));
    f.ny = Math.max(1, (int) Math.ceil(2 * f.hh / zelle));
    f.fehlt = new boolean[f.nx * f.ny];
    double wi = q.nextFloat() * 2 * Math.PI;
    float rx = (float) Math.cos(wi), ry = (float) Math.sin(wi);
    ArrayList<Form> teile = new ArrayList<Form>();
    for (int j = 0; j < f.ny; j++) for (int i = 0; i < f.nx; i++) {
      float h1 = q.nextFloat(), h2 = q.nextFloat(), h3 = q.nextFloat(), h4 = q.nextFloat(), h5 = q.nextFloat();
      float lx = (i + 0.5f - f.nx / 2f) * zelle, ly = (j + 0.5f - f.ny / 2f) * zelle;
      float seite = 0.5f + 0.5f * (lx * rx + ly * ry) / f.radius();   // 1 = Seite, die zuerst zerfaellt
      float los = a * 1.25f - (1 - seite) * 0.9f - h1 * 0.35f;
      if (los <= 0) continue;
      f.fehlt[j * f.nx + i] = true;
      if (f.umriss(lx, ly) > 0 || h2 > 0.7f) continue;    // ein Teil verschwindet ganz
      Form t = new Form();
      t.typ = f.typ == Form.KREIS && h3 < 0.35f ? Form.KREIS : Form.RECHTECK;
      float g = zelle / 2 * (1 - 0.55f * Math.min(1, los) * h4);
      t.hw = Math.min(g, f.hw); t.hh = Math.min(g, f.hh);
      float weit = los * los * mass * 0.3f * (0.3f + h5) + los * zelle * 0.4f;
      double ri = wi + (h3 - 0.5f) * 1.6;
      t.cx = f.cx + lx * f.cos - ly * f.sin + weit * (float) Math.cos(ri + f.drehung);
      t.cy = f.cy + lx * f.sin + ly * f.cos + weit * (float) Math.sin(ri + f.drehung);
      t.drehung = f.drehung + (h2 - 0.35f) * los * 3;
      t.hoehe = f.linie ? 0 : f.hoehe * (0.3f + 0.7f * h4);
      int c = misch(f.farbe1, f.farbe2, Settings.grenzen(0.5f + ly / (2 * f.hh), 0, 1));
      t.farbe1 = t.farbe2 = c;
      t.deckkraft = f.deckkraft; t.linie = f.linie; t.id = f.id * 1009 + j * f.nx + i;
      t.fertig();
      teile.add(t);
    }
    return teile;
  }
}
