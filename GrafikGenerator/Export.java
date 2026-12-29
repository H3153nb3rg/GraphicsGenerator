import java.awt.*;
import java.awt.color.*;
import java.awt.image.*;
import java.io.*;
import java.util.zip.*;
import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.*;

/** Schreibt 16-Bit-RGB als TIFF und PNG, mit dpi-Angabe und eingebettetem sRGB-Profil. */
public class Export {

  static BufferedImage bild(short[] rgb, int w, int h) {
    ComponentColorModel cm = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_sRGB), false, false, Transparency.OPAQUE, DataBuffer.TYPE_USHORT);
    WritableRaster r = Raster.createInterleavedRaster(new DataBufferUShort(rgb, rgb.length), w, h, w * 3, 3, new int[] {0, 1, 2}, null);
    return new BufferedImage(cm, r, false, null);
  }

  public static void tiff(File ziel, short[] rgb, int w, int h, int dpi) throws IOException {
    BufferedImage im = bild(rgb, w, h);
    ImageWriter wr = ImageIO.getImageWritersByFormatName("tiff").next();
    ImageWriteParam p = wr.getDefaultWriteParam();
    p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
    p.setCompressionType("LZW");
    IIOMetadata md = wr.getDefaultImageMetadata(new ImageTypeSpecifier(im), p);
    String fmt = "javax_imageio_tiff_image_1.0";
    IIOMetadataNode wurzel = new IIOMetadataNode(fmt), ifd = new IIOMetadataNode("TIFFIFD");
    ifd.setAttribute("tagSets", "javax.imageio.plugins.tiff.BaselineTIFFTagSet");
    wurzel.appendChild(ifd);
    ifd.appendChild(feld(282, "XResolution", "TIFFRationals", "TIFFRational", dpi + "/1"));
    ifd.appendChild(feld(283, "YResolution", "TIFFRationals", "TIFFRational", dpi + "/1"));
    ifd.appendChild(feld(296, "ResolutionUnit", "TIFFShorts", "TIFFShort", "2"));
    byte[] icc = profil();
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < icc.length; i++) { if (i > 0) sb.append(','); sb.append(icc[i] & 255); }
    IIOMetadataNode f = new IIOMetadataNode("TIFFField"), v = new IIOMetadataNode("TIFFUndefined");
    f.setAttribute("number", "34675"); f.setAttribute("name", "ICCProfile");
    v.setAttribute("value", sb.toString());
    f.appendChild(v); ifd.appendChild(f);
    md.mergeTree(fmt, wurzel);
    schreibe(wr, p, md, im, ziel);
  }

  private static IIOMetadataNode feld(int nr, String name, String gruppe, String art, String wert) {
    IIOMetadataNode f = new IIOMetadataNode("TIFFField"), g = new IIOMetadataNode(gruppe), v = new IIOMetadataNode(art);
    f.setAttribute("number", "" + nr); f.setAttribute("name", name);
    v.setAttribute("value", wert);
    g.appendChild(v); f.appendChild(g);
    return f;
  }

  public static void png(File ziel, short[] rgb, int w, int h, int dpi) throws IOException {
    BufferedImage im = bild(rgb, w, h);
    ImageWriter wr = ImageIO.getImageWritersByFormatName("png").next();
    ImageWriteParam p = wr.getDefaultWriteParam();
    IIOMetadata md = wr.getDefaultImageMetadata(new ImageTypeSpecifier(im), p);
    String fmt = "javax_imageio_png_1.0";
    IIOMetadataNode wurzel = new IIOMetadataNode(fmt);
    ByteArrayOutputStream roh = new ByteArrayOutputStream();
    DeflaterOutputStream z = new DeflaterOutputStream(roh);
    z.write(profil()); z.close();
    IIOMetadataNode icc = new IIOMetadataNode("iCCP");
    icc.setAttribute("profileName", "sRGB");
    icc.setAttribute("compressionMethod", "deflate");
    icc.setUserObject(roh.toByteArray());
    wurzel.appendChild(icc);
    IIOMetadataNode phys = new IIOMetadataNode("pHYs");
    String ppm = "" + Math.round(dpi / 0.0254);
    phys.setAttribute("pixelsPerUnitXAxis", ppm);
    phys.setAttribute("pixelsPerUnitYAxis", ppm);
    phys.setAttribute("unitSpecifier", "meter");
    wurzel.appendChild(phys);
    md.mergeTree(fmt, wurzel);
    schreibe(wr, p, md, im, ziel);
  }

  static byte[] profil() { return ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData(); }

  /** Erst in eine Nebendatei, dann umbenennen: So bleibt nie eine halbe Druckdatei liegen. */
  private static void schreibe(ImageWriter wr, ImageWriteParam p, IIOMetadata md, BufferedImage im, File ziel) throws IOException {
    File teil = new File(ziel.getPath() + ".teil");
    teil.delete();
    try {
      try (ImageOutputStream os = ImageIO.createImageOutputStream(teil)) {
        if (os == null) throw new IOException("Kann nicht schreiben: " + teil);
        wr.setOutput(os);
        wr.write(null, new IIOImage(im, null, md), p);
      }
      if (!teil.renameTo(ziel)) throw new IOException("Kann nicht umbenennen: " + ziel);
    } finally { wr.dispose(); teil.delete(); }
  }
}
