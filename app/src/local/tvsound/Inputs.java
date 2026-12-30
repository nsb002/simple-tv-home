package local.tvsound;
import android.content.*;
import android.content.pm.*;
import android.media.tv.*;
import android.net.Uri;
import java.util.*;
import java.util.regex.*;
/** Finds the TV's HDMI inputs and opens them. */
final class Inputs {
  static final class Input {
    final int port;
    /** The device's own name or "HDMI 1", and the name set in the TV's input list or "". */
    final String id, device, custom;
    /** Hidden in the TV's input list. The TV then refuses to open it. */
    final boolean hidden;
    Input(int port, String id, String device, String custom, boolean hidden) {
      this.port = port; this.id = id; this.device = device; this.custom = custom; this.hidden = hidden;
    }
    String label() { return custom.isEmpty() ? device : custom; }
  }
  private static final Pattern HARDWARE_ID = Pattern.compile("/HW(\\d+)$"), DIGITS = Pattern.compile("(\\d+)");

  /** The inputs found last time, which is instant. */
  static List<Input> known(Context c) {
    List<Input> out = new ArrayList<>();
    for (String l : new Prefs(c).text("inputs", "").split("\n")) {
      String[] f = l.split("\t");
      if (f.length >= 3) out.add(new Input(Integer.parseInt(f[0]), f[1], f[2], f.length > 3 ? f[3] : "", f.length > 4));
    }
    return out;
  }

  /** Asks the TV again. Slow: not for the main thread. Returns true if something changed. */
  static boolean refresh(Context c) {
    Map<String, Integer> ports = Parse.hardware(Shell.lines("dumpsys", "tv_input"));
    Map<Integer, String> ids = new TreeMap<>(), devices = new HashMap<>(), before = new HashMap<>();
    Set<String> hidden = new HashSet<>();
    Map<String, String> names = new HashMap<>(), customs = new HashMap<>(); // of devices, and of ports
    TvInputManager manager = c.getSystemService(TvInputManager.class);
    if (manager == null) return false;
    for (TvInputInfo i : manager.getTvInputList()) {
      if (i.getType() != TvInputInfo.TYPE_HDMI || !i.isPassthroughInput()) continue;
      String label = clean(i.loadLabel(c)), custom = clean(i.loadCustomLabel(c));
      if (i.getParentId() != null) { names.put(i.getParentId(), custom.isEmpty() ? label : custom); continue; }
      customs.put(i.getId(), custom);
      if (i.isHidden(c)) hidden.add(i.getId());
      Matcher hw = HARDWARE_ID.matcher(i.getId()), digits = DIGITS.matcher(label);
      Integer port = hw.find() ? ports.get(hw.group(1)) : null;
      if (port == null && digits.find()) port = Integer.parseInt(digits.group(1));
      if (port != null) ids.put(port, i.getId());
    }
    if (ids.isEmpty()) return false; // the TV may still be starting
    for (Map.Entry<Integer, String> e : ids.entrySet())
      if (names.containsKey(e.getValue())) devices.put(e.getKey(), names.get(e.getValue()));
    for (Input i : known(c)) before.put(i.port, i.device);
    StringBuilder s = new StringBuilder();
    for (Map.Entry<Integer, String> e : Parse.labels(ids.keySet(), devices, before).entrySet()) {
      String id = ids.get(e.getKey());
      s.append(e.getKey()).append('\t').append(id).append('\t').append(e.getValue()).append('\t').append(customs.get(id))
          .append(hidden.contains(id) ? "\thidden" : "").append('\n');
    }
    Prefs p = new Prefs(c);
    if (s.toString().equals(p.text("inputs", ""))) return false;
    p.set("inputs", s.toString());
    return true;
  }

  private static String clean(CharSequence s) { return s == null ? "" : s.toString().replaceAll("\\s", " ").trim(); }

  /** The HDMI port of a TV input id, or 0. */
  static int portOf(Context c, String id) {
    for (Input i : known(c)) if (i.id.equals(id)) return i.port;
    return Parse.devicePort(id);
  }

  /** True if the TV says that a device on this input is on. */
  static boolean active(Context c, Input i) {
    try { return c.getSystemService(TvInputManager.class).getInputState(i.id) == TvInputManager.INPUT_STATE_CONNECTED; }
    catch (RuntimeException e) { return false; } // the TV is still starting, or has no such input
  }

  static void open(Context c, int port) {
    for (Input i : known(c)) {
      if (i.port != port) continue;
      if (i.hidden) throw new IllegalStateException("hidden in the TV's input list");
      Intent view = view(i.id);
      ComponentName app = tvApp(c);
      if (app != null) view.setComponent(app);
      c.startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      return;
    }
    throw new IllegalStateException("HDMI " + port + " not found");
  }

  /** The TV maker's app that shows inputs. */
  static ComponentName tvApp(Context c) {
    List<Input> l = known(c);
    if (l.isEmpty()) return null;
    for (ResolveInfo r : c.getPackageManager().queryIntentActivities(view(l.get(0).id), 0))
      if ((r.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0)
        return new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
    return null;
  }

  private static Intent view(String id) {
    Uri uri = TvContract.buildChannelUriForPassthroughInput(id);
    return new Intent(Intent.ACTION_VIEW, uri);
  }
}
