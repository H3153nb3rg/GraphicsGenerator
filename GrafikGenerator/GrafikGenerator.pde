// Grafik-Generator, Etappe 1
// Links Regler, rechts Vorschau. Start mit dem Play-Knopf in Processing 4.
// Szene, Renderer und Export liegen in den .java-Tabs und arbeiten in Millimetern.

import java.io.File;
import java.util.ArrayList;
import java.util.Random;

final int PANEL = 330;

Settings st = new Settings();
ArrayList<Knopf> knoepfe = new ArrayList<Knopf>();
Random wuerfel = new Random();

// Vorschau, im Hintergrund gerechnet
PImage vorschau;
float vorX, vorY, vorB, vorH;
volatile PImage neueVorschau;
volatile boolean rechnet = false;
volatile Renderer laufend;
boolean veraltet = true;
boolean lupe = false;
float lupeX = 210, lupeY = 297;
int letzteB = 0, letzteH = 0;

// Export
volatile boolean exportiert = false;
volatile Renderer exportRenderer;
volatile String meldung = "";
volatile Settings geladen;

String zieht = null;
PFont schrift, fett;

void settings() {
  size(min(1360, displayWidth - 40), min(900, displayHeight - 120));
}

void setup() {
  surface.setTitle("Grafik-Generator " + Settings.VERSION);
  surface.setResizable(true);
  schrift = createFont("SansSerif", 12, true);
  fett = createFont("SansSerif.bold", 12, true);
  String[] texte = { "Anordnung neu (A)", "Farben neu (F)", "Textur neu (T)", "Palette (P)", "Regler lösen (R)", "Lupe 100 % (L)", "Passepartout (M)", "Format (G)", "Settings laden (O)", "Settings sichern (S)" };
  String tasten = "aftprlmgos";
  for (int i = 0; i < texte.length; i++)
    knoepfe.add(new Knopf(texte[i], tasten.charAt(i), 15 + (i % 2) * 152, 0, 146, 26, i / 2));
  knoepfe.add(new Knopf("Druckdatei erzeugen (D)", 'd', 15, 0, 298, 34, 5));
}

void draw() {
  if (geladen != null) { st = geladen; geladen = null; veraltet = true; }
  if (width != letzteB || height != letzteH) { letzteB = width; letzteH = height; veraltet = true; }
  if (neueVorschau != null) { vorschau = neueVorschau; neueVorschau = null; }
  if (veraltet && !rechnet && !exportiert) starteVorschau();

  background(58);
  if (vorschau != null) image(vorschau, vorX, vorY, vorB, vorH);
  zeichnePanel();
}

// ---------- Vorschau ----------

void starteVorschau() {
  veraltet = false;
  rechnet = true;
  final Settings s = st.kopie();
  final float platzB = max(100, width - PANEL - 40), platzH = max(100, height - 40);
  float mass = min(platzB / s.breiteMm, platzH / s.hoeheMm);
  final boolean gross = lupe;
  final int w = max(1, round(gross ? platzB : s.breiteMm * mass)), h = max(1, round(gross ? platzH : s.hoeheMm * mass));
  final float px = gross ? 25.4f / s.dpi : 1 / mass;
  final float ox = gross ? lupeX - w * px / 2 : 0, oy = gross ? lupeY - h * px / 2 : 0;
  vorB = w; vorH = h;
  vorX = PANEL + (width - PANEL - w) / 2.0f;
  vorY = (height - h) / 2.0f;
  final Renderer r = new Renderer(new Szene(s));
  laufend = r;
  new Thread(new Runnable() { public void run() {
    try {
      short[] rgb = r.rechne(ox, oy, px, w, h);
      if (rgb != null) neueVorschau = alsBild(rgb, w, h);
    } catch (Throwable e) {
      e.printStackTrace();
      meldung = "Vorschau fehlgeschlagen: " + e;
    } finally {
      rechnet = false;
    }
  } }).start();
}

PImage alsBild(short[] rgb, int w, int h) {
  PImage im = createImage(w, h, RGB);
  im.loadPixels();
  for (int i = 0; i < w * h; i++)
    im.pixels[i] = 0xFF000000 | (rgb[i * 3] & 0xFF00) << 8 | (rgb[i * 3 + 1] & 0xFF00) | (rgb[i * 3 + 2] & 0xFF00) >> 8;
  im.updatePixels();
  return im;
}

// ---------- Dateien ----------

String dateiname(Settings s) {
  return "grafik_" + nf(year(), 4) + nf(month(), 2) + nf(day(), 2) + "_" + nf(hour(), 2) + nf(minute(), 2) + nf(second(), 2) + "_a" + s.seedAnordnung;
}

void sichern() {
  String name = dateiname(st) + ".json";
  boolean ok = saveJSONObject(st.alsJson(), sketchPath("output/" + name));
  meldung = ok ? "Gespeichert: output/" + name : "Speichern fehlgeschlagen: output/" + name;
}

public void ladeDatei(File f) {
  if (f == null) return;
  try {
    geladen = Settings.ausJson(loadJSONObject(f));
    meldung = "Geladen: " + f.getName();
  } catch (Exception e) {
    meldung = "Keine gültige Settings-Datei: " + f.getName();
  }
}

void drucken() {
  if (exportiert) return;
  exportiert = true;
  final Settings s = st.kopie();
  final String name = dateiname(s);
  final File ordner = new File(sketchPath("output"));
  new Thread(new Runnable() { public void run() {
    long t = System.currentTimeMillis();
    try {
      if (!ordner.isDirectory() && !ordner.mkdirs()) throw new java.io.IOException("Ordner fehlt: " + ordner);
      float px = 25.4f / s.dpi;
      int w = Math.round(s.breiteMm / px), h = Math.round(s.hoeheMm / px);
      meldung = "Rechne " + w + " x " + h + " Pixel";
      Renderer r = new Renderer(new Szene(s));
      exportRenderer = r;
      short[] rgb = r.rechne(0, 0, px, w, h);
      exportRenderer = null;
      meldung = "Schreibe TIFF";
      Export.tiff(new File(ordner, name + ".tif"), rgb, w, h, s.dpi);
      meldung = "Schreibe PNG";
      Export.png(new File(ordner, name + ".png"), rgb, w, h, s.dpi);
      if (!saveJSONObject(s.alsJson(), new File(ordner, name + ".json").getAbsolutePath())) throw new java.io.IOException("JSON nicht gespeichert");
      meldung = "Fertig in " + (System.currentTimeMillis() - t) / 1000 + " s: output/" + name;
    } catch (Throwable e) {
      e.printStackTrace();
      meldung = "Export fehlgeschlagen: " + e;
    } finally {
      exportRenderer = null;
      exportiert = false;
    }
  } }).start();
}

// ---------- Eingabe ----------

void aktion(char k) {
  switch (k) {
    case 'a': st.seedAnordnung = 1 + wuerfel.nextInt(99999); break;
    case 'f': st.seedFarbe = 1 + wuerfel.nextInt(99999); break;
    case 't': st.seedTextur = 1 + wuerfel.nextInt(99999); break;
    case 'p':
      for (int i = 0; i < Palette.ALLE.length; i++)
        if (Palette.ALLE[i].name.equals(st.palette)) { st.palette = Palette.ALLE[(i + 1) % Palette.ALLE.length].name; break; }
      break;
    case 'm': st.passepartout = !st.passepartout; break;
    case 'g': naechstesFormat(); break;
    case 'r': st.fest.clear(); break;
    case 'l': lupe = !lupe; break;
    case 'o': selectInput("Settings laden (JSON)", "ladeDatei"); return;
    case 's': sichern(); return;
    case 'd': drucken(); return;
    default: return;
  }
  neuRechnen();
}

// Weitere Masse lassen sich in der JSON-Datei unter "format" frei eintragen
final String[] FORMATE = { "A2 hoch", "A2 quer", "Quadrat 420", "A3 hoch", "A3 quer" };
final float[][] MASSE = { {420, 594}, {594, 420}, {420, 420}, {297, 420}, {420, 297} };

void naechstesFormat() {
  int jetzt = -1;
  for (int i = 0; i < MASSE.length; i++) if (MASSE[i][0] == st.breiteMm && MASSE[i][1] == st.hoeheMm) jetzt = i;
  int neu = (jetzt + 1) % MASSE.length;
  st.breiteMm = MASSE[neu][0];
  st.hoeheMm = MASSE[neu][1];
  lupeX = st.breiteMm / 2;
  lupeY = st.hoeheMm / 2;
  meldung = "Format " + FORMATE[neu];
}

void neuRechnen() {
  veraltet = true;
  if (rechnet && laufend != null) laufend.abbruch = true;
}

void keyPressed() { if (key != CODED) aktion(Character.toLowerCase(key)); }

void mousePressed() {
  for (Knopf k : knoepfe) if (k.drin()) { aktion(k.taste); return; }
  if (mouseX < PANEL) {
    zieht = reglerUnterMaus();
    if (zieht != null && mouseButton == RIGHT) { st.fest.remove(zieht); zieht = null; neuRechnen(); }
    else if (zieht != null) ziehe();
  } else if (mouseX >= vorX && mouseX < vorX + vorB && mouseY >= vorY && mouseY < vorY + vorH) {
    // Klick ins Bild: Stelle in Druckaufloesung zeigen, nochmal klicken: zurueck
    if (!lupe) {
      lupeX = (mouseX - vorX) / vorB * st.breiteMm;
      lupeY = (mouseY - vorY) / vorH * st.hoeheMm;
    }
    aktion('l');
  }
}

void mouseDragged() { if (zieht != null) ziehe(); }
void mouseReleased() { zieht = null; }

// ---------- Panel ----------

final int HAUPT_Y = 44;
final int EINZEL_Y = 158;

int zeile() { return height < 850 ? 18 : 24; }     // auf kleinen Bildschirmen enger
int zeileY(int i) { return EINZEL_Y + i * zeile(); }

String reglerUnterMaus() {
  if (mouseY >= HAUPT_Y && mouseY < HAUPT_Y + 40) return "auspraegung";
  if (mouseY >= HAUPT_Y + 42 && mouseY < HAUPT_Y + 82) return "ordnung";
  int i = floor((mouseY - EINZEL_Y) / (float) zeile());
  return i >= 0 && i < Settings.REGLER.length ? Settings.REGLER[i].key : null;
}

void ziehe() {
  if (zieht.equals("auspraegung")) st.auspraegung = constrain((mouseX - 15) / 298.0f, 0, 1);
  else if (zieht.equals("ordnung")) st.ordnung = constrain((mouseX - 15) / 298.0f, 0, 1);
  else {
    Settings.Regler r = Settings.regler(zieht);
    st.fest.put(zieht, r.min + (r.max - r.min) * constrain((mouseX - 160) / 105.0f, 0, 1));
  }
  neuRechnen();
}

void zeichnePanel() {
  noStroke();
  fill(34);
  rect(0, 0, PANEL, height);
  textFont(fett);
  fill(240);
  textAlign(LEFT, BASELINE);
  text("Grafik-Generator", 15, 26);
  haupt("diffus", "konkret", st.auspraegung, HAUPT_Y);
  haupt("Chaos", "Ordnung", st.ordnung, HAUPT_Y + 42);

  textFont(schrift);
  fill(150);
  text("Orange = festgesetzt, Rechtsklick löst", 15, EINZEL_Y - 9);
  for (int i = 0; i < Settings.REGLER.length; i++) {
    Settings.Regler r = Settings.REGLER[i];
    float w = st.wert(r.key), y = zeileY(i) + 16;
    boolean fest = st.fest.containsKey(r.key);
    fill(fest ? 0xFFF6B24E : 0xFFD0D0D0);
    text(r.label, 15, y);
    leiste(160, y - 6, 105, (w - r.min) / (r.max - r.min), fest ? 0xFFF6B24E : 0xFF8A98A5);
    fill(170);
    textAlign(RIGHT, BASELINE);
    text(nf(w, 0, r.max > 20 ? 0 : 2), 313, y);
    textAlign(LEFT, BASELINE);
  }

  int unten = zeileY(Settings.REGLER.length) + 12;
  for (Knopf k : knoepfe) { k.y = unten + k.reihe * 31; k.zeige(); }
  int y = unten + 5 * 31 + 54;
  fill(150);
  text("Palette " + st.palette + ", Anordnung " + st.seedAnordnung + ", Farbe " + st.seedFarbe, 15, y);
  text(nf(st.breiteMm, 0, 0) + " x " + nf(st.hoeheMm, 0, 0) + " mm, " + st.dpi + " dpi, " + (st.passepartout ? "Rand " + nf(st.randMm, 0, 0) + " mm" : "ohne Rand"), 15, y + 17);
  Renderer r = exportRenderer;
  if (exportiert && r != null) leiste(15, y + 28, 298, r.fortschritt, 0xFFF6B24E);
  fill(240);
  text(meldung, 15, y + 36, 300, 70);
}

void haupt(String links, String rechts, float v, int y) {
  textFont(fett);
  fill(220);
  textAlign(LEFT, BASELINE);
  text(links, 15, y + 14);
  textAlign(RIGHT, BASELINE);
  text(rechts, 313, y + 14);
  textAlign(LEFT, BASELINE);
  leiste(15, y + 26, 298, v, 0xFF5F93A8);
}

void leiste(float x, float y, float b, float t, int farbe) {
  t = constrain(t, 0, 1);
  noStroke();
  fill(70);
  rect(x, y, b, 4, 2);
  fill(farbe);
  rect(x, y, b * t, 4, 2);
  ellipse(x + b * t, y + 2, 11, 11);
}

class Knopf {
  String text;
  char taste;
  int x, y, b, h, reihe;
  Knopf(String text, char taste, int x, int y, int b, int h, int reihe) {
    this.text = text; this.taste = taste; this.x = x; this.y = y; this.b = b; this.h = h; this.reihe = reihe;
  }
  boolean drin() { return mouseX >= x && mouseX < x + b && mouseY >= y && mouseY < y + h; }
  void zeige() {
    boolean druck = taste == 'd';
    fill(druck ? (exportiert ? 0xFF6A5A40 : 0xFFE96A5C) : drin() ? 0xFF5A6470 : 0xFF464D56);
    rect(x, y, b, h, 4);
    fill(245);
    textFont(druck ? fett : schrift);
    textAlign(CENTER, CENTER);
    text(text, x + b / 2.0f, y + h / 2.0f - 1);
    textAlign(LEFT, BASELINE);
    textFont(schrift);
  }
}
