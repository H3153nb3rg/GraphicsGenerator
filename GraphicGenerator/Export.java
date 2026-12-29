import java.awt.*;
import java.awt.color.*;
import java.awt.image.*;
import java.io.*;
import java.util.zip.*;
import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.*;

/** Writes RGB with 8 or 16 bits per channel as PNG and TIFF, with dpi and an embedded sRGB profile. */
public class Export {

  static BufferedImage toBuffered(short[] rgb, int w, int h, int bits) {
    ColorSpace cs = ColorSpace.getInstance(ColorSpace.CS_sRGB);
    int type = bits == 16 ? DataBuffer.TYPE_USHORT : DataBuffer.TYPE_BYTE;
    DataBuffer data;
    if (bits == 16) data = new DataBufferUShort(rgb, rgb.length);
    else {
      byte[] b = new byte[rgb.length];
      for (int i = 0; i < b.length; i++) b[i] = (byte) (((rgb[i] & 0xFFFF) + 128) / 257);
      data = new DataBufferByte(b, b.length);
    }
    ComponentColorModel cm = new ComponentColorModel(cs, false, false, Transparency.OPAQUE, type);
    WritableRaster r = Raster.createInterleavedRaster(data, w, h, w * 3, 3, new int[] {0, 1, 2}, null);
    return new BufferedImage(cm, r, false, null);
  }

  public static void tiff(File target, short[] rgb, int w, int h, int dpi, int bits) throws IOException {
    BufferedImage im = toBuffered(rgb, w, h, bits);
    ImageWriter wr = ImageIO.getImageWritersByFormatName("tiff").next();
    ImageWriteParam p = wr.getDefaultWriteParam();
    p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
    p.setCompressionType("LZW");
    IIOMetadata md = wr.getDefaultImageMetadata(new ImageTypeSpecifier(im), p);
    String fmt = "javax_imageio_tiff_image_1.0";
    IIOMetadataNode root = new IIOMetadataNode(fmt), ifd = new IIOMetadataNode("TIFFIFD");
    ifd.setAttribute("tagSets", "javax.imageio.plugins.tiff.BaselineTIFFTagSet");
    root.appendChild(ifd);
    ifd.appendChild(tiffField(282, "XResolution", "TIFFRationals", "TIFFRational", dpi + "/1"));
    ifd.appendChild(tiffField(283, "YResolution", "TIFFRationals", "TIFFRational", dpi + "/1"));
    ifd.appendChild(tiffField(296, "ResolutionUnit", "TIFFShorts", "TIFFShort", "2"));
    byte[] icc = profile();
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < icc.length; i++) { if (i > 0) sb.append(','); sb.append(icc[i] & 255); }
    IIOMetadataNode f = new IIOMetadataNode("TIFFField"), v = new IIOMetadataNode("TIFFUndefined");
    f.setAttribute("number", "34675"); f.setAttribute("name", "ICCProfile");
    v.setAttribute("value", sb.toString());
    f.appendChild(v); ifd.appendChild(f);
    md.mergeTree(fmt, root);
    write(wr, p, md, im, target);
  }

  private static IIOMetadataNode tiffField(int nr, String name, String group, String type, String value) {
    IIOMetadataNode f = new IIOMetadataNode("TIFFField"), g = new IIOMetadataNode(group), v = new IIOMetadataNode(type);
    f.setAttribute("number", "" + nr); f.setAttribute("name", name);
    v.setAttribute("value", value);
    g.appendChild(v); f.appendChild(g);
    return f;
  }

  public static void png(File target, short[] rgb, int w, int h, int dpi, int bits) throws IOException {
    BufferedImage im = toBuffered(rgb, w, h, bits);
    ImageWriter wr = ImageIO.getImageWritersByFormatName("png").next();
    ImageWriteParam p = wr.getDefaultWriteParam();
    p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
    p.setCompressionQuality(0);          // smallest file, PNG stays lossless
    IIOMetadata md = wr.getDefaultImageMetadata(new ImageTypeSpecifier(im), p);
    String fmt = "javax_imageio_png_1.0";
    IIOMetadataNode root = new IIOMetadataNode(fmt);
    ByteArrayOutputStream raw = new ByteArrayOutputStream();
    DeflaterOutputStream z = new DeflaterOutputStream(raw);
    z.write(profile()); z.close();
    IIOMetadataNode icc = new IIOMetadataNode("iCCP");
    icc.setAttribute("profileName", "sRGB");
    icc.setAttribute("compressionMethod", "deflate");
    icc.setUserObject(raw.toByteArray());
    root.appendChild(icc);
    IIOMetadataNode phys = new IIOMetadataNode("pHYs");
    String ppm = "" + Math.round(dpi / 0.0254);
    phys.setAttribute("pixelsPerUnitXAxis", ppm);
    phys.setAttribute("pixelsPerUnitYAxis", ppm);
    phys.setAttribute("unitSpecifier", "meter");
    root.appendChild(phys);
    md.mergeTree(fmt, root);
    write(wr, p, md, im, target);
  }

  static byte[] profile() { return ICC_Profile.getInstance(ColorSpace.CS_sRGB).getData(); }

  /** Writes to a side file first, then renames it, so a half-written print file is never left behind. */
  private static void write(ImageWriter wr, ImageWriteParam p, IIOMetadata md, BufferedImage im, File target) throws IOException {
    File part = new File(target.getPath() + ".part");
    part.delete();
    try {
      try (ImageOutputStream os = ImageIO.createImageOutputStream(part)) {
        if (os == null) throw new IOException("Cannot write: " + part);
        wr.setOutput(os);
        wr.write(null, new IIOImage(im, null, md), p);
      }
      if (!part.renameTo(target)) throw new IOException("Cannot rename: " + target);
    } finally { wr.dispose(); part.delete(); }
  }
}
