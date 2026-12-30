package local.tvsound;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import local.tvsound.Parse.Cec;

/**
 * Follows the TV's own log and reacts to a few messages. "Player" is the main
 * device, the one behind the receiver.
 *  1. Gives the receiver's sound back to the player when the TV takes it.
 *  2. Turns System Audio Control off for the few seconds of a shutdown, because
 *     the TV otherwise wakes the receiver then (heard as a second click).
 *  3. Leaves the home screen for a device that asks for the screen.
 *  4. Opens the TV's quick settings when the remote's settings button is pressed
 *     and the panel it used to open is gone with Google's home screen.
 *  5. When a device without HDMI-CEC, such as many PCs, is switched off, lets the
 *     player know that it is not on screen.
 *     It asks for the screen at the next button press only if it knows.
 */
public class TvService extends Service {
  static volatile boolean running;
  private static volatile TvService current;

  private static final String SLEEP = "Going to sleep due to", ASLEEP = "onStandbyCompleted", WAKE = "Waking up from",
      LEFTOVER = "calling delayed deviceSelect id:0", SETTINGS_BUTTON = "Not launching notification handler activity";
  private static final String[] TAGS = {"SelectRequestBuffer:V", "PowerManagerService:I", "HdmiControlService:V",
      "TclHdmiControlService:D", "HdmiCecController:I", "TvNotificationPanel:E"};
  private static final Object CHECK = new Object();
  private static final long NEVER = -100_000;

  private static final String AUDIO_CONTROL = "hdmi_system_audio_control_enabled",
      AUDIO_OFF = "audio_turned_off", AWAKE = "player_awake", BOOT = "player_awake_boot";

  private Prefs prefs;
  private Handler work;
  private java.lang.Process logcat;
  // Set by the log reader while the work thread may be waiting.
  private volatile boolean tvLeft, playerAsked, sleeping;
  // Used only on the work thread.
  private boolean streamPathSet, playerAwake, lateRepairAllowed, claimed;
  private long claimedAt, askedAt = NEVER;
  private char askedBy;
  private int askedPort, offPort;
  private ComponentName tvApp;

  private final Runnable lateRepair = () -> { if (claimed && lateRepairAllowed) repair("wrong sound source", true); };
  private final Runnable leftoverRepair = () -> repair("leftover command", true);
  private final Runnable audioBackOn = () -> {
    if (audioBackOn()) log("asleep: system audio back on");
  };
  private final Runnable showDevice = () -> {
    if (isHome(front()) && open(askedPort)) log("HDMI " + askedPort + " asked for the screen");
  };
  private final Runnable tellPlayer = this::tellPlayer;

  /** Starts the service unless it is already running. */
  static void start(Context c) {
    if (!running) c.startForegroundService(new Intent(c, TvService.class));
  }
  static void repairNow() {
    TvService s = current;
    if (s != null) s.work.post(() -> { s.cancel(); s.leaveAndReturn("asked in the settings", 100, true); });
  }

  @Override public void onCreate() {
    super.onCreate();
    getSystemService(NotificationManager.class).createNotificationChannel(
        new NotificationChannel("run", "Running", NotificationManager.IMPORTANCE_MIN));
    showRunning();
    prefs = new Prefs(this);
    HandlerThread t = new HandlerThread("work");
    t.start();
    work = new Handler(t.getLooper());
    current = this;
    running = true;
    work.post(this::begin);
    CheckJob.schedule(this);
  }
  private void showRunning() {
    startForeground(1, new Notification.Builder(this, "run").setContentTitle("Simple TV Home")
        .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).build());
  }
  // Android closes the app if a foreground start is not answered every time.
  @Override public int onStartCommand(Intent i, int flags, int id) { showRunning(); return START_STICKY; }
  @Override public IBinder onBind(Intent i) { return null; }
  @Override public void onDestroy() {
    running = false;
    current = null;
    work.getLooper().quit();
    if (logcat != null) logcat.destroy();
    audioBackOn();
    super.onDestroy();
  }

  private void begin() {
    long up = SystemClock.elapsedRealtime() / 1000;
    log("started, TV up for " + up + " s");
    audioBackOn(); // in case the TV lost power during a shutdown
    Inputs.refresh(this);
    // The TV's log only covers a few minutes, so start from what was last known.
    playerAwake = prefs.marked(AWAKE) && prefs.number(BOOT) == bootCount();
    boolean stolen = replay(), restarted = up < 300;
    setAwake(playerAwake);
    lateRepairAllowed = restarted; // a restart counts as a wake-up
    log("main device " + (playerAwake ? "awake" : "asleep") + (stolen ? ", the TV has the sound" : ""));
    Thread r = new Thread(this::follow, "logcat");
    r.setDaemon(true);
    r.start();
    askedPort = prefs.playerPort();
    if (restarted && playerAwake && askedPort > 0 && askedAt > 0 && prefs.on(Prefs.FOLLOW)) work.postDelayed(showDevice, 1000);
    if (restarted && stolen) work.postDelayed(() -> repair("after a TV restart", false), 3000);
  }

  /** Reads what happened before this app started. Returns true if the TV was left with the sound. */
  private boolean replay() {
    boolean stolen = false;
    double wrongAt = 0;
    for (String l : Shell.lines(command("-d", "-v", "epoch"))) {
      Cec m = Parse.cec(l);
      if (m == null) continue;
      if (m.tvTakesScreen()) { stolen = true; wrongAt = 0; }
      else if (m.soundFromTv()) { stolen = true; wrongAt = seconds(l); }
      else if (m.soundFromPort(prefs.playerPort())) stolen = false;
      else if (isPlayerActive(m)) {
        playerAwake = true;
        if (seconds(l) - wrongAt >= 3) stolen = false;
      } else if (isPlayerAsking(m)) askedAt = SystemClock.elapsedRealtime();
      else if (isPlayerLeaving(m)) { playerAwake = false; askedAt = NEVER; }
    }
    return stolen;
  }
  private static double seconds(String l) {
    try { return Double.parseDouble(l.trim().split("\\s+")[0]); } catch (Exception e) { return 0; }
  }

  private static String[] command(String... options) {
    List<String> c = new ArrayList<>(Collections.singletonList("logcat"));
    c.addAll(Arrays.asList(options));
    c.add("-s");
    c.addAll(Arrays.asList(TAGS));
    return c.toArray(new String[0]);
  }

  private void follow() {
    while (running) {
      sleeping = !getSystemService(PowerManager.class).isInteractive();
      try {
        String now = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
        logcat = new ProcessBuilder(command("-v", "brief", "-T", now)).redirectErrorStream(true).start();
        BufferedReader r = new BufferedReader(new InputStreamReader(logcat.getInputStream()));
        for (String l; (l = r.readLine()) != null; ) {
          if (l.startsWith("---")) continue;
          if (l.contains(SETTINGS_BUTTON)) { if (prefs.on(Prefs.QUICK)) openQuickSettings(); continue; }
          // Known at once, so that a repair in progress stops.
          if (l.contains(SLEEP)) sleeping = true;
          else if (l.contains(WAKE)) sleeping = false;
          String line = l;
          Cec m = Parse.cec(l);
          if (m != null && m.tvTakesScreen()) tvLeft = true;
          if (m != null && isPlayerAsking(m)) playerAsked = true;
          work.post(() -> { if (m != null) handle(m); else handle(line); });
        }
      } catch (IOException e) { if (running) log("log reader: " + e.getMessage()); }
      if (running) SystemClock.sleep(2000);
    }
  }

  // ---- What the messages mean ----

  /** The player says that it is on screen. In automatic mode this is also how it is found. */
  private boolean isPlayerActive(Cec m) {
    int port = m.port(), player = prefs.playerPort();
    if (!isActive(m) || (prefs.number(Prefs.PLAYER) == 0 && prefs.marked(Prefs.NO_CEC + port))) return false;
    // The first one stays until it is changed in the settings. Only a device behind
    // a receiver replaces one that is connected straight to the TV.
    boolean better = prefs.number(Prefs.PLAYER) == 0 && Parse.behindReceiver(m.data)
        && !Parse.behindReceiver(prefs.text(Prefs.PATH, ""));
    if (player == 0 || better) prefs.set(Prefs.LEARNED, port);
    else if (player != port) return false;
    if (!m.data.equals(prefs.text(Prefs.PATH, ""))) prefs.set(Prefs.PATH, m.data);
    String from = String.valueOf(m.from);
    if (!from.equals(prefs.text(Prefs.ADDRESS, ""))) prefs.set(Prefs.ADDRESS, from);
    return true;
  }
  private static boolean isActive(Cec m) { return m.fromDevice() && m.operation == Cec.ACTIVE_SOURCE && m.port() > 0; }
  private boolean fromKnownPlayer(Cec m) {
    return m.fromDevice() && prefs.text(Prefs.ADDRESS, "").equals(String.valueOf(m.from));
  }
  private boolean isPlayerAsking(Cec m) {
    return m.asksForScreen() && fromKnownPlayer(m);
  }
  private boolean isPlayerLeaving(Cec m) {
    return (m.operation == Cec.STANDBY || m.operation == Cec.INACTIVE_SOURCE) && fromKnownPlayer(m);
  }

  private void setAwake(boolean awake) {
    playerAwake = awake;
    if (prefs.marked(AWAKE) != awake) prefs.set(AWAKE, awake);
    if (prefs.number(BOOT) != bootCount()) prefs.set(BOOT, bootCount());
  }
  private int bootCount() { return Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0); }

  private void handle(Cec m) {
    if (m.shownPort() > 0) prefs.set(Prefs.LAST, m.shownPort());
    // The TV follows a device that takes the screen by itself, without a message of its own.
    else if (isActive(m) && !HomeActivity.visible) prefs.set(Prefs.LAST, m.port());
    if (m.asksForScreen()) {
      askedAt = SystemClock.elapsedRealtime();
      askedBy = m.from;
    } else if (isActive(m) && m.from == askedBy && askedAt > HomeActivity.visibleSince && SystemClock.elapsedRealtime() - askedAt < 3000 && prefs.on(Prefs.FOLLOW)) {
      // A device that asked before the home screen opened is only answering late.
      // Give the TV a moment to switch by itself first.
      askedPort = m.port();
      work.removeCallbacks(showDevice);
      work.postDelayed(showDevice, 700);
    }
    if (isPlayerActive(m)) {
      setAwake(true);
      // Sooner than 3 s, the receiver has been seen to stay on the TV's sound.
      if (claimed && SystemClock.elapsedRealtime() - claimedAt >= 3000) {
        unclaim();
        log("no repair needed, the main device took over");
      }
    } else if (isPlayerLeaving(m)) {
      setAwake(false);
    } else if (m.sent && m.operation == Cec.SET_STREAM_PATH && m.data.equals(prefs.text(Prefs.PATH, ""))) {
      streamPathSet = true;
    } else if (m.sent && m.operation == Cec.SYSTEM_AUDIO_REQUEST) {
      if (m.soundFromPort(prefs.playerPort())) unclaim();
      else if (m.soundFromTv() && lateRepairAllowed && !claimed) {
        // The TV often corrects this by itself, so wait before repairing.
        claimed = true;
        claimedAt = SystemClock.elapsedRealtime();
        work.postDelayed(lateRepair, 12000);
      }
    }
  }

  private void handle(String l) {
    int plug = Parse.plug(l), port = Math.abs(plug);
    if (l.contains(SLEEP)) {
      cancel();
      work.removeCallbacks(audioBackOn);
      if (prefs.on(Prefs.QUIET_OFF) && audioOff()) log("sleep: system audio off");
    } else if (l.contains(ASLEEP)) {
      // Let the TV send its own "off" to the receiver first.
      work.removeCallbacks(audioBackOn);
      work.postDelayed(audioBackOn, 1000);
    } else if (l.contains(WAKE)) {
      work.removeCallbacks(audioBackOn);
      cancel();
      lateRepairAllowed = true;
      audioBackOn();
      log("wake");
    } else if (l.contains(LEFTOVER)) {
      // A "switch to the TV" from the last shutdown, run late. The TV may still be
      // moving from its home screen to the input.
      work.postDelayed(leftoverRepair, 1000);
    } else if (port > 0 && prefs.marked(Prefs.NO_CEC + port) && port != prefs.playerPort()) {
      // The connection also drops for a moment when a PC changes its picture format.
      if (plug < 0) {
        offPort = port;
        work.removeCallbacks(tellPlayer);
        work.postDelayed(tellPlayer, 4000);
      } else if (port == offPort) work.removeCallbacks(tellPlayer);
    }
  }

  private void unclaim() { claimed = false; work.removeCallbacks(lateRepair); }
  private void cancel() {
    unclaim();
    lateRepairAllowed = false;
    work.removeCallbacks(leftoverRepair);
    work.removeCallbacks(showDevice);
    work.removeCallbacks(tellPlayer);
    work.removeCallbacksAndMessages(CHECK);
  }

  // ---- What the app does ----

  /**
   * The home screen may only be passing by on the way to an input, so it is looked at
   * twice. If it stays, someone wants it, and opening the input later repairs the sound.
   */
  private void repair(String cause, boolean leaveHomeAlone) {
    unclaim();
    lateRepairAllowed = false;
    work.removeCallbacks(leftoverRepair);
    work.removeCallbacksAndMessages(CHECK);
    if (!prefs.on(Prefs.FIX_SOUND)) return;
    if (leaveHomeAlone && isHome(front()))
      work.postAtTime(() -> repairUnless(cause, true), CHECK, SystemClock.uptimeMillis() + 3000);
    else repairUnless(cause, leaveHomeAlone);
  }
  private void repairUnless(String cause, boolean leaveHomeAlone) {
    String why = whyNot();
    if (why == null && leaveHomeAlone && isHome(front())) why = "home screen in use";
    if (why != null) log("skipped (" + why + ", " + cause + ")");
    else leaveAndReturn(cause, 100, true);
  }

  /** Leaving the player's input and coming back makes the TV ask the player to take over. */
  private void leaveAndReturn(String cause, long pause, boolean retry) {
    streamPathSet = false;
    try {
      if (!isHome(front())) goHome();
      if (!pause(pause)) { log("repair stopped, the TV is turning off"); return; }
      if (!openPlayer()) { log("repair stopped, no main device to open"); return; }
    } catch (RuntimeException e) { log("repair failed: " + e); return; }
    work.removeCallbacksAndMessages(CHECK);
    work.postAtTime(() -> {
      if (streamPathSet) log("repaired (" + cause + ")");
      else if (retry && whyNot() == null && !isHome(front())) { log("no effect, trying again"); leaveAndReturn(cause, 1500, false); }
      else log("repair had no effect (" + cause + ")");
    }, CHECK, SystemClock.uptimeMillis() + 6000);
  }

  private void tellPlayer() {
    if (!playerAwake) { log("HDMI " + offPort + " off, main device asleep"); return; }
    if (!isTv(front()) || inputPort() != offPort) return;
    // Opening the home screen makes the TV announce itself as the source.
    playerAsked = false;
    goHome();
    if (sleeping || !isHome(front())) return;
    if (playerAsked) { if (openPlayer()) log("HDMI " + offPort + " off, the main device asked for the screen"); }
    else if (open(offPort)) log("HDMI " + offPort + " off, main device told");
  }

  private boolean openPlayer() {
    int port = prefs.playerPort();
    return port > 0 && open(port);
  }
  /** Returns false if the TV does not have the input, for example while it is still starting. */
  private boolean open(int port) {
    try { Inputs.open(this, port); return true; }
    catch (RuntimeException e) { log("could not open HDMI " + port + ": " + e.getMessage()); return false; }
  }

  /** Opens the home screen and waits until the TV has let go of the HDMI input. */
  private void goHome() {
    tvLeft = false;
    startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    // About 2 s after the home screen opens, the TV names itself as the source.
    // Returning to an input before that may have no effect.
    long limit = SystemClock.elapsedRealtime() + 5000;
    while (!tvLeft && !sleeping && SystemClock.elapsedRealtime() < limit) SystemClock.sleep(50);
  }
  /** Returns false if the TV is turning off. */
  private boolean pause(long ms) {
    long end = SystemClock.elapsedRealtime() + ms;
    while (!sleeping && SystemClock.elapsedRealtime() < end) SystemClock.sleep(50);
    return !sleeping;
  }

  private void openQuickSettings() {
    Intent tcl = new Intent("com.tcl.settings.action.QUICKSETTINGS").setPackage("com.tcl.settings");
    Intent i = tcl.resolveActivity(getPackageManager()) != null ? tcl : new Intent(Settings.ACTION_SETTINGS);
    try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (RuntimeException e) { log("quick settings: " + e); }
  }

  /** Turns System Audio Control off, unless the owner of the TV already did. */
  private boolean audioOff() {
    if (Settings.Global.getInt(getContentResolver(), AUDIO_CONTROL, 1) == 0) return false;
    prefs.setNow(AUDIO_OFF, true);
    return writeAudio(0);
  }
  /** Turns it on again, only if this app turned it off. */
  private boolean audioBackOn() {
    if (!prefs.marked(AUDIO_OFF) || !writeAudio(1)) return false;
    prefs.setNow(AUDIO_OFF, false);
    return true;
  }
  private boolean writeAudio(int on) {
    try { return Settings.Global.putInt(getContentResolver(), AUDIO_CONTROL, on); }
    catch (SecurityException e) { log("may not change System Audio Control"); return false; }
  }

  // ---- What is on screen ----

  /** Null if the player is being used, otherwise the reason to leave things alone. */
  private String whyNot() {
    if (!playerAwake) return "main device asleep";
    String front = front();
    if (isHome(front)) return null;
    if (!isTv(front)) return front.isEmpty() ? "cannot read the screen" : "another app open";
    int port = inputPort();
    return port == prefs.playerPort() ? null : port == 0 ? "cannot read the input" : "another input";
  }
  private String front() { return Shell.find("mResumedActivity", "dumpsys", "activity", "activities"); }
  private boolean isHome(String front) {
    return front.contains(getPackageName() + "/.HomeActivity") || front.contains("launcherx") || front.contains("tvlauncher");
  }
  private boolean isTv(String front) {
    if (tvApp == null) tvApp = Inputs.tvApp(this);
    return tvApp != null && front.contains(" " + tvApp.getPackageName() + "/");
  }
  private int inputPort() {
    String l = Shell.find("inputId: ", "dumpsys", "tv_input");
    int i = l.indexOf("inputId: ");
    return i < 0 ? 0 : Inputs.portOf(this, l.substring(i + 9).trim());
  }

  private void log(String s) { History.add(this, s); }
}
