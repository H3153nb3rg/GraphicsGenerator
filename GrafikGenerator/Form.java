/** Eine flache Form in Millimetern. Liefert den Abstand zum Umriss (negativ = innen). */
public class Form {
  public static final int KREIS = 0, RECHTECK = 1, BOGEN = 2;

  public int typ;
  public float cx, cy, hw, hh;       // Mitte und halbe Ausdehnung
  public float drehung;              // Bogenmass
  public float hoehe;                // Hoehe ueber dem Grund in mm, bestimmt den Schatten
  public int farbe1, farbe2;         // Verlauf von oben nach unten
  public float deckkraft = 1;
  public boolean linie;              // duenne Linie: ohne Kantenlicht, kaum ausgefranst
  public int id;                     // eigenes Rauschfeld je Form

  // Fehlende Zellen, wenn sich die Form aufloest
  float zelle;
  int nx, ny;
  boolean[] fehlt;

  float cos = 1, sin = 0;

  void fertig() { cos = (float) Math.cos(drehung); sin = (float) Math.sin(drehung); }

  /** Kleinere halbe Ausdehnung, fuer die korrekte Deckung sehr duenner Formen. */
  float dicke() { return Math.min(hw, hh); }

  float radius() { return (float) Math.sqrt(hw * hw + hh * hh); }

  float abstand(float x, float y) {
    float dx = x - cx, dy = y - cy;
    float lx = dx * cos + dy * sin, ly = -dx * sin + dy * cos;
    float d = umriss(lx, ly);
    return fehlt == null ? d : Math.max(d, luecke(lx, ly));
  }

  float umriss(float lx, float ly) {
    if (typ == KREIS) return (float) Math.sqrt(lx * lx + ly * ly) - hw;
    if (typ == BOGEN) {
      // Halbkreis oben, gerade Seiten darunter
      float my = -hh + hw;
      if (ly < my) return (float) Math.sqrt(lx * lx + (ly - my) * (ly - my)) - hw;
    }
    float ax = Math.abs(lx) - hw, ay = Math.abs(ly) - hh;
    if (typ == BOGEN && ly < 0) ay = -1e6f;
    float ex = Math.max(ax, 0), ey = Math.max(ay, 0);
    return (float) Math.sqrt(ex * ex + ey * ey) + Math.min(Math.max(ax, ay), 0);
  }

  boolean fehltZelle(int i, int j) {
    // Ausserhalb des Rasters gilt als leer, sonst bliebe am Umriss eine Haarlinie stehen
    return i < 0 || j < 0 || i >= nx || j >= ny || fehlt[j * nx + i];
  }

  /** Abstand zu den herausgefallenen Zellen: positiv in einer Luecke, negativ in stehenden Zellen. */
  float luecke(float lx, float ly) {
    float gx = (lx + nx * zelle / 2) / zelle, gy = (ly + ny * zelle / 2) / zelle;
    int i = (int) Math.floor(gx), j = (int) Math.floor(gy);
    boolean leer = fehltZelle(i, j);
    float fx = (gx - i) * zelle, fy = (gy - j) * zelle, m = zelle;
    if (fehltZelle(i - 1, j) != leer) m = Math.min(m, fx);
    if (fehltZelle(i + 1, j) != leer) m = Math.min(m, zelle - fx);
    if (fehltZelle(i, j - 1) != leer) m = Math.min(m, fy);
    if (fehltZelle(i, j + 1) != leer) m = Math.min(m, zelle - fy);
    return leer ? m : -m;
  }

  /** Farbverlauf an lokaler Hoehe, 0 oben bis 1 unten. */
  float verlauf(float x, float y) {
    float ly = -(x - cx) * sin + (y - cy) * cos;
    float t = 0.5f + ly / (2 * hh);
    return t < 0 ? 0 : t > 1 ? 1 : t;
  }
}
