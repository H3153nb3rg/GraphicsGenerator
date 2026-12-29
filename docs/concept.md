# Konzept: Generativer Grafik-Generator

28\. Dez. 2026

Ein lokales Processing-Programm erzeugt aus Seed und Parametern Kompositionen aus überlappenden Grundformen, stufenlos zwischen malerisch-diffus und grafisch-konkret, und gibt sie druckfertig in A2 bei 360 dpi aus.

## Was die beiden Extreme unterscheidet

Die Bilder unterscheiden sich in mehreren Eigenschaften zugleich. Ein einziger Regler „diffus ↔ konkret“ reicht deshalb nicht, jede Eigenschaft braucht einen eigenen.

| Eigenschaft | 4538.jpg (malerisch) | 4536.jpg (konkret) |
| --- | --- | --- |
| Umriss | Flächen laufen ineinander, Kanten nur teilweise lesbar | Jede Kante scharf |
| Linien | Dünn, handgezeichnet, Kreise mehrfach nachgezogen | Exakt gerade, gleichmäßig stark, in Gruppen |
| Tiefe | Entsteht aus Hell-Dunkel und Schichtung | Entsteht aus gerichtetem Schlagschatten und feiner Kantenführung |
| Transparenz | Hoch, viele lasierende Schichten | Gering, fast nur deckende Flächen |
| Material | Leinwand, Pinselspuren, Abrieb | Glatt, weiche Verläufe |
| Farbe | Ocker, Braun, Petrol, gebrochenes Weiß | Creme, Koralle, Orange, Blau, Anthrazit |
| Anordnung | Wenige Formen, viel Leere, senkrechter Rhythmus | Raster aus Rechtecken, Kreise als Akzente, Bodenlinie |

Beide Bilder sind ruhig und geordnet. Das Chaos-Ende der Skala ist durch keine Referenz belegt und deshalb eigens festgelegt (siehe Offene Punkte).

## Parametermodell

Zwei Hauptregler steuern das Bild: **Ausprägung** (diffus bis konkret) und **Ordnung** (harmonisch bis chaotisch). Sie sind unabhängig, damit auch „scharf und chaotisch“ oder „diffus und streng geordnet“ möglich ist. Jeder Hauptregler bewegt eine Gruppe von Einzelreglern, die sich auch einzeln festsetzen lassen.

| Gruppe | Einzelregler | Gesteuert von |
| --- | --- | --- |
| Kante | Weichheit in mm, Ausfransung, Anteil verlorener Kanten | Ausprägung |
| Fläche | Deckkraft, Anzahl Lasurschichten, Verlauf, Mischmodus | Ausprägung |
| Material | Leinwand, Pinselspur, Abrieb, Körnung | Ausprägung |
| Linie | Stärke, Zittern, Mehrfachstrich, Gruppen und Abstände | Ausprägung |
| Schatten | Lichtrichtung, Höhe je Form, Weichheit, Stärke | Ausprägung |
| Anordnung | Versatz, Drehung, Größenstreuung, Dichte, Auflösung der Formen | Ordnung |
| Farbe | Palette, Farbverteilung, Streuung | Eigene Auswahl, Streuung über Ordnung |
| Formen | Mischung aus Kreis, Rechteck, Bogen, Quader, Linie, Punkt | Eigene Auswahl |

**Ordnung als Störung, nicht als Zufall.** Zuerst entsteht eine geordnete Komposition aus Raster, Proportionen (etwa Goldener Schnitt) und Gewichtung. Der Regler verschiebt, dreht und skaliert die Formen dann zunehmend daraus heraus. So bleibt dasselbe Motiv beim Schieben erkennbar und springt nicht.

**Getrennte Seeds.** Anordnung, Farbe und Textur bekommen je einen eigenen Seed. Damit lässt sich zum Beispiel die Farbe neu würfeln, während die Komposition stehen bleibt.

## Aufbau des Programms

Die Komposition wird in Millimetern beschrieben, nicht in Pixeln. Vorschau und Druck zeigen dadurch dasselbe Bild, und das Format lässt sich später ändern.

*Diagram: Eine Szene in Millimetern speist Vorschau, Druck und SVG (Aufbau · von den Settings bis zur Druckdatei)*

Settings und Seeds · Hauptregler, Einzelregler, · Palette, Format\
Komposition · Raster und Proportion, · danach Störung\
Szene in mm · Formen, Höhen, Farben, · Kanten, ohne Pixel\
Vorschau · Bildschirmgröße mit Reglern, · dazu Ausschnitt in 100 %\
Druckrenderer · A2 bei 360 dpi, 16 Bit, · zeilenweise parallel\
SVG-Export · Nur Geometrie, · ohne Textur\
Dateien mit gleichem Namen · TIFF, PNG und optional SVG · JSON-Sidecar mit allen Parametern, Seeds und Programmversion\
Sidecar laden, Bild wiederholen

Processing liefert Fenster, Regler und Vorschau. Der Druckrenderer ist eigener Java-Code im selben Projekt.

## Rendering

Jede Form wird als Abstandsfunktion berechnet: Für jeden Punkt ist bekannt, wie weit er vom Umriss entfernt ist. Damit entstehen scharfe Kante, weicher Übergang, ausgefranster Rand und Schatten aus derselben Rechnung, stufenlos und ohne Weichzeichner.

- **Umriss:** Die Übergangsbreite reicht von etwa 0,05 mm (scharf) bis über 10 mm (diffus). Rauschen verschiebt den Umriss und erzeugt Ausfransung.
- **Schatten:** Jede Form hat eine Höhe über dem Grund. Lichtrichtung und Höhe bestimmen Versatz und Weichheit, ein höheres Objekt wirft also einen längeren, weicheren Schatten.
- **Transparenz:** Schichten werden in hoher Genauigkeit gemischt, wahlweise deckend, lasierend oder multiplizierend.
- **Material:** Leinwand, Pinselspur und Körnung sind in mm definiert und sehen deshalb in jeder Auflösung gleich aus.

Eine feine Körnung bleibt auch am konkreten Ende aktiv, damit große Verläufe im Druck keine Stufen zeigen.

**Testlauf in voller Größe:** 25 Formen mit Schatten, Transparenz und Körnung wurden als reiner Java-Code in 5953 × 8419 Pixeln gerechnet.

| Schritt | Konkret | Diffus |
| --- | --- | --- |
| Bild rechnen | 6,0 s | 6,7 s |
| TIFF schreiben (16 Bit, komprimiert) | 8,3 s, 221 MB | 8,2 s, 249 MB |
| PNG schreiben (16 Bit) | 7,7 s, 219 MB | 8,0 s, 248 MB |

Gemessen auf einem Server mit 4 Kernen und höchstens 3 GB Java-Speicher. Mehr Formen und aufwendigere Texturen verlängern nur das Rechnen, nicht das Schreiben.

## Druck und Export

A2 (420 × 594 mm) bei 360 dpi ergibt 5953 × 8419 Pixel, rund 50 Megapixel. TIFF mit 16 Bit ist die Druckdatei, PNG dient zum Ansehen und Weitergeben.

| Format | Zweck | Was zu beachten ist |
| --- | --- | --- |
| TIFF | Druckdatei, 16 Bit, 360 dpi, eingebettetes Farbprofil | Eigener Export über Java, weil `save()` in Processing vom 8-Bit-Bild ausgeht. Größe, Bittiefe und dpi im Testlauf geprüft, Farbprofil noch nicht |
| PNG | Ansicht, Archiv, Web | Die dpi-Angabe muss gezielt gesetzt werden. Der einfache Weg über Java schrieb im Test 1,8 statt 360 dpi |
| SVG | Bearbeitung in Illustrator oder Inkscape, Plotter | Nur Formen und Linien. Die [SVG-Bibliothek](https://github.com/processing/processing4/blob/main/java/libraries/svg/src/processing/svg/PGraphicsSVG.java) von Processing lehnt Pixelfunktionen und Filter ab |
| JSON | Sidecar mit allen Einstellungen | Gleicher Dateiname. Enthält Seeds, Parameter, Palette, Format und Programmversion |

**Ränder am SC-P900.** Mit Rand bleiben an den Kanten mindestens 3 mm frei. Bei Posterkarton und beim vorderen Einzug „No Eject Roller“ ist ein Rand 20 mm breit, und randlos ist dort nicht möglich. Außerdem weist Epson Zonen von 33 bis 39 mm aus, in denen die Druckqualität nachlassen kann ([Handbuch](https://download4.epson.biz/sec_pubs/sc-p900_series/useg/en/GUID-E30CD854-745E-4189-AD40-937A5AEBAB93.htm)). Ein bewusst gesetzter weißer Rand umgeht das meiste davon.

**360 oder 720 dpi.** 360 dpi ist der Standard im Konzept. Ein [Drucktest von Northlight Images](https://www.northlight-images.co.uk/driver-settings-and-print-detail/) sah bei 720 ppi sichtbar mehr feine Details. Das kann bei dünnen Linien lohnen, vervierfacht aber die Pixelzahl. Die Auflösung bleibt deshalb einstellbar.

**Farbe.** Das Programm bettet ein Farbprofil ein. Die Umrechnung auf das Papier übernimmt die Drucksoftware mit dem ICC-Profil des Papiers, die Farbkorrektur im Druckertreiber ist dabei [ausgeschaltet](https://www.redrivercatalog.com/infocenter/epson-surecolor-p900-windows-driver-software-tour.html).

Ein Sidecar sieht gekürzt so aus:

```json
{
  "version": "0.1.0",
  "seeds": { "anordnung": 4711, "farbe": 12, "textur": 88 },
  "format": { "breite_mm": 420, "hoehe_mm": 594, "dpi": 360, "rand_mm": 25 },
  "haupt": { "auspraegung": 0.7, "ordnung": 0.85 },
  "fest": { "schatten.weichheit_mm": 6 },
  "palette": ["#F5E6C8", "#E8695A", "#F5B04C", "#5F93A8", "#2B3644"]
}
```

## Vorgehen

Jede Etappe endet mit etwas, das sich ansehen oder drucken lässt. Das größte Risiko liegt in der Bildwirkung, nicht in der Technik. Deshalb kommt der Druck früh.

1. **Grundgerüst:** Formen, Schatten, Transparenz und scharfe Kanten, Vorschau mit Reglern, JSON speichern und laden. Ergebnis: ein Bild in der Art von 4536.jpg.
2. **Druckweg:** TIFF und PNG in A2, dazu ein Testblatt mit Linienstärken, Kantenweichheiten, Schattenverläufen und Farbfeldern. Ergebnis: der erste Druck auf dem P900.
3. **Diffuses Ende:** Ausfransung, Lasuren, Leinwand, gezeichnete Linien. Ergebnis: ein Bild in der Art von 4538.jpg und alle Stufen dazwischen.
4. **Ordnung bis Chaos:** Kompositionsregeln und Störung. Ergebnis: ein Übersichtsblatt, das Ausprägung und Ordnung gegeneinander aufträgt.
5. **Serien und SVG:** viele Varianten auf einmal rechnen, Favoriten auswählen, SVG-Export der Geometrie.

Technische Basis ist Processing 4 ([aktuell 4.5.8](https://processing.org/download/)).

## Offene Punkte

Diese Punkte sind entschieden:

- **Diffusion:** Formen verwischen durch Bewegungsunschärfe statt durch allgemeine Unschärfe. Linien sind nur am konkreten Ende scharf, sonst werden sie seitlich zu Grauschleiern.

* **Chaos:** Unordnung entsteht durch mehr und vielfältigere Objekte, die sich kubistisch überlappen und seitlich verschieben. Durchscheinende Flächen mischen dabei neue Farbtöne. Drehung und Explosion der Formen sind nur Optionen.
* **Tiefe:** Die Formen bleiben flach, der Schattenwurf erzeugt den 3D-Eindruck.
* **Bedienung:** Das einzelne, hochaufgelöste Bild für den Druck steht im Vordergrund. Serien kommen später.
* **Rechner:** Windows mit 48 GB Arbeitsspeicher. Das reicht auch für 720 dpi in A2.

Alle übrigen Empfehlungen sind bestätigt, mit zwei Ergänzungen: Der weiße Rand lässt sich als Passepartout ein- und ausschalten, und SVG ist zweitrangig.

| Nr. | Frage | Empfehlung | Bis |
| --- | --- | --- | --- |
| 1 | Randlos oder mit weißem Rand? | Weißer Rand von 25 mm, einstellbar Ja Passepartout einschaltbar | Etappe 2 |
| 2 | Welches Papier, matt oder glänzend? Gibt es ein ICC-Profil dazu? | Mattes Fine-Art-Papier, passt zu beiden Extremen Ja genau | Etappe 2 |
| 3 | Womit wird gedruckt: Epson Print Layout, Photoshop, anderes? | Das Programm erzeugt nur die Datei, gedruckt wird aus vorhandener Software Ja | Etappe 2 |
| 4 | Farbraum: sRGB oder Adobe RGB? | Mit sRGB beginnen, nach dem ersten Testblatt entscheiden | Etappe 2 |
| 5 | Nur A2 hoch oder auch Querformat, Quadrat und andere Größen? | A2 hoch als Standard, Maße frei einstellbar Ja genau | Etappe 2 |
| 6 | Farben: feste Paletten, eigene Eingabe oder aus einem Bild gezogen? | Feste Paletten plus eigene Farbwerte | Etappe 3 |
| 7 | Wofür wird SVG gebraucht: Plotter, Nachbearbeitung oder gar nicht? | Nur Geometrie exportieren, Schatten und Textur weglassen Ja svg sekundär da zu Zuwenig Struktur | Etappe 5 |

## Quellen

- [Epson SC-P900, Handbuch: bedruckbarer Bereich](https://download4.epson.biz/sec_pubs/sc-p900_series/useg/en/GUID-E30CD854-745E-4189-AD40-937A5AEBAB93.htm)
- [Northlight Images: Treibereinstellungen und Detailwiedergabe](https://www.northlight-images.co.uk/driver-settings-and-print-detail/)
- [Red River Paper: Windows-Treiber des P900](https://www.redrivercatalog.com/infocenter/epson-surecolor-p900-windows-driver-software-tour.html)
- [Processing: Download](https://processing.org/download/)
- [Processing 4: Quellcode des SVG-Exports](https://github.com/processing/processing4/blob/main/java/libraries/svg/src/processing/svg/PGraphicsSVG.java)
- [Java Image I/O: TIFF-Metadaten](https://cs-214.epfl.ch/jdk-21.0.9-docs/api/java.desktop/javax/imageio/metadata/doc-files/tiff_metadata.html)
