// Graphics Generator 0.5
// Controls on the left, preview on the right. Start with the Play button in Processing 4.
// Scenes, renderers and export live in the .java tabs and work in millimeters.

import java.io.File;
import java.util.ArrayList;
import java.util.Random;

final int PANEL = 330;

Settings st = new Settings();
ArrayList<Button> buttons = new ArrayList<Button>();
Random dice = new Random();

// Preview, rendered in the background
PImage preview;
float previewX, previewY, previewW, previewH;
volatile PImage newPreview;
volatile boolean rendering = false;
volatile Renderer activeRenderer;
boolean dirty = true;
boolean zoomed = false;
float zoomX = 210, zoomY = 297;
int lastW = 0, lastH = 0;

// Export
volatile boolean exporting = false;
volatile Renderer exportRenderer;
volatile String message = "";
volatile Settings loadedSettings;

String dragging = null;

// Zones of the prism style, edited on the preview
boolean zonesMode = false;
int zone = -1;                 // selected zone
boolean movingZone = false;
Palette otherPalette = Palette.find("Spectrum");   // palette of the style that is not shown
PFont regularFont, boldFont;

void settings() {
  size(min(1360, displayWidth - 40), min(900, displayHeight - 120));
}

void setup() {
  surface.setTitle("Graphics Generator " + Settings.VERSION);
  surface.setResizable(true);
  loadPalettes();
  regularFont = createFont("SansSerif", 12, true);
  boldFont = createFont("SansSerif.bold", 12, true);
  String[] labels = { "New layout (A)", "New colors (F)", "New texture (T)", "Colors (P)", "Release all (R)", "Zoom 100% (L)", "Passepartout (M)", "Format (G)", "Style (V)", "Zones (Z)", "Open settings (O)", "Save settings (S)" };
  String hotkeys = "aftprlmgvzos";
  for (int i = 0; i < labels.length; i++)
    buttons.add(new Button(labels[i], hotkeys.charAt(i), 15 + (i % 2) * 152, 0, 146, 26, i / 2));
  buttons.add(new Button("Export print file (D)", 'd', 15, 0, 298, 34, 6));
}

void draw() {
  if (loadedSettings != null) { st = loadedSettings; loadedSettings = null; colorTab = st.colors.source; zone = -1; dirty = true; }
  if (width != lastW || height != lastH) { lastW = width; lastH = height; dirty = true; }
  takeImage();
  if (newPreview != null) { preview = newPreview; newPreview = null; }
  if (dirty && !rendering && !exporting) startPreview();

  background(58);
  if (preview != null) image(preview, previewX, previewY, previewW, previewH);
  if (zonesMode) drawZones();
  drawPanel();
  if (colorsOpen) drawColors(); else areas.clear();
  drawBusy();
}

// ---------- preview ----------

void startPreview() {
  dirty = false;
  rendering = true;
  final Settings s = st.copy();
  final float availW = max(100, previewRight() - PANEL - 40), availH = max(100, height - 40);
  float pxPerMm = min(availW / s.widthMm, availH / s.heightMm);
  final boolean zoom = zoomed;
  final int w = max(1, round(zoom ? availW : s.widthMm * pxPerMm)), h = max(1, round(zoom ? availH : s.heightMm * pxPerMm));
  final float px = zoom ? 25.4f / s.dpi : 1 / pxPerMm;
  final float ox = zoom ? zoomX - w * px / 2 : 0, oy = zoom ? zoomY - h * px / 2 : 0;
  previewW = w; previewH = h;
  previewX = PANEL + (previewRight() - PANEL - w) / 2.0f;
  previewY = (height - h) / 2.0f;
  final Renderer r = Renderer.create(s);
  activeRenderer = r;
  new Thread(new Runnable() { public void run() {
    try {
      short[] rgb = r.render(ox, oy, px, w, h);
      if (rgb != null) newPreview = toImage(rgb, w, h);
    } catch (Throwable e) {
      e.printStackTrace();
      message = "Preview failed: " + e;
    } finally {
      rendering = false;
    }
  } }).start();
}

PImage toImage(short[] rgb, int w, int h) {
  PImage im = createImage(w, h, RGB);
  im.loadPixels();
  for (int i = 0; i < w * h; i++)
    im.pixels[i] = 0xFF000000 | (rgb[i * 3] & 0xFF00) << 8 | (rgb[i * 3 + 1] & 0xFF00) | (rgb[i * 3 + 2] & 0xFF00) >> 8;
  im.updatePixels();
  return im;
}

// ---------- files ----------

String fileName(Settings s) {
  return "graphic_" + nf(year(), 4) + nf(month(), 2) + nf(day(), 2) + "_" + nf(hour(), 2) + nf(minute(), 2) + nf(second(), 2) + "_s" + s.seedLayout;
}

void saveSettings() {
  String name = fileName(st) + ".json";
  boolean ok = saveJSONObject(st.toJson(), sketchPath("output/" + name));
  message = ok ? "Saved: output/" + name : "Saving failed: output/" + name;
}

public void loadFile(File f) {
  if (f == null) return;
  try {
    loadedSettings = Settings.fromJson(loadJSONObject(f));
    message = "Loaded: " + f.getName();
  } catch (Exception e) {
    message = "Not a valid settings file: " + f.getName();
  }
}

void exportPrint() {
  if (exporting) return;
  exporting = true;
  final Settings s = st.copy();
  final String name = fileName(s);
  final File folder = new File(sketchPath("output"));
  new Thread(new Runnable() { public void run() {
    long t = System.currentTimeMillis();
    try {
      if (!folder.isDirectory() && !folder.mkdirs()) throw new java.io.IOException("Folder is missing: " + folder);
      float px = 25.4f / s.dpi;
      int w = Math.round(s.widthMm / px), h = Math.round(s.heightMm / px);
      message = "Rendering " + w + " x " + h + " pixels";
      Renderer r = Renderer.create(s);
      exportRenderer = r;
      short[] rgb = r.render(0, 0, px, w, h);
      exportRenderer = null;
      message = "Writing PNG";
      Export.png(new File(folder, name + ".png"), rgb, w, h, s.dpi, s.bits);
      if (s.tiff) {
        message = "Writing TIFF";
        Export.tiff(new File(folder, name + ".tif"), rgb, w, h, s.dpi, s.bits);
      }
      if (!saveJSONObject(s.toJson(), new File(folder, name + ".json").getAbsolutePath())) throw new java.io.IOException("JSON was not saved");
      message = "Done in " + (System.currentTimeMillis() - t) / 1000 + " s: output/" + name;
    } catch (Throwable e) {
      e.printStackTrace();
      message = "Export failed: " + e;
    } finally {
      exportRenderer = null;
      exporting = false;
    }
  } }).start();
}

// ---------- input ----------

void runAction(char k) {
  switch (k) {
    case 'a': st.seedLayout = 1 + dice.nextInt(99999); break;
    case 'f': st.seedColor = 1 + dice.nextInt(99999); break;
    case 't': st.seedTexture = 1 + dice.nextInt(99999); break;
    case 'p':
      colorsOpen = !colorsOpen; break;
    case 'h': rollHarmony(); break;
    case 'i': chooseImage(); return;
    case 'm': st.passepartout = !st.passepartout; break;
    case 'g': nextFormat(); break;
    case 'r': st.pinned.clear(); st.zones.clear(); zone = -1; break;
    case 'v': toggleStyle(); break;
    case 'z': toggleZones(); break;
    case 'l': zoomed = !zoomed; zonesMode = false; break;
    case 'o': selectInput("Open settings (JSON)", "loadFile"); return;
    case 's': saveSettings(); return;
    case 'd': exportPrint(); return;
    default: return;
  }
  invalidate();
}

// Any other size can be entered in the JSON file under "format"
final String[] FORMAT_NAMES = { "A2 portrait", "A2 landscape", "Square 420", "A3 portrait", "A3 landscape" };
final float[][] FORMAT_SIZES = { {420, 594}, {594, 420}, {420, 420}, {297, 420}, {420, 297} };

void nextFormat() {
  int current = -1;
  for (int i = 0; i < FORMAT_SIZES.length; i++) if (FORMAT_SIZES[i][0] == st.widthMm && FORMAT_SIZES[i][1] == st.heightMm) current = i;
  int next = (current + 1) % FORMAT_SIZES.length;
  st.widthMm = FORMAT_SIZES[next][0];
  st.heightMm = FORMAT_SIZES[next][1];
  zoomX = st.widthMm / 2;
  zoomY = st.heightMm / 2;
  message = "Format " + FORMAT_NAMES[next];
}

void invalidate() {
  dirty = true;
  if (rendering && activeRenderer != null) activeRenderer.cancelled = true;
}

void keyPressed() {
  if (editing != null) { typeKey(); return; }
  if (key != CODED) runAction(Character.toLowerCase(key));
  else if (zonesMode && zone >= 0) {
    if (keyCode == UP) changeZone(0, 0.05f);
    if (keyCode == DOWN) changeZone(0, -0.05f);
    if (keyCode == RIGHT) changeZone(0.1f, 0);
    if (keyCode == LEFT) changeZone(-0.1f, 0);
  }
}

void mouseWheel(MouseEvent event) {
  if (colorsOpen && mouseX >= colorsX()) { paletteScroll += event.getCount() > 0 ? 1 : -1; return; }
  int hit = zonesMode ? zoneAtMouse() : -1;
  if (hit < 0) return;
  zone = hit;
  float step = event.getCount() > 0 ? -1 : 1;
  if (event.isShiftDown()) changeZone(step * 0.1f, 0); else changeZone(0, step * 0.05f);
}

// ---------- zones ----------

void toggleStyle() {
  st.style = st.isPrism() ? "relief" : "prism";
  if (st.colors.source == ColorSetup.FIXED) {
    Palette p = st.colors.fixed;
    st.colors.fixed = otherPalette;
    otherPalette = p;
  }
  zonesMode = false;
}

void toggleZones() {
  if (!st.isPrism()) toggleStyle();
  zonesMode = !zonesMode;
  zoomed = false;
  zone = -1;
}

float zoneScreenX(Zone z) { return previewX + (st.margin() + z.x * (st.widthMm - 2 * st.margin())) / st.widthMm * previewW; }
float zoneScreenY(Zone z) { return previewY + (st.margin() + z.y * (st.heightMm - 2 * st.margin())) / st.heightMm * previewH; }

int zoneAtMouse() {
  ArrayList<Zone> list = st.activeZones();
  int best = -1;
  float near = 14;
  for (int i = 0; i < list.size(); i++) {
    float d = dist(mouseX, mouseY, zoneScreenX(list.get(i)), zoneScreenY(list.get(i)));
    if (d < near) { near = d; best = i; }
  }
  return best;
}

/** The first change by hand turns the zones of the seed into zones of this image. */
void ownZones() { if (st.zones.isEmpty()) st.zones.addAll(st.activeZones()); }

void changeZone(float warmth, float light) {
  ownZones();
  Zone z = st.zones.get(zone);
  z.warmth = constrain(z.warmth + warmth, -1, 1);
  z.light = constrain(z.light + light, 0, 1);
  invalidate();
}

void moveZone() {
  Zone z = st.zones.get(zone);
  z.x = constrain(((mouseX - previewX) / previewW * st.widthMm - st.margin()) / (st.widthMm - 2 * st.margin()), 0, 1);
  z.y = constrain(((mouseY - previewY) / previewH * st.heightMm - st.margin()) / (st.heightMm - 2 * st.margin()), 0, 1);
  invalidate();
}

void pressZone() {
  int hit = zoneAtMouse();
  if (mouseButton == RIGHT) {
    if (hit >= 0 && st.activeZones().size() > 1) { ownZones(); st.zones.remove(hit); zone = -1; invalidate(); }
    return;
  }
  ownZones();
  if (hit < 0) { st.zones.add(new Zone(0, 0, 0, 0.5f)); hit = st.zones.size() - 1; }
  zone = hit;
  movingZone = true;
  moveZone();
}

void drawZones() {
  ArrayList<Zone> list = st.activeZones();
  for (int i = 0; i < list.size(); i++) {
    Zone z = list.get(i);
    float x = zoneScreenX(z), y = zoneScreenY(z);
    // Fill = light or shadow, ring = warm or cool
    stroke(i == zone ? 255 : 0);
    strokeWeight(i == zone ? 9 : 7);
    fill(z.light * 255);
    ellipse(x, y, 18, 18);
    stroke(lerpColor(0xFF2F9BE0, 0xFFFF8A20, (z.warmth + 1) / 2));
    strokeWeight(4);
    ellipse(x, y, 18, 18);
  }
  noStroke();
}

void mousePressed() {
  if (pressColors()) return;
  for (Button k : buttons) if (k.contains()) { runAction(k.hotkey); return; }
  if (mouseX < PANEL) {
    dragging = controlUnderMouse();
    if (dragging != null && mouseButton == RIGHT) { st.pinned.remove(dragging); dragging = null; invalidate(); }
    else if (dragging != null) drag();
  } else if (mouseX >= previewX && mouseX < previewX + previewW && mouseY >= previewY && mouseY < previewY + previewH) {
    if (zonesMode) { pressZone(); return; }
    // Click on the image: show that spot at print resolution, click again to return
    if (!zoomed) {
      zoomX = (mouseX - previewX) / previewW * st.widthMm;
      zoomY = (mouseY - previewY) / previewH * st.heightMm;
    }
    runAction('l');
  }
}

void mouseDragged() { if (pressedArea != null) { if (pressedArea.drags) pressedArea.action.run(); } else if (dragging != null) drag(); else if (movingZone) moveZone(); }
void mouseReleased() { pressedArea = null; dragging = null; movingZone = false; }

// ---------- panel ----------

final int MASTER_Y = 44;
final int DETAIL_Y = 158;

int rowHeight() { return height < 890 ? 14 : 19; }     // tighter on small screens
int rowY(int i) { return DETAIL_Y + i * rowHeight(); }

String controlUnderMouse() {
  if (mouseY >= MASTER_Y && mouseY < MASTER_Y + 40) return "definition";
  if (mouseY >= MASTER_Y + 42 && mouseY < MASTER_Y + 82) return "order";
  int i = floor((mouseY - DETAIL_Y) / (float) rowHeight());
  return i >= 0 && i < st.controls().size() ? st.controls().get(i).key : null;
}

void drag() {
  if (dragging.equals("definition")) st.definition = constrain((mouseX - 15) / 298.0f, 0, 1);
  else if (dragging.equals("order")) st.order = constrain((mouseX - 15) / 298.0f, 0, 1);
  else {
    Settings.Control r = Settings.control(dragging);
    st.pinned.put(dragging, r.min + (r.max - r.min) * constrain((mouseX - 160) / 105.0f, 0, 1));
  }
  invalidate();
}

void drawPanel() {
  noStroke();
  fill(34);
  rect(0, 0, PANEL, height);
  textFont(boldFont);
  fill(240);
  textAlign(LEFT, BASELINE);
  text("Graphics Generator", 15, 26);
  master("diffuse", "crisp", st.definition, MASTER_Y);
  master("chaos", "order", st.order, MASTER_Y + 42);

  textFont(regularFont);
  fill(150);
  text("Orange = pinned, right-click releases", 15, DETAIL_Y - 9);
  for (int i = 0; i < st.controls().size(); i++) {
    Settings.Control r = st.controls().get(i);
    float w = st.value(r.key), y = rowY(i) + 14;
    boolean isPinned = st.pinned.containsKey(r.key);
    fill(isPinned ? 0xFFF6B24E : 0xFFD0D0D0);
    text(r.label, 15, y);
    drawBar(160, y - 6, 105, (w - r.min) / (r.max - r.min), isPinned ? 0xFFF6B24E : 0xFF8A98A5);
    fill(170);
    textAlign(RIGHT, BASELINE);
    text(r.max > 20 ? str(round(w)) : nf(w, 0, 2), 313, y);
    textAlign(LEFT, BASELINE);
  }

  int bottom = rowY(st.controls().size()) + 12;
  for (Button k : buttons) { k.y = bottom + k.row * 31; k.show(); }
  int y = bottom + 6 * 31 + 54;
  fill(150);
  text("Style " + st.style + ", layout " + st.seedLayout + ", color " + st.seedColor, 15, y);
  text(nf(st.widthMm, 0, 0) + " x " + nf(st.heightMm, 0, 0) + " mm, " + st.dpi + " dpi, " + (st.passepartout ? "margin " + nf(st.marginMm, 0, 0) + " mm" : "no margin"), 15, y + 17);
  Renderer r = exportRenderer;
  if (exporting && r != null) drawBar(15, y + 28, 298, r.progress, 0xFFF6B24E);
  fill(240);
  text(zonesMode ? "Zones: drag to move, click to add, right-click to delete. Wheel or up/down: light. Shift+wheel or left/right: warm and cool." : message, 15, y + 36, 300, 70);
}

void master(String left, String right, float v, int y) {
  textFont(boldFont);
  fill(220);
  textAlign(LEFT, BASELINE);
  text(left, 15, y + 14);
  textAlign(RIGHT, BASELINE);
  text(right, 313, y + 14);
  textAlign(LEFT, BASELINE);
  drawBar(15, y + 26, 298, v, 0xFF5F93A8);
}

void drawBar(float x, float y, float b, float t, int colorRandom) {
  t = constrain(t, 0, 1);
  noStroke();
  fill(70);
  rect(x, y, b, 4, 2);
  fill(colorRandom);
  rect(x, y, b * t, 4, 2);
  ellipse(x + b * t, y + 2, 11, 11);
}

class Button {
  String text;
  char hotkey;
  int x, y, b, h, row;
  Button(String text, char hotkey, int x, int y, int b, int h, int row) {
    this.text = text; this.hotkey = hotkey; this.x = x; this.y = y; this.b = b; this.h = h; this.row = row;
  }
  boolean contains() { return mouseX >= x && mouseX < x + b && mouseY >= y && mouseY < y + h; }
  void show() {
    boolean isPrint = hotkey == 'd';
    fill(isPrint ? (exporting ? 0xFF6A5A40 : 0xFFE96A5C) : contains() ? 0xFF5A6470 : 0xFF464D56);
    rect(x, y, b, h, 4);
    fill(245);
    textFont(isPrint ? boldFont : regularFont);
    textAlign(CENTER, CENTER);
    text(text, x + b / 2.0f, y + h / 2.0f - 1);
    textAlign(LEFT, BASELINE);
    textFont(regularFont);
  }
}
