package local.tvsound;
import java.util.*;
import java.util.regex.*;
/** Reads the TV's messages. Uses nothing from Android, so test.sh can check it on a computer. */
final class Parse {
  // [R]:<Active Source> 4F:82:31:00 = direction, name, from, to, operation, parameters
  private static final Pattern CEC = Pattern.compile("\\[([RS])\\]:<[^>]+> ([0-9A-F])([0-9A-F]):([0-9A-F]{2}):?([0-9A-F:]*)"),
      PLUG = Pattern.compile("onHotplug.*?port(?:Id)?\\s*[=:]\\s*(\\d+).*?connected\\s*[=:]\\s*(true|false)", Pattern.CASE_INSENSITIVE),
      HARDWARE = Pattern.compile("\\{id=(\\d+),.*?hdmi_port=(\\d+)"),
      DEVICE_ID = Pattern.compile("/HDMI([0-9A-F])[0-9A-F]+$");

  /** One message on the HDMI-CEC line. */
  static final class Cec {
    static final int IMAGE_VIEW_ON = 0x04, TEXT_VIEW_ON = 0x0D, STANDBY = 0x36, SYSTEM_AUDIO_REQUEST = 0x70,
        ROUTING_CHANGE = 0x80, ACTIVE_SOURCE = 0x82, SET_STREAM_PATH = 0x86, INACTIVE_SOURCE = 0x9D;
    final boolean sent; final char from; final int operation; final String data;
    private Cec(Matcher m) {
      sent = m.group(1).equals("S"); from = m.group(2).charAt(0);
      operation = Integer.parseInt(m.group(4), 16); data = m.group(5);
    }
    /** The HDMI port that an address such as 31:00 belongs to, or 0. */
    int port() { return data.isEmpty() ? 0 : Character.digit(data.charAt(0), 16); }
    boolean tvTakesScreen() { return sent && operation == ACTIVE_SOURCE && data.equals("00:00"); }
    boolean soundFromTv() { return sent && operation == SYSTEM_AUDIO_REQUEST && data.equals("00:00"); }
    boolean soundFromPort(int port) { return sent && operation == SYSTEM_AUDIO_REQUEST && port > 0 && port() == port; }
    /** Not from the TV (0), a receiver (5) or a device without an address (F). */
    boolean fromDevice() { return !sent && from != '0' && from != '5' && from != 'F'; }
    /** The device wants to be on screen. It names its port right after, as the active source. */
    boolean asksForScreen() { return fromDevice() && (operation == IMAGE_VIEW_ON || operation == TEXT_VIEW_ON); }
    /** The port that the TV now shows, or 0 if the message is about something else. */
    int shownPort() {
      if (sent && operation == SET_STREAM_PATH) return port();
      // Routing Change has the old address, then the new one: 30:00:10:00
      return sent && operation == ROUTING_CHANGE && data.length() == 11 ? Character.digit(data.charAt(6), 16) : 0;
    }
  }
  /** An address such as 31:00 is behind a receiver on port 3; 30:00 is the port itself. */
  static boolean behindReceiver(String address) { return address.length() > 1 && address.charAt(1) != '0'; }

  /** Null if the line is not an HDMI-CEC message. */
  static Cec cec(String line) {
    Matcher m = CEC.matcher(line);
    return m.find() ? new Cec(m) : null;
  }

  /** The port if a device was connected, minus the port if it was disconnected, otherwise 0. */
  static int plug(String line) {
    Matcher m = PLUG.matcher(line);
    if (!m.find()) return 0;
    int port = Integer.parseInt(m.group(1));
    return m.group(2).equalsIgnoreCase("true") ? port : -port;
  }

  /** The TV's hardware ids and their HDMI ports. */
  static Map<String, Integer> hardware(List<String> lines) {
    Map<String, Integer> ports = new HashMap<>();
    for (String l : lines) {
      Matcher m = HARDWARE.matcher(l);
      while (m.find()) ports.put(m.group(1), Integer.parseInt(m.group(2)));
    }
    return ports;
  }

  /** The port of a device's input id (HDMI + its address), or 0. */
  static int devicePort(String id) {
    Matcher m = DEVICE_ID.matcher(id);
    return m.find() ? Character.digit(m.group(1).charAt(0), 16) : 0;
  }

  /**
   * The names of the ports. A device that is off is not listed by the TV, so its
   * port keeps the name it had, unless that device is now on another port.
   */
  static Map<Integer, String> labels(Collection<Integer> ports, Map<Integer, String> devices, Map<Integer, String> before) {
    Map<Integer, String> out = new TreeMap<>();
    for (int port : ports) {
      String old = before.get(port);
      if (old != null && devices.containsValue(old)) old = null;
      out.put(port, devices.containsKey(port) ? devices.get(port) : old != null ? old : "HDMI " + port);
    }
    return out;
  }

  /** Moves one of the shown ports a step, around the ends. Hidden ports go last. */
  static List<Integer> move(List<Integer> shown, List<Integer> hidden, int port, int step) {
    List<Integer> out = new ArrayList<>(shown);
    int at = out.indexOf(port);
    if (at >= 0) { out.remove(at); out.add(Math.floorMod(at + step, shown.size()), port); }
    out.addAll(hidden);
    return out;
  }
  /** The ports in the saved order. New ones follow, the main device's first. */
  static List<Integer> order(Collection<Integer> ports, String saved, int main) {
    List<Integer> out = new ArrayList<>(), rest = new ArrayList<>(new TreeSet<>(ports));
    for (String p : saved.split(","))
      if (!p.isEmpty() && rest.remove(Integer.valueOf(p))) out.add(Integer.valueOf(p));
    if (rest.remove(Integer.valueOf(main))) out.add(main);
    out.addAll(rest);
    return out;
  }
}
