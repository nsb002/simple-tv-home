package local.tvsound;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import java.io.File;
import java.util.*;
/** The built-in backgrounds, and pictures copied to files/backgrounds with tv.sh. */
final class Backgrounds {
  static final String FIRST = "leaves";
  private static final String[] BUILT_IN = {FIRST, "autumn", "dusk", "plain"};
  private static final int[] NAMES = {R.string.bg_leaves, R.string.bg_autumn, R.string.bg_dusk, R.string.bg_plain},
      PICTURES = {R.drawable.bg_leaves, R.drawable.bg_autumn, R.drawable.bg_dusk};

  /** What is saved in the settings: a built-in id or a file name. */
  static List<String> all(Context c) {
    List<String> out = new ArrayList<>(Arrays.asList(BUILT_IN));
    File folder = folder(c);
    File[] own = folder == null ? null
        : folder.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).matches(".*\\.(jpe?g|png|webp)"));
    if (own != null) { Arrays.sort(own); for (File f : own) out.add(f.getName()); }
    return out;
  }
  static String name(Context c, String id) {
    int i = Arrays.asList(BUILT_IN).indexOf(id);
    return i < 0 ? id : c.getString(NAMES[i]);
  }
  /** The chosen background, or the first one if its picture is gone. */
  static String chosen(Context c) {
    String id = new Prefs(c).text(Prefs.BACKGROUND, FIRST);
    return all(c).contains(id) ? id : FIRST;
  }
  private static File folder(Context c) { return c.getExternalFilesDir("backgrounds"); }

  static Drawable load(Context c, String name) {
    for (int i = 0; i < PICTURES.length; i++) if (BUILT_IN[i].equals(name)) return c.getDrawable(PICTURES[i]);
    File f = new File(folder(c), new File(name).getName());
    if (f.isFile()) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(f.getPath(), o);
      o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, Math.min(o.outWidth / 1920, o.outHeight / 1080))));
      o.inJustDecodeBounds = false;
      Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
      if (b != null) {
        BitmapDrawable d = new BitmapDrawable(c.getResources(), b);
        d.setColorFilter(0xFF9A9A9A, PorterDuff.Mode.MULTIPLY); // keeps the text readable
        return d;
      }
    }
    return new ColorDrawable(0xFF101317); // a dark gradient would show bands
  }
}
