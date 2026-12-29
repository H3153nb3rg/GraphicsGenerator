// Color panel on the right: fixed palettes, harmonies around a base color, and palettes from a picture.
// Also the busy display on the preview.

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

final int COLORS = 330;
final int CONTENT_Y = 112;
final int TILE_H = 38;
boolean colorsOpen = true;
int colorTab = ColorSetup.FIXED;
Palette currentPalette = Palette.ALL[0];

// Palettes on offer: the built-in ones, then the files in data/palettes
class PaletteEntry {
  Palette palette;
  File file;             // null for built-in palettes
  PaletteEntry(Palette palette, File file) { this.palette = palette; this.file = file; }
}
ArrayList<PaletteEntry> library = new ArrayList<PaletteEntry>();
int paletteScroll = 0;   // rows

// Clickable areas of the panel, renewed with every frame
class Area {
  float x, y, w, h;
  boolean drags;
  Runnable action;
  Area(float x, float y, float w, float h, boolean drags, Runnable action) {
    this.x = x; this.y = y; this.w = w; this.h = h; this.drags = drags; this.action = action;
  }
  boolean contains() { return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h; }
}
ArrayList<Area> areas = new ArrayList<Area>();
Area pressedArea = null;

// Text input: "hex" = base color, "name" = name of a palette to save
String editing = null;
String typed = "";

// Picture for the palette, read in the background
volatile ImageColors newImage;
volatile PImage newThumb;
volatile boolean readingImage = false;
PImage thumb;
String thumbName = "";

PImage wheel;
float wheelLight = -1;

int colorsX() { return width - COLORS; }
int previewRight() { return colorsOpen ? width - COLORS : width; }

void colorsChanged() { invalidate(); }

// ---------- palette files ----------

File paletteFolder() { return new File(dataPath("palettes")); }

void loadPalettes() {
  library.clear();
  for (Palette p : Palette.ALL) library.add(new PaletteEntry(p, null));
  File[] files = paletteFolder().listFiles();
  if (files == null) return;
  java.util.Arrays.sort(files);
  for (File f : files) {
    if (!f.getName().toLowerCase().endsWith(".json")) continue;
    try {
      library.add(new PaletteEntry(Palette.fromJson(loadJSONObject(f)), f));
    } catch (Exception e) {
      message = "Not a valid palette: " + f.getName();
    }
  }
}

void savePalette(String name) {
  name = name.trim();
  if (name.length() == 0) { message = "The palette needs a name"; return; }
  String base = name.toLowerCase().replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
  if (base.length() == 0) base = "palette";
  File f = new File(paletteFolder(), base + ".json");
  for (int i = 2; f.exists(); i++) f = new File(paletteFolder(), base + "-" + i + ".json");
  int[] list = currentPalette.colors;
  if (!saveJSONObject(Palette.toJson(name, list), f.getAbsolutePath())) { message = "Saving failed: " + f.getName(); return; }
  loadPalettes();
  st.colors.fixed = Palette.of(name, list, false);
  st.colors.source = colorTab = ColorSetup.FIXED;
  paletteScroll = 999;
  message = "Palette saved: data/palettes/" + f.getName();
  colorsChanged();
}

/** Moves the file to the subfolder removed, so nothing is lost. */
void removePalette(PaletteEntry e) {
  if (e.file == null) { message = "Built-in palettes cannot be removed"; return; }
  File folder = new File(paletteFolder(), "removed");
  folder.mkdirs();
  File target = new File(folder, e.file.getName());
  for (int i = 2; target.exists(); i++) target = new File(folder, i + "-" + e.file.getName());
  message = e.file.renameTo(target) ? "Moved to data/palettes/removed: " + e.palette.name : "Could not remove " + e.palette.name;
  loadPalettes();
}

// ---------- harmony and picture ----------

void rollHarmony() {
  st.colors.roll(dice);
  colorTab = ColorSetup.HARMONY;
  message = "New harmony: " + Harmony.RULES[st.colors.rule] + " around " + OkColor.hex(Harmony.base(st.colors));
}

void useBase(int rgb) {
  st.colors.setBase(rgb);
  colorTab = ColorSetup.HARMONY;
  message = "Base color " + OkColor.hex(rgb);
  colorsChanged();
}

void chooseImage() { selectInput("Choose a picture for the palette (JPG, PNG, GIF, BMP)", "imageSelected"); }

public void imageSelected(File f) {
  if (f == null) return;
  readingImage = true;
  try {
    BufferedImage picture = readSmall(f, 400);
    int w = picture.getWidth(), h = picture.getHeight();
    ImageColors found = ImageColors.of(f.getName(), picture.getRGB(0, 0, w, h, null, 0, w));
    newThumb = makeThumb(picture, 300, 200);
    newImage = found;
  } catch (Exception e) {
    message = "Picture not readable: " + e.getMessage();
  } finally {
    readingImage = false;
  }
}

/** Takes over a picture that was read in the background. */
void takeImage() {
  if (newImage == null) return;
  thumb = newThumb;
  st.colors.image = newImage;
  newImage = null;
  thumbName = st.colors.image.name;
  st.colors.source = colorTab = ColorSetup.IMAGE;
  message = "Colors from " + thumbName;
  colorsChanged();
}

/** Only a small copy is read, so large camera files are quick. */
BufferedImage readSmall(File f, int longSide) throws java.io.IOException {
  ImageInputStream in = ImageIO.createImageInputStream(f);
  java.util.Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
  if (readers == null || !readers.hasNext()) {
    if (in != null) in.close();
    throw new java.io.IOException("unknown format, please save it as JPG or PNG");
  }
  ImageReader r = readers.next();
  try {
    r.setInput(in, true, true);
    int step = max(1, max(r.getWidth(0), r.getHeight(0)) / longSide);
    ImageReadParam p = r.getDefaultReadParam();
    p.setSourceSubsampling(step, step, 0, 0);
    return r.read(0, p);
  } finally {
    r.dispose();
    in.close();
  }
}

PImage makeThumb(BufferedImage picture, int maxW, int maxH) {
  float s = min(maxW / (float) picture.getWidth(), maxH / (float) picture.getHeight());
  int w = max(1, round(picture.getWidth() * s)), h = max(1, round(picture.getHeight() * s));
  BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
  Graphics2D g2 = small.createGraphics();
  g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  g2.drawImage(picture, 0, 0, w, h, null);
  g2.dispose();
  PImage out = createImage(w, h, RGB);
  small.getRGB(0, 0, w, h, out.pixels, 0, w);
  out.updatePixels();
  return out;
}

// ---------- input ----------

/** True if the click belonged to the color panel. */
boolean pressColors() {
  if (editing != null) { editing = null; }
  if (!colorsOpen || mouseX < colorsX()) return false;
  for (Area a : areas) if (a.contains()) { pressedArea = a; a.action.run(); break; }
  return true;
}

void typeKey() {
  if (key == ESC) { key = 0; editing = null; return; }      // ESC must not close the program here
  if (key == CODED) return;
  if (key == ENTER || key == RETURN) {
    String what = editing;
    editing = null;
    if (what.equals("name")) savePalette(typed);
    else {
      Integer c = OkColor.parseHex(typed);
      if (c == null) message = "Please enter a color as hex, for example #D7263D"; else useBase(c);
    }
  } else if (key == BACKSPACE) { if (typed.length() > 0) typed = typed.substring(0, typed.length() - 1); }
  else if (key == 22) {                                     // Ctrl+V
    try {
      Object text = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
      typed = shorten(text.toString().trim(), 40);
    } catch (Exception e) { message = "Nothing to paste"; }
  } else if (key >= 32 && key != DELETE && typed.length() < 40) typed += key;
}

String shorten(String s, int n) { return s.length() > n ? s.substring(0, n - 1) + "…" : s; }

// ---------- drawing ----------

void drawColors() {
  areas.clear();
  currentPalette = st.colors.palette();
  final int x = colorsX() + 15;
  noStroke();
  fill(34);
  rect(colorsX(), 0, COLORS, height);
  textFont(boldFont);
  fill(240);
  textAlign(LEFT, BASELINE);
  text("Colors", x, 26);
  textFont(regularFont);
  fill(150);
  textAlign(RIGHT, BASELINE);
  text(shorten(currentPalette.name, 36), x + 300, 26);
  textAlign(LEFT, BASELINE);

  final int[] list = currentPalette.colors;
  drawSwatches(list, x, 38, 300, 28);
  areas.add(new Area(x, 38, 300, 28, false, new Runnable() { public void run() {
    int c = list[constrain((mouseX - x) * list.length / 300, 0, list.length - 1)];
    if (colorTab == ColorSetup.HARMONY) useBase(c); else message = "Color " + OkColor.hex(c);
  } }));

  String[] tabs = { "Palettes", "Harmony", "Image" };
  for (int i = 0; i < 3; i++) {
    final int tab = i;
    drawOption(tabs[i], x + i * 102, 76, 96, 26, colorTab == i, true, new Runnable() { public void run() {
      colorTab = tab;
      if (tab == ColorSetup.IMAGE && st.colors.image == null) return;   // nothing to use yet
      st.colors.source = tab;
      colorsChanged();
    } });
  }
  if (colorTab == ColorSetup.FIXED) drawPalettes(x);
  else if (colorTab == ColorSetup.HARMONY) drawHarmony(x);
  else drawImageTab(x);

  int y = height - 66;
  boolean canSave = !st.colors.usesBuiltIn();
  if ("name".equals(editing)) drawInput(x, y, 300, "Palette name: ");
  else {
    drawOption("Save as palette", x, y, 146, 26, false, canSave, new Runnable() { public void run() {
      editing = "name";
      typed = st.colors.source == ColorSetup.FIXED ? currentPalette.name + " copy" : currentPalette.name.replaceAll("\\.[A-Za-z]+$", "");
    } });
    drawOption(st.colors.darkGround ? "Background: dark" : "Background: light", x + 154, y, 146, 26, false, canSave && !st.isPrism(), new Runnable() { public void run() {
      st.colors.darkGround = !st.colors.darkGround;
      colorsChanged();
    } });
  }
  fill(150);
  text("name".equals(editing) ? "Enter saves, Esc cancels" : colorTab == ColorSetup.FIXED ? "Right-click removes a palette of your own" :
    colorTab == ColorSetup.HARMONY ? "Click a color above to use it as base color" : "", x, y + 46);
}

void drawSwatches(int[] list, float x, float y, float w, float h) {
  noStroke();
  for (int i = 0; i < list.length; i++) {
    fill(0xFF000000 | list[i]);
    float a = round(i * w / list.length), b = round((i + 1) * w / list.length);
    rect(x + a, y, b - a, h);
  }
}

void drawOption(String label, int x, int y, int w, int h, boolean chosen, boolean enabled, Runnable action) {
  Area a = new Area(x, y, w, h, false, action);
  noStroke();
  fill(!enabled ? 0xFF2E3236 : chosen ? 0xFF5F93A8 : a.contains() ? 0xFF5A6470 : 0xFF464D56);
  rect(x, y, w, h, 4);
  fill(enabled ? 245 : 110);
  textAlign(CENTER, CENTER);
  text(label, x + w / 2.0f, y + h / 2.0f - 1);
  textAlign(LEFT, BASELINE);
  if (enabled) areas.add(a);
}

void drawInput(int x, int y, int w, String label) {
  stroke(0xFFF6B24E);
  fill(24);
  rect(x, y, w, 25, 4);
  noStroke();
  fill(245);
  text(label + typed + (millis() / 500 % 2 == 0 ? "|" : ""), x + 6, y + 17);
}

void drawColorSlider(final String controlKey, final int x, final int y) {
  final Settings.Control c = ColorSetup.control(controlKey);
  float v = st.colors.value(controlKey);
  fill(0xFFD0D0D0);
  text(c.label, x, y + 14);
  drawBar(x + 135, y + 8, 115, (v - c.min) / (c.max - c.min), 0xFF8A98A5);
  fill(170);
  textAlign(RIGHT, BASELINE);
  text(c.max > 1 ? str(round(v)) : nf(v, 0, 2), x + 300, y + 14);
  textAlign(LEFT, BASELINE);
  areas.add(new Area(x + 125, y, 135, 20, true, new Runnable() { public void run() {
    float w = c.min + (c.max - c.min) * constrain((mouseX - x - 135) / 115.0f, 0, 1);
    st.colors.set(controlKey, c.max > 1 ? round(w) : w);
    colorsChanged();
  } }));
}

void drawPalettes(int x) {
  int visible = max(1, (height - 72 - CONTENT_Y) / TILE_H), rows = (library.size() + 1) / 2;
  paletteScroll = constrain(paletteScroll, 0, max(0, rows - visible));
  for (int i = paletteScroll * 2; i < min(library.size(), (paletteScroll + visible) * 2); i++) {
    final PaletteEntry e = library.get(i);
    int tx = x + i % 2 * 154, ty = CONTENT_Y + (i / 2 - paletteScroll) * TILE_H;
    boolean chosen = st.colors.source == ColorSetup.FIXED && e.palette.name.equals(st.colors.fixed.name) && java.util.Arrays.equals(e.palette.colors, st.colors.fixed.colors);
    Area a = new Area(tx, ty, 146, TILE_H - 4, false, new Runnable() { public void run() {
      if (mouseButton == RIGHT) { removePalette(e); return; }
      st.colors.fixed = e.palette;
      st.colors.source = ColorSetup.FIXED;
      colorsChanged();
    } });
    noStroke();
    fill(chosen ? 0xFF5F93A8 : a.contains() ? 0xFF464D56 : 0xFF2A2D31);
    rect(tx, ty, 146, TILE_H - 4, 4);
    fill(chosen ? 255 : 210);
    text(shorten(e.palette.name, 22), tx + 6, ty + 14);
    drawSwatches(e.palette.colors, tx + 6, ty + 19, 134, 10);
    areas.add(a);
  }
  if (rows > visible) {
    fill(70);
    rect(x + 305, CONTENT_Y, 4, visible * TILE_H - 4, 2);
    fill(150);
    rect(x + 305, CONTENT_Y + (visible * TILE_H - 4) * paletteScroll / (float) rows, 4, (visible * TILE_H - 4) * visible / (float) rows, 2);
  }
}

void drawHarmony(int x) {
  int d = constrain(height - 72 - CONTENT_Y - 236, 110, 206);
  drawWheel(x, CONTENT_Y, d);
  int sx = x + d + 12, sw = 300 - d - 12;
  fill(0xFF000000 | Harmony.base(st.colors));
  rect(sx, CONTENT_Y, sw, 26, 4);
  if ("hex".equals(editing)) drawInput(sx, CONTENT_Y + 32, sw, "");
  else drawOption(OkColor.hex(Harmony.base(st.colors)), sx, CONTENT_Y + 32, sw, 26, false, true, new Runnable() { public void run() {
    editing = "hex";
    typed = "#";
  } });
  drawOption("Roll (H)", sx, CONTENT_Y + 64, sw, 26, false, true, new Runnable() { public void run() { runAction('h'); } });

  int y = CONTENT_Y + d + 10;
  for (int i = 0; i < Harmony.RULES.length; i++) {
    final int rule = i;
    drawOption(Harmony.RULES[i], x + i % 2 * 154, y + i / 2 * 26, 146, 23, st.colors.rule == i, true, new Runnable() { public void run() {
      st.colors.rule = rule;
      st.colors.source = ColorSetup.HARMONY;
      colorsChanged();
    } });
  }
  for (int i = 0; i < 6; i++) drawColorSlider(ColorSetup.CONTROLS[i].key, x, y + 106 + i * 20);
}

/** All hues at the lightness of the base color: grey in the middle, the strongest color a screen can show at the rim. */
void drawWheel(final int x, final int y, final int d) {
  final float r = d / 2.0f;
  // Very dark and very light wheels would be unreadable
  float light = constrain(round(st.colors.value("base_light") * 50) / 50.0f, 0.3f, 0.9f);
  if (wheel == null || light != wheelLight || wheel.width != d) {
    wheelLight = light;
    float[] rim = new float[361];
    for (int k = 0; k <= 360; k++) rim[k] = (float) OkColor.maxChroma(light, k);
    wheel = createImage(d, d, ARGB);
    for (int k = 0; k < wheel.pixels.length; k++) {
      float a = (k % d + 0.5f - r) / r, b = (r - k / d - 0.5f) / r, out = sqrt(a * a + b * b);
      int alpha = round(255 * constrain((1 - out) * r, 0, 1));
      if (alpha == 0) continue;
      float hue = (degrees(atan2(b, a)) + 360) % 360;
      wheel.pixels[k] = alpha << 24 | OkColor.fromLch(light, out * lerp(rim[(int) hue], rim[(int) hue + 1], hue % 1), hue);
    }
    wheel.updatePixels();
  }
  image(wheel, x, y);
  int[] list = currentPalette.colors;
  for (int k = list.length - 1; k >= 0; k--) {
    double[] c = OkColor.toLch(list[k]);
    float out = c[1] < 0.002 ? 0 : r * min(1, (float) (c[1] / Math.max(0.001, OkColor.maxChroma(c[0], c[2])))), hue = radians((float) c[2]);
    boolean base = k == 0 && st.colors.source == ColorSetup.HARMONY;
    stroke(base ? 255 : 0);
    strokeWeight(base ? 3 : 1);
    fill(0xFF000000 | list[k]);
    ellipse(x + r + out * cos(hue), y + r - out * sin(hue), base ? 17 : 10, base ? 17 : 10);
  }
  strokeWeight(1);
  noStroke();
  areas.add(new Area(x, y, d, d, true, new Runnable() { public void run() {
    float a = (mouseX - x - r) / r, b = (y + r - mouseY) / r, hue = (degrees(atan2(b, a)) + 360) % 360;
    st.colors.set("base_hue", hue);
    st.colors.set("base_chroma", min(1, sqrt(a * a + b * b)) * OkColor.maxChroma(st.colors.value("base_light"), hue));
    st.colors.source = ColorSetup.HARMONY;
    colorsChanged();
  } }));
}

void drawImageTab(int x) {
  drawOption("Load picture (I)", x, CONTENT_Y, 146, 26, false, !readingImage, new Runnable() { public void run() { chooseImage(); } });
  if (st.colors.image == null) {
    fill(170);
    text("Takes the colors from a photo or a painting. JPG, PNG, GIF and BMP work.", x, CONTENT_Y + 40, 300, 60);
    return;
  }
  drawColorSlider("image_count", x, CONTENT_Y + 36);
  drawColorSlider("accents", x, CONTENT_Y + 56);
  fill(170);
  text(shorten(st.colors.image.name, 42), x, CONTENT_Y + 96);
  if (thumb == null || !thumbName.equals(st.colors.image.name)) return;
  final int ty = CONTENT_Y + 106;
  image(thumb, x, ty);
  areas.add(new Area(x, ty, thumb.width, thumb.height, false, new Runnable() { public void run() {
    int tx = constrain(mouseX - colorsX() - 15, 0, thumb.width - 1);
    useBase(thumb.pixels[constrain(mouseY - ty, 0, thumb.height - 1) * thumb.width + tx] & 0xFFFFFF);
  } }));
  text("Click the picture to use that color as harmony base.", x, ty + thumb.height + 8, 300, 40);
}

// ---------- busy display ----------

int busySince = 0;
boolean wasBusy = false;

/** A small turning ring with the progress in percent, shown as soon as something takes longer than a moment. */
void drawBusy() {
  boolean busy = exporting || readingImage || rendering || dirty;
  if (busy && !wasBusy) busySince = millis();
  wasBusy = busy;
  if (!busy || millis() - busySince < 150) return;
  Renderer r = exporting ? exportRenderer : activeRenderer;
  String percent = r != null && !readingImage ? " " + floor(r.progress * 100) + " %" : "";
  String label = exporting ? (r == null ? "Writing file" : "Exporting") + percent + (dirty ? ", then preview" : "")
    : readingImage ? "Reading picture" : "Updating preview" + percent;
  textFont(regularFont);
  float w = textWidth(label) + 44, x = PANEL + 14, y = 14;
  noStroke();
  fill(20, 215);
  rect(x, y, w, 30, 15);
  noFill();
  strokeWeight(3);
  stroke(255, 60);
  ellipse(x + 18, y + 15, 14, 14);
  stroke(0xFFF6B24E);
  float turn = millis() / 160.0f;
  arc(x + 18, y + 15, 14, 14, turn, turn + 1.7f);
  strokeWeight(1);
  noStroke();
  fill(245);
  text(label, x + 33, y + 19);
}
