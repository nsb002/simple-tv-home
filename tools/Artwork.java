import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.File;
import java.util.Random;
import javax.imageio.*;
import javax.imageio.stream.FileImageOutputStream;

/** Draws the backgrounds, the icon and the banner. Usage: java Artwork.java <folder> */
public class Artwork {
  static final int W = 1920, H = 1080;

  record Theme(String name, long seed, int skyTop, int skyBottom, int[] dark, int[] mid, int[] light, int vein) {}

  static final Theme[] THEMES = {
    new Theme("bg_leaves", 7, 0x0B2A1C, 0x04120C, new int[]{0x0E3B26, 0x124A2E, 0x0B3322},
        new int[]{0x1B6B3E, 0x23804A, 0x176038}, new int[]{0x3FA35C, 0x57B868, 0x2F9152}, 0xCDEFC0),
    new Theme("bg_autumn", 21, 0x33170C, 0x120806, new int[]{0x4A2110, 0x5A2A12, 0x3D1A10},
        new int[]{0x9A4A1C, 0xB05A20, 0x86361A}, new int[]{0xD98A34, 0xE3A447, 0xC4602A}, 0xFFE3B0),
    new Theme("bg_dusk", 33, 0x15233F, 0x070B18, new int[]{0x182B4E, 0x1E355C, 0x142445},
        new int[]{0x2B5078, 0x34628C, 0x27456E}, new int[]{0x4F8DAE, 0x67A5BF, 0x447A9E}, 0xCFEBF5),
  };

  public static void main(String[] a) throws Exception {
    File out = new File(a[0]);
    out.mkdirs();
    for (Theme t : THEMES) jpeg(background(t), new File(out, t.name + ".jpg"));
    ImageIO.write(badge(320, 180, true), "png", new File(out, "banner.png"));
    ImageIO.write(badge(192, 192, false), "png", new File(out, "icon.png"));
  }

  static BufferedImage background(Theme t) {
    Random r = new Random(t.seed);
    BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = graphics(img);
    g.setPaint(new GradientPaint(0, 0, new Color(t.skyTop), W * .35f, H, new Color(t.skyBottom)));
    g.fillRect(0, 0, W, H);
    // Three depths: far leaves are dark and blurred, near ones are bright and sharp.
    layer(g, r, t.dark, t.vein, 46, 260, 430, .10f, 14, 0);
    layer(g, r, t.mid, t.vein, 30, 300, 480, .22f, 5, .30);
    light(g, W * .16f, -H * .10f, 1150, new Color(t.vein), 46);
    layer(g, r, t.light, t.vein, 20, 330, 560, .40f, 0, .62);
    // A soft shade behind the clock and the tiles keeps the text readable.
    g.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H * .53f), W * .62f, new float[]{0, .55f, 1},
        new Color[]{alpha(t.skyBottom, 190), alpha(t.skyBottom, 120), alpha(t.skyBottom, 0)}));
    g.fillRect(0, 0, W, H);
    g.dispose();
    return img;
  }

  /** Scatters leaves, outside an ellipse in the middle of the given relative size. */
  static void layer(Graphics2D to, Random r, int[] colors, int vein, int count, int min, int max,
      float veinAlpha, int blur, double clear) {
    BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB_PRE);
    Graphics2D g = graphics(img);
    for (int i = 0, tries = 0; i < count && tries < 4000; tries++) {
      double x = r.nextDouble() * (W + 300) - 150, y = r.nextDouble() * (H + 300) - 150;
      double dx = (x - W / 2.0) / (W / 2.0), dy = (y - H / 2.0) / (H / 2.0);
      if (Math.hypot(dx, dy) < clear * 1.45) continue;
      // Leaves hang inwards from the nearest edge, with some variation.
      double angle = Math.atan2(-dy, -dx) + (r.nextDouble() - .5) * 1.7;
      double size = min + r.nextDouble() * (max - min);
      AffineTransform old = g.getTransform();
      g.translate(x - Math.cos(angle) * size * .45, y - Math.sin(angle) * size * .45);
      g.rotate(angle);
      leaf(g, r, size, size * (.17 + r.nextDouble() * .09), (r.nextDouble() - .5) * size * .22,
          new Color(colors[r.nextInt(colors.length)]), new Color(vein), veinAlpha);
      g.setTransform(old);
      i++;
    }
    g.dispose();
    to.drawImage(blur > 0 ? blur(img, blur) : img, 0, 0, null);
  }

  /** One leaf along the x axis: two shaded halves, a middle rib and side veins. */
  static void leaf(Graphics2D g, Random r, double len, double half, double bend, Color c, Color vein, float veinAlpha) {
    Path2D rib = new Path2D.Double();
    rib.moveTo(0, 0);
    rib.quadTo(len * .5, bend, len, 0);
    for (int s = 5; s > 0; s--) { // soft shadow
      AffineTransform old = g.getTransform();
      g.translate(s * 2.2, s * 3);
      g.setColor(new Color(0, 0, 0, 16));
      g.fill(outline(len, half, bend, 0));
      g.setTransform(old);
    }
    for (int side : new int[]{-1, 1}) {
      Color in = side < 0 ? mix(c, Color.WHITE, .10) : mix(c, Color.BLACK, .12);
      g.setPaint(new GradientPaint(0, 0, mix(in, Color.BLACK, .32), (float) len, (float) (side * half), mix(in, Color.WHITE, .10)));
      g.fill(outline(len, half, bend, side));
    }
    g.setStroke(new BasicStroke((float) Math.max(1, len / 330), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    Shape clip = g.getClip();
    g.clip(outline(len, half, bend, 0));
    g.setColor(alpha(vein.getRGB(), Math.round(255 * veinAlpha * .45f)));
    for (double u = .08; u < .93; u += .062) {
      double x = u * len, y = 2 * u * (1 - u) * bend, reach = len * .20;
      for (int side : new int[]{-1, 1}) {
        QuadCurve2D q = new QuadCurve2D.Double(x, y, x + reach * .5, y + side * half * .42, x + reach, y + side * half * 1.08);
        g.draw(q);
      }
    }
    g.setClip(clip);
    g.setStroke(new BasicStroke((float) Math.max(1.4, len / 170), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(alpha(vein.getRGB(), Math.round(255 * veinAlpha)));
    g.draw(rib);
  }

  /** side 0 is the whole leaf, -1 and 1 are its halves. */
  static Shape outline(double len, double half, double bend, int side) {
    Path2D p = new Path2D.Double();
    p.moveTo(0, 0);
    if (side <= 0) p.curveTo(len * .18, bend * .4 - half * 1.35, len * .68, bend * .7 - half * 1.25, len, 0);
    else p.quadTo(len * .5, bend, len, 0);
    if (side >= 0) p.curveTo(len * .68, bend * .7 + half * 1.25, len * .18, bend * .4 + half * 1.35, 0, 0);
    else p.quadTo(len * .5, bend, 0, 0);
    p.closePath();
    return p;
  }

  static void light(Graphics2D g, float x, float y, float radius, Color c, int a) {
    g.setPaint(new RadialGradientPaint(new Point2D.Float(x, y), radius, new float[]{0, 1},
        new Color[]{alpha(c.getRGB(), a), alpha(c.getRGB(), 0)}));
    g.fillRect(0, 0, W, H);
  }

  static BufferedImage badge(int w, int h, boolean text) {
    Theme t = THEMES[0];
    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = graphics(img);
    g.setPaint(new GradientPaint(0, 0, new Color(0x1B6B3E), w, h, new Color(t.skyBottom)));
    g.fillRect(0, 0, w, h);
    double size = h * (text ? .62 : .84);
    g.translate(text ? w * .06 : w * .20, h * .80);
    g.rotate(-Math.PI / 4);
    leaf(g, new Random(1), size, size * .25, -size * .06, new Color(0x57B868), new Color(t.vein), .8f);
    g.setTransform(new AffineTransform());
    if (text) {
      g.setColor(Color.WHITE);
      g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 34));
      g.drawString("Simple", 158, 84);
      g.drawString("TV Home", 158, 122);
    }
    g.dispose();
    return img;
  }

  static Graphics2D graphics(BufferedImage i) {
    Graphics2D g = i.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    return g;
  }

  static BufferedImage blur(BufferedImage src, int radius) {
    int n = radius * 2 + 1;
    float[] k = new float[n];
    float sum = 0;
    for (int i = 0; i < n; i++) sum += k[i] = (float) Math.exp(-Math.pow(i - radius, 2) / (radius * radius / 2.0));
    for (int i = 0; i < n; i++) k[i] /= sum;
    return new ConvolveOp(new Kernel(1, n, k), ConvolveOp.EDGE_NO_OP, null)
        .filter(new ConvolveOp(new Kernel(n, 1, k), ConvolveOp.EDGE_NO_OP, null).filter(src, null), null);
  }

  static Color mix(Color a, Color b, double t) {
    return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
        (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
  }
  static Color alpha(int rgb, int a) { return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a); }

  static void jpeg(BufferedImage img, File f) throws Exception {
    ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
    ImageWriteParam p = w.getDefaultWriteParam();
    p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
    p.setCompressionQuality(.9f);
    f.delete();
    try (FileImageOutputStream o = new FileImageOutputStream(f)) { w.setOutput(o); w.write(null, new IIOImage(img, null, null), p); }
    w.dispose();
  }
}
