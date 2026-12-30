package local.tvsound;
import android.content.Context;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
/** A small text log: Android/data/local.tvsound/files/history.txt on the TV. */
final class History {
  private static File file(Context c) { return new File(c.getExternalFilesDir(null), "history.txt"); }
  static synchronized void add(Context c, String s) {
    Log.i("SimpleTvHome", s);
    try {
      File f = file(c);
      if (f.length() > 100_000) f.renameTo(new File(f.getPath() + ".old"));
      try (FileWriter w = new FileWriter(f, true)) { w.write(new Date() + " " + s + "\n"); }
    } catch (Exception e) { Log.w("SimpleTvHome", "history: " + e); }
  }
  static synchronized String tail(Context c, int n) {
    try {
      List<String> l = Files.readAllLines(file(c).toPath(), StandardCharsets.UTF_8);
      return String.join("\n", l.subList(Math.max(0, l.size() - n), l.size()));
    } catch (Exception e) { return c.getString(R.string.no_history); }
  }
}
