package local.tvsound;
import android.app.Activity;
import android.content.*;
import android.media.tv.TvInputManager;
import android.os.*;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.*;
import java.util.*;
/** The TV's home screen: the inputs, the settings and nothing else. */
public class HomeActivity extends Activity {
  /** Whether the home screen is in front, and since when. */
  static volatile boolean visible;
  static volatile long visibleSince;

  private ImageView picture;
  private String shownPicture, shownContent;
  private final Map<Integer, View> tiles = new HashMap<>();
  private View first;
  private boolean arriving = true; // from an input or the start, not from the settings

  private final TvInputManager.TvInputCallback changes = new TvInputManager.TvInputCallback() {
    @Override public void onInputStateChanged(String id, int state) { markActive(); }
  };

  @Override protected void onStart() {
    super.onStart();
    TvInputManager m = getSystemService(TvInputManager.class);
    if (m != null) m.registerCallback(changes, new Handler(Looper.getMainLooper()));
  }
  @Override protected void onStop() {
    super.onStop();
    TvInputManager m = getSystemService(TvInputManager.class);
    if (m != null) m.unregisterCallback(changes);
  }

  /** Puts a dot on the inputs whose device is on. */
  private void markActive() {
    boolean wanted = new Prefs(this).on(Prefs.ACTIVE);
    for (Inputs.Input i : Inputs.known(this)) {
      View t = tiles.get(i.port);
      if (t == null) continue;
      boolean active = wanted && Inputs.active(this, i);
      t.setForeground(active ? Ui.dot(this) : null);
      t.setForegroundGravity(Gravity.TOP | Gravity.END);
      t.setStateDescription(active ? getString(R.string.active) : null);
    }
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    TvService.start(this);
    FrameLayout frame = new FrameLayout(this);
    picture = new ImageView(this);
    picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
    frame.addView(picture, -1, -1);
    frame.addView(new View(this), -1, -1); // replaced by build()
    setContentView(frame);
  }

  @Override protected void onResume() {
    super.onResume();
    visibleSince = SystemClock.elapsedRealtime();
    visible = true;
    build();
    markActive();
    if (arriving) selectLast();
    arriving = false;
    new Thread(() -> { if (Inputs.refresh(this)) runOnUiThread(this::build); }).start();
  }

  @Override protected void onPause() {
    super.onPause();
    visible = false;
  }

  /** Selects the input that was on screen before, so OK goes back to it. */
  private void selectLast() {
    View last = tiles.get(new Prefs(this).number(Prefs.LAST));
    if (last != null) last.requestFocus();
    else if (first != null) first.requestFocus();
  }

  /** The Home button. onResume follows. */
  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    arriving = true;
  }

  private void build() {
    Prefs prefs = new Prefs(this);
    String background = Backgrounds.chosen(this);
    if (!background.equals(shownPicture)) {
      picture.setImageDrawable(Backgrounds.load(this, background));
      shownPicture = background;
    }
    List<Inputs.Input> inputs = new ArrayList<>();
    StringBuilder content = new StringBuilder().append(prefs.on(Prefs.CLOCK)).append(prefs.on(Prefs.LABELS));
    for (Inputs.Input i : prefs.ordered(Inputs.known(this)))
      if (prefs.shown(i)) { inputs.add(i); content.append('\n').append(i.port).append(prefs.name(i)); }
    if (content.toString().equals(shownContent)) return; // keeps the focus where it was
    shownContent = content.toString();

    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setGravity(Gravity.CENTER);
    page.setClipChildren(false);
    if (prefs.on(Prefs.CLOCK)) {
      clock(page, DateFormat.getBestDateTimePattern(Locale.getDefault(), DateFormat.is24HourFormat(this) ? "Hm" : "hm"), 64, Ui.TEXT);
      clock(page, DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd"), 17, Ui.SOFT);
    }
    LinearLayout row = row(page, 34);
    first = null;
    tiles.clear();
    int width = inputs.size() > 3 ? 186 : 220;
    for (Inputs.Input i : inputs) {
      String name = prefs.name(i), port = "HDMI " + i.port;
      View t = tile(row, name, name.equals(port) || !prefs.on(Prefs.LABELS) ? null : port, width, 124,
          () -> { Inputs.open(this, i.port); arriving = true; });
      tiles.put(i.port, t);
      if (first == null) first = t;
    }
    LinearLayout more = row(page, 22);
    tile(more, getString(R.string.tv_settings), null, 186, 50, () -> startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)));
    View own = tile(more, getString(R.string.customize), null, 186, 50, () -> startActivity(new Intent(this, SettingsActivity.class)));
    FrameLayout frame = (FrameLayout) picture.getParent();
    frame.removeViewAt(1);
    frame.addView(page, -1, -1);
    if (first == null) first = own;
    markActive();
    selectLast();
  }

  private void clock(LinearLayout page, String format, int size, int color) {
    TextClock t = new TextClock(this);
    t.setFormat12Hour(format); t.setFormat24Hour(format);
    t.setTextSize(size); t.setTextColor(color);
    t.setIncludeFontPadding(false);
    t.setTypeface(android.graphics.Typeface.create("sans-serif-light", 0));
    t.setShadowLayer(Ui.dp(this, 8), 0, Ui.dp(this, 1), 0x99000000);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
    p.topMargin = Ui.dp(this, size > 40 ? 0 : 6);
    page.addView(t, p);
  }

  private LinearLayout row(LinearLayout page, int top) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER);
    r.setClipChildren(false);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.topMargin = Ui.dp(this, top);
    page.addView(r, p);
    return r;
  }

  private View tile(LinearLayout row, String title, String detail, int w, int h, Runnable action) {
    LinearLayout t = new LinearLayout(this);
    t.setOrientation(LinearLayout.VERTICAL);
    t.setGravity(Gravity.CENTER);
    t.setContentDescription(detail == null ? title : title + ", " + detail);
    TextView name = Ui.text(this, title, h > 100 ? 24 : 16, Ui.TEXT, false);
    name.setSingleLine(true);
    name.setEllipsize(android.text.TextUtils.TruncateAt.END);
    int pad = Ui.dp(this, 12);
    name.setPadding(pad, 0, pad, 0);
    name.setGravity(Gravity.CENTER);
    t.addView(name);
    TextView sub = Ui.text(this, detail == null ? "" : detail, 14, Ui.SOFT, false);
    sub.setGravity(Gravity.CENTER);
    if (detail != null) t.addView(sub);
    Ui.focusable(t, 1.06f, 14, name, sub);
    t.setOnClickListener(v -> {
      try { action.run(); }
      catch (RuntimeException e) { Toast.makeText(this, getString(R.string.could_not_open, title), Toast.LENGTH_LONG).show(); }
    });
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, w), Ui.dp(this, h));
    p.setMargins(Ui.dp(this, 11), 0, Ui.dp(this, 11), 0);
    row.addView(t, p);
    return t;
  }

  /** Goes back to the input that was on screen before. */
  @Override public void onBackPressed() {
    int last = new Prefs(this).number(Prefs.LAST);
    if (last == 0) return;
    try { Inputs.open(this, last); arriving = true; }
    catch (RuntimeException e) { History.add(this, "back: " + e.getMessage()); }
  }
}
