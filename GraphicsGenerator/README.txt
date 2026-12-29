Graphics Generator 0.5.0

Getting started
  1. Install Processing 4: https://processing.org/download/
  2. Unzip the folder GraphicsGenerator. Keep the folder name as it is.
  3. Open GraphicsGenerator.pde and press Play. No extra libraries are needed.

Controls
  The two large sliders drive the whole image: diffuse to crisp, chaos to order.
  Towards chaos, more overlapping and translucent objects appear. Towards diffuse, they blur along their motion.
  Dragging a detail slider pins it (orange). Right-click releases it, R releases all.
  "Blurred layers" sets how much of the stack is blurred, counted from the bottom. The layers above stay crisp.
  "Angle step per layer" turns the motion from layer to layer, 90 = alternating sideways and vertical.
  Motion angle: 0 = sideways, 90 = vertical. Pigment mix: 0 = simple transparency, 1 = mixes like paint.
  Sliders marked "Option" are off until you move them: rotation, explosion, blur, fray.
  V switches the style. Relief: stacked shapes with shadows. Prism: hundreds of translucent overlays in zones of color.
  Z edits the zones of the prism style on the preview. Fill = light or shadow, ring = warm or cool.
    Drag moves a zone, a click on a free spot adds one, right-click deletes one.
    Mouse wheel or up/down changes the light, Shift + wheel or left/right changes warm and cool.
  Zones placed by hand are saved with the image. R removes them, then the zones follow the color seed again.
  A, F and T roll a new layout, new colors and a new texture independently.
  G changes the format, M switches the passepartout on and off.
  The ring at the top left of the preview turns while a new preview, an export or a picture is being computed.
  Click the image to see that spot at print resolution, click again to return.
  S saves the settings, O opens them. The folder examples contains settings files to try.
  D exports a lossless PNG (8 bit, sRGB profile, correct dpi) plus the matching JSON file.

Colors
  The panel on the right sets the colors, P hides and shows it. It works like the one in the project Stripes.
  Palettes: click one to use it. The built-in ones come first, then the files in data/palettes.
    A palette file holds a name and a list of hex colors, the same format as in Stripes, so files can be copied over.
    Right-click moves a palette of your own to data/palettes/removed.
  Harmony: colors computed from one base color. Pick it on the wheel, as a hex value or from the strip at the top.
    Eight rules, H rolls a new harmony. Number, fan and ranges of the colors have sliders.
  Image: I loads a picture (JPG, PNG, GIF, BMP) and takes its colors. "Accents" lets small, striking spots in.
    A click on the picture makes that color the base of a harmony.
  "Save as palette" keeps the current harmony or picture colors as a palette file.
  "Background" switches between light and dark for the relief style, except with the built-in palettes.
  In the prism style the warmer half of the colors goes to the warm zones, the cooler half to the cool zones.
  The settings file contains all colors, so an image does not need the palette file or the picture again.
  Copy data/palettes over when you install a new version.

All files are written to the subfolder output.
Width, height, margin and dpi (72 to 720) can be changed in the JSON file under "format".
Under "export", "bits": 16 writes 16 bits per channel (about five times larger) and "tiff": true adds a TIFF.

Printing
  Print the PNG at 100% size, without scaling.
