package local.tvsound;
import java.util.*;
/** Run with ./test.sh. The messages are invented, in the format that the TV uses. */
public class ParseTest {
  private static int checks;
  static void same(Object expected, Object actual) {
    checks++;
    if (!Objects.equals(expected, actual)) throw new AssertionError("expected " + expected + " but got " + actual);
  }
  public static void main(String[] a) {
    Parse.Cec m = Parse.cec("I/HdmiCecController( 100): [R]:<Active Source> 4F:82:21:00");
    same(2, m.port()); same("21:00", m.data); same('4', m.from); same(true, m.fromDevice()); same(false, m.tvTakesScreen());
    m = Parse.cec("[S]:<Active Source> 0F:82:00:00");
    same(true, m.tvTakesScreen()); same(false, m.fromDevice()); same(0, m.port());
    m = Parse.cec("[S]:<System Audio Mode Request> 05:70:00:00");
    same(true, m.soundFromTv()); same(false, m.soundFromPort(0)); same(false, m.tvTakesScreen());
    m = Parse.cec("[S]:<System Audio Mode Request> 05:70:21:00");
    same(true, m.soundFromPort(2)); same(false, m.soundFromPort(3)); same(false, m.soundFromTv());
    m = Parse.cec("[S]:<System Audio Mode Request> 05:70"); // sound mode off, without an address
    same("", m.data); same(false, m.soundFromTv()); same(false, m.soundFromPort(0));
    m = Parse.cec("[R]:<Image View On> 40:04");
    same(Parse.Cec.IMAGE_VIEW_ON, m.operation); same(true, m.fromDevice());
    same(false, Parse.cec("[R]:<Active Source> 5F:82:20:00").fromDevice()); // a receiver
    same(true, m.asksForScreen()); same(false, Parse.cec("[R]:<Image View On> 50:04").asksForScreen());
    same(2, Parse.cec("[S]:<Set Stream Path> 0F:86:21:00").shownPort());
    same(1, Parse.cec("[S]:<Routing Change> 0F:80:30:00:10:00").shownPort());
    same(0, Parse.cec("[R]:<Routing Change> 5F:80:30:00:31:00").shownPort()); // the receiver's own inputs
    same(0, Parse.cec("[S]:<Active Source> 0F:82:00:00").shownPort());
    same(true, Parse.behindReceiver("21:00")); same(false, Parse.behindReceiver("20:00")); same(false, Parse.behindReceiver(""));
    // A command that is only about to be sent, and a line cut short.
    same(null, Parse.cec("sendCecCommand:<System Audio Mode Request> 05:70:00:00"));
    same(null, Parse.cec("[R]:<Active Source>"));

    same(1, Parse.plug("onHotplug portId=1 connected=true"));
    same(-1, Parse.plug("onHotplug portId=1 connected=false"));
    same(-4, Parse.plug("onHotplug: port: 4, connected: false"));
    same(0, Parse.plug("something else port=1"));

    Map<String, Integer> hw = Parse.hardware(Arrays.asList(
        "TvInputHardwareInfo {id=11, type=2, audio_type=0, cable_connection_status=0}",
        "TvInputHardwareInfo {id=12, type=9, audio_addr=1, hdmi_port=1, cable_connection_status=0}",
        "x TvInputHardwareInfo {id=13, type=9, hdmi_port=3, cable=0} y"));
    same(null, hw.get("11")); same(1, hw.get("12")); same(3, hw.get("13"));
    same(3, Parse.devicePort("tv/.Service/HDMI310004")); same(0, Parse.devicePort("tv/.Service/HW13"));

    List<Integer> ports = Arrays.asList(1, 2, 3);
    Map<Integer, String> before = Map.of(1, "HDMI 1", 2, "HDMI 2", 3, "Box");
    same(Map.of(1, "HDMI 1", 2, "HDMI 2", 3, "Box"), Parse.labels(ports, Map.of(), before)); // the box is off
    same(Map.of(1, "HDMI 1", 2, "Box", 3, "HDMI 3"), Parse.labels(ports, Map.of(2, "Box"), before)); // it moved
    same(Map.of(1, "HDMI 1", 2, "HDMI 2", 3, "New"), Parse.labels(ports, Map.of(3, "New"), before)); // replaced
    same(Map.of(1, "HDMI 1", 2, "HDMI 2", 3, "HDMI 3"), Parse.labels(ports, Map.of(), Map.of())); // first start

    same(Arrays.asList(3, 1, 2), Parse.order(ports, "", 3)); // nothing saved: the main device first
    same(Arrays.asList(1, 2, 3), Parse.order(ports, "", 0));
    same(Arrays.asList(2, 3, 1), Parse.order(ports, "2,3,1,", 3));
    same(Arrays.asList(2, 3, 1), Parse.order(ports, "9,2,", 3)); // one is gone, others are new
    same(Arrays.asList(1, 3, 2), Parse.move(Arrays.asList(3, 1), Arrays.asList(2), 3, 1));
    same(Arrays.asList(1, 3, 2), Parse.move(Arrays.asList(3, 1), Arrays.asList(2), 3, -1)); // around the end
    same(Arrays.asList(3, 1, 2), Parse.move(Arrays.asList(3, 1), Arrays.asList(2), 2, 1)); // hidden: stays
    System.out.println(checks + " checks passed");
  }
}
