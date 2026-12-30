package local.tvsound;
import java.io.*;
import java.util.*;
/** Runs the TV's own command line tools. */
final class Shell {
  static List<String> lines(String... cmd) { return run(null, cmd); }
  /** The first line that contains the text, or an empty string. */
  static String find(String text, String... cmd) {
    List<String> l = run(text, cmd);
    return l.isEmpty() ? "" : l.get(0);
  }
  private static List<String> run(String filter, String... cmd) {
    List<String> out = new ArrayList<>();
    try {
      java.lang.Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
      try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
        for (String l; (l = r.readLine()) != null; ) {
          if (filter == null) out.add(l);
          else if (l.contains(filter)) { out.add(l); break; }
        }
      }
      p.destroy();
    } catch (IOException e) { android.util.Log.w("SimpleTvHome", cmd[0] + ": " + e); }
    return out;
  }
}
