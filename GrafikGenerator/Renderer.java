import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/** Rechnet einen Ausschnitt der Szene in beliebiger Aufloesung, 16 Bit je Kanal, parallel in Kacheln. */
public class Renderer {
  static final int KACHEL = 96;
  static final int STUFEN = 14;           // Abtastungen entlang des Schattens
  static final float SAUM = 0.45f;        // Breite des Kantenlichts in mm

  final Szene sz;
  final Settings s;
  final float kante, frans, korn, schatten, lx, ly;
  /** Fortschritt 0..1, fuer die Anzeige. */
  public volatile float fortschritt = 0;
  public volatile boolean abbruch = false;

  public Renderer(Szene sz) {
    this.sz = sz; s = sz.s;
    kante = s.wert("kante_mm"); frans = s.wert("ausfransung_mm"); korn = s.wert("koernung");
    schatten = s.wert("schatten_staerke");
    double w = Math.toRadians(s.wert("licht_grad"));
    // Richtung, in die der Schatten faellt. 0 Grad = nach rechts, 90 Grad = nach unten.
    lx = (float) Math.cos(w) * s.wert("schatten_laenge");
    ly = (float) Math.sin(w) * s.wert("schatten_laenge");
  }

  /** RGB verschachtelt, 16 Bit. px = Groesse eines Pixels in mm, ox/oy = linke obere Ecke in mm. */
  public short[] rechne(final float ox, final float oy, final float px, final int w, final int h) {
    final short[] out = new short[Math.multiplyExact(Math.multiplyExact(w, h), 3)];
    final int kx = (w + KACHEL - 1) / KACHEL, ky = (h + KACHEL - 1) / KACHEL;
    final AtomicInteger fertig = new AtomicInteger();
    IntStream.range(0, kx * ky).parallel().forEach(k -> {
      if (abbruch) return;
      int x0 = (k % kx) * KACHEL, y0 = (k / kx) * KACHEL;
      kachel(out, w, ox, oy, px, x0, y0, Math.min(w, x0 + KACHEL), Math.min(h, y0 + KACHEL));
      fortschritt = fertig.incrementAndGet() / (float) (kx * ky);
    });
    return abbruch ? null : out;
  }

  private void kachel(short[] out, int w, float ox, float oy, float px, int xa, int ya, int xe, int ye) {
    // Nur Formen, deren Koerper oder Schatten die Kachel beruehrt
    float ax = ox + xa * px, ay = oy + ya * px, ex = ox + xe * px, ey = oy + ye * px;
    ArrayList<Form> nah = new ArrayList<Form>();
    for (Form f : sz.formen) {
      float r = f.radius() + kante + frans + px + f.hoehe * 0.8f;
      float sx = lx * f.hoehe, sy = ly * f.hoehe;
      if (f.cx + r + Math.max(0, sx) < ax || f.cx - r + Math.min(0, sx) > ex) continue;
      if (f.cy + r + Math.max(0, sy) < ay || f.cy - r + Math.min(0, sy) > ey) continue;
      nah.add(f);
    }
    Form[] fs = nah.toArray(new Form[0]);
    float[] c = new float[3];
    for (int y = ya; y < ye; y++) for (int x = xa; x < xe; x++) {
      punkt(c, fs, ox + (x + 0.5f) * px, oy + (y + 0.5f) * px, px);
      int o = (y * w + x) * 3;
      for (int i = 0; i < 3; i++) {
        float v = c[i];
        out[o + i] = (short) (int) (v <= 0 ? 0 : v >= 1 ? 65535 : v * 65535 + 0.5f);
      }
    }
  }

  private void punkt(float[] c, Form[] fs, float x, float y, float px) {
    // Weisser Rand: glatte, scharfe Bildkante
    float innen = Math.min(Math.min(x - sz.x0, sz.x0 + sz.b - x), Math.min(y - sz.y0, sz.y0 + sz.h - y));
    float bild = s.rand() <= 0 ? 1 : grenz(innen / px + 0.5f);
    if (bild <= 0) { c[0] = c[1] = c[2] = 1; return; }

    // Grund und Boden
    float weich = Math.max(kante, px);
    float t = stufe((y - sz.bodenY) / (2 * weich) + 0.5f);
    float hoch = grenz((y - sz.y0) / (sz.bodenY - sz.y0));
    float tief = grenz((y - sz.bodenY) / (sz.y0 + sz.h - sz.bodenY));
    for (int i = 0; i < 3; i++) {
      float g = kanal(sz.palette.grund, i) * (1.0f - 0.05f * hoch);
      float b = kanal(sz.palette.boden, i) * (1.0f - 0.04f * tief);
      c[i] = g + (b - g) * t;
    }

    float breit = Math.max(px, kante * 2);
    for (Form f : fs) {
      float d = f.abstand(x, y);
      // Schatten: entlang der Lichtrichtung blasser und weicher
      if (!f.linie && schatten > 0 && f.hoehe > 0) {
        float reich = f.hoehe * (Math.abs(lx) + Math.abs(ly) + 0.8f) + breit;
        if (d < reich) {
          float hell = 1;
          float ruck = hash(Float.floatToIntBits(x), Float.floatToIntBits(y), 5);  // bricht Stufen auf
          for (int i = 0; i < STUFEN; i++) {
            float q = (i + ruck) / STUFEN, vor = q * f.hoehe;
            float ds = f.abstand(x - lx * vor, y - ly * vor);
            float bw = breit + vor * 0.9f;
            hell -= deckung(ds, bw, f.dicke()) * (1 - q) * 2 / STUFEN;
          }
          float dunkel = 1 - schatten * f.deckkraft * (1 - Math.max(0, hell));
          for (int i = 0; i < 3; i++) c[i] *= dunkel;
        }
      }
      float bf = breit;
      if (f.linie) bf = Math.max(px, Math.min(breit, 0.5f + kante * 0.08f));
      else if (frans > 0 && Math.abs(d) < frans + breit)
        d += (rauschen(x * 0.045f, y * 0.045f, s.seedTextur * 131 + f.id) - 0.5f) * 2 * frans;
      if (d >= bf) continue;
      float a = deckung(d, bf, f.dicke()) * f.deckkraft;
      if (a <= 0) continue;
      float v = f.verlauf(x, y), licht = 0;
      // Kantenlicht: schmaler Saum, hell zur Lichtseite, dunkel zur Schattenseite
      if (!f.linie && kante < 1 && d > -SAUM * 2 && f.dicke() > 2) {
        float len = (float) Math.sqrt(lx * lx + ly * ly);
        if (len > 0) {
          float e = 0.2f, dn = (f.abstand(x + lx / len * e, y + ly / len * e) - f.abstand(x - lx / len * e, y - ly / len * e)) / (2 * e);
          dn = Math.max(-1, Math.min(1, dn));      // an Zellgrenzen springt der Abstand
          licht = -dn * 0.16f * (1 - kante) * grenz(2 + d / SAUM);
        }
      }
      for (int i = 0; i < 3; i++) {
        float q = kanal(f.farbe1, i) + (kanal(f.farbe2, i) - kanal(f.farbe1, i)) * v;
        q = licht > 0 ? q + (1 - q) * licht : q * (1 + licht);
        c[i] += (q - c[i]) * a;
      }
    }

    // Koernung in mm, damit sie in Vorschau und Druck gleich gross ist
    if (korn > 0) {
      float kg = Math.max(0.12f, px);
      int ix = (int) (x / kg), iy = (int) (y / kg);
      float g = (hash(ix, iy, s.seedTextur) - 0.5f) + (rauschen(x * 1.3f, y * 1.3f, s.seedTextur + 77) - 0.5f) * 0.8f;
      g *= korn * (0.12f / kg * 0.5f + 0.5f);
      for (int i = 0; i < 3; i++) c[i] += g;
    }
    for (int i = 0; i < 3; i++) c[i] = 1 + (grenz(c[i]) - 1) * bild;
  }

  /** Deckung bei Abstand d und Uebergangsbreite b. Formen duenner als der Uebergang werden entsprechend blasser. */
  static float deckung(float d, float b, float dicke) {
    if (d >= b * 0.5f) return 0;
    float v = stufe(0.5f - d / b);
    if (dicke * 2 < b) v = Math.max(0, v - stufe(0.5f - (d + 2 * dicke) / b));
    return v;
  }

  static float grenz(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  static float stufe(float t) { t = grenz(t); return t * t * (3 - 2 * t); }
  static float kanal(int c, int i) { return ((c >> (16 - 8 * i)) & 255) / 255f; }

  static float hash(int x, int y, int n) {
    int q = x * 374761393 + y * 668265263 + n * 1274126177;
    q = (q ^ (q >>> 13)) * 1274126177;
    q = (q ^ (q >>> 15)) * 0x5bd1e995;
    return ((q ^ (q >>> 16)) & 0xffff) / 65535f;
  }

  static float wert(float x, float y, int n) {
    int i = (int) Math.floor(x), j = (int) Math.floor(y);
    float u = stufe(x - i), v = stufe(y - j);
    float a = hash(i, j, n), b = hash(i + 1, j, n), c = hash(i, j + 1, n), d = hash(i + 1, j + 1, n);
    return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v;
  }

  /** Rauschen aus vier Oktaven, 0..1. */
  static float rauschen(float x, float y, int n) {
    return (wert(x, y, n) * 8 + wert(x * 2.1f, y * 2.1f, n + 1) * 4 + wert(x * 4.3f, y * 4.3f, n + 2) * 2 + wert(x * 8.9f, y * 8.9f, n + 3)) / 15;
  }
}
