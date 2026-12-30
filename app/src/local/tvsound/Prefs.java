package local.tvsound;
import android.content.*;
import java.util.*;
/** Everything that can be changed in the settings, and what the app has learned about the TV. */
final class Prefs {
  static final String FIX_SOUND = "fix_sound", QUIET_OFF = "quiet_off", FOLLOW = "follow_player",
      QUICK = "quick_settings", CLOCK = "clock", LABELS = "port_labels", ACTIVE = "show_active",
      NO_CEC = "no_cec_", LAST = "last_port", ORDER = "order", TV_NAME = "tv_name_", BACKGROUND = "background",
      LEARNED = "learned_port", PATH = "player_path", ADDRESS = "player_address", PLAYER = "player_port";
  private final SharedPreferences p;
  Prefs(Context c) { p = c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

  boolean on(String key) { return p.getBoolean(key, true); }
  void set(String key, boolean v) { p.edit().putBoolean(key, v).apply(); }
  int number(String key) { return p.getInt(key, 0); }
  void set(String key, int v) { p.edit().putInt(key, v).apply(); }
  String text(String key, String none) { return p.getString(key, none); }
  void set(String key, String v) { p.edit().putString(key, v).apply(); }

  /** The HDMI port of the main device: the chosen one, or the first one that showed itself. */
  int playerPort() {
    int chosen = number(PLAYER);
    return chosen > 0 ? chosen : number(LEARNED);
  }
  /** Look for the main device again, after its port was changed in the settings. */
  void forgetPlayer() { p.edit().remove(LEARNED).remove(PATH).remove(ADDRESS).apply(); }
  /** Written at once, because the TV may lose its power right after. */
  void setNow(String key, boolean v) { p.edit().putBoolean(key, v).commit(); }
  boolean marked(String key) { return p.getBoolean(key, false); }
  String name(Inputs.Input i) {
    return on(TV_NAME + i.port) ? i.label() : text("name_" + i.port, i.label());
  }
  /** The inputs in the order of the home screen, hidden ones included. */
  List<Inputs.Input> ordered(List<Inputs.Input> inputs) {
    Map<Integer, Inputs.Input> byPort = new HashMap<>();
    for (Inputs.Input i : inputs) byPort.put(i.port, i);
    List<Inputs.Input> out = new ArrayList<>();
    for (int port : Parse.order(byPort.keySet(), text(ORDER, ""), playerPort())) out.add(byPort.get(port));
    return out;
  }
  private List<Integer> ports(List<Inputs.Input> inputs, boolean shown) {
    List<Integer> out = new ArrayList<>();
    for (Inputs.Input i : ordered(inputs)) if (shown(i) == shown) out.add(i.port);
    return out;
  }
  /** Where an input is on the home screen, from 1, or 0 if it is hidden. */
  int position(List<Inputs.Input> inputs, int port) { return ports(inputs, true).indexOf(port) + 1; }
  void move(List<Inputs.Input> inputs, int port, int step) {
    StringBuilder order = new StringBuilder();
    for (int p : Parse.move(ports(inputs, true), ports(inputs, false), port, step)) order.append(p).append(',');
    set(ORDER, order.toString());
  }
  boolean shown(Inputs.Input i) { return !i.hidden && on("show_" + i.port); }
}
