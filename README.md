# Graphics Generator

Generative graphic art for large prints, written in Processing (Java). Overlapping geometric shapes, adjustable from
harmonious order to chaos and from diffuse to crisp. Exports A2 at 360 dpi as PNG, with all settings in a JSON file next to it.

![Color panel with a harmony](docs/images/colors-harmony-0.5.png)

## Getting started

1. Install [Processing 4](https://processing.org/download/). No extra libraries are needed.
2. Open `GraphicsGenerator/GraphicsGenerator.pde` and press Play.

All controls are described in [README.txt](GraphicsGenerator/README.txt).

## Styles

**Relief:** stacked shapes with drop shadows. Lower layers blur along their motion, upper ones stay crisp.

![Relief examples](docs/images/examples-0.3.png)

**Prism:** hundreds of translucent overlays. Zones set directly on the preview decide where it is light, dark, warm or cool.

![Prism examples](docs/images/examples-0.4.png)

## Colors

Fixed palettes, harmonies around a base color, or the colors of a picture. Harmonies and picture palettes follow the
method of [Stripes](https://github.com/H3153nb3rg/Stripes), and the palette files have the same format.

![One motif per style in seven sets of colors](docs/images/colors-0.5.png)

## Contents

| Path | Content |
| --- | --- |
| `GraphicsGenerator/` | The sketch: window (`.pde`), scenes, renderers and export (`.java`) |
| `GraphicsGenerator/examples/` | Settings files to open with O |
| `GraphicsGenerator/data/palettes/` | Palettes as JSON, more files can be added |
| `docs/concept.md` | Concept from the start of the project (German) |
| `docs/images/` | Previews of all versions |

Every version from 0.1.0 on is a commit of its own in the history.
