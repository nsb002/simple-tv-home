package local.tvsound;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.function.*;
/** The settings, on the left of a live view of the background. */
public class SettingsActivity extends Activity {
  private static final String[] NEEDED = {"READ_LOGS", "DUMP", "PACKAGE_USAGE_STATS", "WRITE_SECURE_SETTINGS"};
  private Prefs prefs;
  private ImageView picture;
  private LinearLayout list;
  private final List<Runnable> values = new ArrayList<>(); // shows every row's value again

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = new Prefs(this);
    TvService.start(this);
    FrameLayout frame = new FrameLayout(this);
    picture = new ImageView(this);
    picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
    frame.addView(picture, -1, -1);
    ScrollView scroll = new ScrollView(this);
    scroll.setBackgroundColor(0xD90A100D);
    scroll.setVerticalScrollBarEnabled(false);
    list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setPadding(Ui.dp(this, 36), Ui.dp(this, 26), Ui.dp(this, 28), Ui.dp(this, 40));
    scroll.addView(list);
    frame.addView(scroll, new FrameLayout.LayoutParams(Ui.dp(this, 540), -1));
    setContentView(frame);
    build();
  }

  private void build() {
    picture.setImageDrawable(Backgrounds.load(this, Backgrounds.chosen(this)));
    list.removeAllViews();
    values.clear();
    list.addView(Ui.text(this, getString(R.string.customize), 28, Ui.TEXT, true));
    List<Inputs.Input> inputs = Inputs.known(this);

    section(R.string.home_screen);
    List<String> pictures = Backgrounds.all(this);
    row(getString(R.string.background), R.string.background_detail,
        () -> Backgrounds.name(this, Backgrounds.chosen(this)), (r, step) -> {
          String next = pictures.get(Math.floorMod(pictures.indexOf(Backgrounds.chosen(this)) + step, pictures.size()));
          prefs.set(Prefs.BACKGROUND, next);
          picture.setImageDrawable(Backgrounds.load(this, next));
        });
    toggle(R.string.clock, 0, Prefs.CLOCK);

    toggle(R.string.labels, R.string.labels_detail, Prefs.LABELS);
    toggle(R.string.show_active, R.string.show_active_detail, Prefs.ACTIVE);

    for (Inputs.Input i : inputs) {
      section("HDMI " + i.port);
      if (i.hidden) button(getString(R.string.input_show), R.string.tv_hides, () -> getString(R.string.off), r -> { });
      else toggle(R.string.input_show, 0, "show_" + i.port);
      row(getString(R.string.position), R.string.position_detail, () -> {
        int at = prefs.position(inputs, i.port);
        return at == 0 ? getString(R.string.hidden) : String.valueOf(at);
      }, (r, step) -> prefs.move(inputs, i.port, step));
      toggle(R.string.tv_name, R.string.tv_name_detail, Prefs.TV_NAME + i.port);
      button(getString(R.string.name), 0, () -> prefs.name(i), r -> rename(i, r));
      // Off unless chosen, unlike the other switches.
      row(getString(R.string.no_cec), R.string.no_cec_detail,
          () -> getString(prefs.marked(Prefs.NO_CEC + i.port) ? R.string.on : R.string.off),
          (r, step) -> prefs.set(Prefs.NO_CEC + i.port, !prefs.marked(Prefs.NO_CEC + i.port)));
    }

    section(R.string.help);
    mainDevice(inputs);
    toggle(R.string.fix_sound, R.string.fix_sound_detail, Prefs.FIX_SOUND);
    toggle(R.string.quiet_off, R.string.quiet_off_detail, Prefs.QUIET_OFF);
    toggle(R.string.follow, R.string.follow_detail, Prefs.FOLLOW);
    toggle(R.string.quick, R.string.quick_detail, Prefs.QUICK);

    section(R.string.about);
    button(getString(R.string.repair_now), 0, () -> "", r -> TvService.repairNow());
    button(getString(R.string.history), R.string.history_detail, () -> "", r -> startActivity(new Intent(this, HistoryActivity.class)));
    button(getString(R.string.status), 0, this::status, r -> { });
    list.getChildAt(2).requestFocus();
  }

  private String status() {
    for (String n : NEEDED)
      if (checkSelfPermission("android.permission." + n) != PackageManager.PERMISSION_GRANTED) return getString(R.string.status_install);
    if (!android.provider.Settings.canDrawOverlays(this)) return getString(R.string.status_install);
    return getString(TvService.running ? R.string.running : R.string.not_running);
  }

  private void section(int title) { section(getString(title)); }
  private void section(String title) {
    TextView t = Ui.text(this, title, 14, 0xFF8FD6A5, false);
    t.setPadding(Ui.dp(this, 14), Ui.dp(this, 20), 0, Ui.dp(this, 6));
    list.addView(t);
  }

  private void toggle(int title, int detail, String key) {
    row(getString(title), detail, () -> getString(prefs.on(key) ? R.string.on : R.string.off), (r, step) -> prefs.set(key, !prefs.on(key)));
  }

  /** Chooses the main device's HDMI port, or lets the app find it. */
  private void mainDevice(List<Inputs.Input> inputs) {
    List<Integer> ports = new ArrayList<>(Collections.singletonList(0));
    for (Inputs.Input i : inputs) ports.add(i.port);
    row(getString(R.string.player), R.string.player_detail, () -> {
      if (prefs.number(Prefs.PLAYER) > 0) return "HDMI " + prefs.number(Prefs.PLAYER);
      int found = prefs.playerPort();
      return found > 0 ? getString(R.string.automatic_port, found) : getString(R.string.automatic);
    }, (r, step) -> {
      int at = Math.max(0, ports.indexOf(prefs.number(Prefs.PLAYER)));
      prefs.set(Prefs.PLAYER, (int) ports.get(Math.floorMod(at + step, ports.size())));
      prefs.forgetPlayer();
    });
  }

  /** A row that only reacts to OK. */
  private void button(String title, int detail, Supplier<String> value, Consumer<Runnable> action) {
    row(title, detail, value, true, (r, step) -> action.accept(r));
  }

  private void row(String title, int detail, Supplier<String> value, BiConsumer<Runnable, Integer> action) {
    row(title, detail, value, false, action);
  }

  /** The action gets the row's refresh and a step: 1 for OK and right, -1 for left. Buttons ignore left and right. */
  private void row(String title, int detail, Supplier<String> value, boolean button, BiConsumer<Runnable, Integer> action) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(this, 14), Ui.dp(this, 9), Ui.dp(this, 14), Ui.dp(this, 9));
    LinearLayout words = new LinearLayout(this);
    words.setOrientation(LinearLayout.VERTICAL);
    TextView name = Ui.text(this, title, 17, Ui.TEXT, false), sub = Ui.text(this, detail == 0 ? "" : getString(detail), 13, Ui.SOFT, false);
    words.addView(name);
    if (detail != 0) words.addView(sub);
    r.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
    TextView v = Ui.text(this, value.get(), 16, Ui.SOFT, false);
    v.setPadding(Ui.dp(this, 12), 0, 0, 0);
    r.addView(v);
    Ui.focusable(r, 1f, 10, name, sub, v);
    // One setting can change what other rows show, such as the names.
    values.add(() -> v.setText(value.get()));
    Runnable refresh = () -> values.forEach(Runnable::run);
    IntConsumer act = step -> { action.accept(refresh, step); refresh.run(); };
    r.setOnClickListener(x -> act.accept(1));
    r.setOnKeyListener((x, key, e) -> {
      if (key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
      if (e.getAction() == KeyEvent.ACTION_DOWN && !button)
        act.accept(key == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
      return true;
    });
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.bottomMargin = Ui.dp(this, 5);
    list.addView(r, p);
  }

  private void rename(Inputs.Input i, Runnable refresh) {
    EditText e = new EditText(this);
    e.setSingleLine(true);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    e.setText(prefs.name(i));
    e.selectAll();
    FrameLayout box = new FrameLayout(this);
    box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
    box.addView(e);
    Runnable save = () -> {
      String s = e.getText().toString().trim();
      prefs.set("name_" + i.port, s.isEmpty() ? null : s); // null goes back to the automatic name
      if (!s.isEmpty()) prefs.set(Prefs.TV_NAME + i.port, false);
      refresh.run();
    };
    AlertDialog d = new AlertDialog.Builder(this).setTitle(getString(R.string.input_name, i.port)).setView(box)
        .setPositiveButton(R.string.save, (x, w) -> save.run()).setNegativeButton(R.string.cancel, null).create();
    // The keyboard can cover the buttons, so its Enter key saves too.
    e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
    e.setOnEditorActionListener((v, action, event) -> {
      if (d.isShowing()) { save.run(); d.dismiss(); }
      return true;
    });
    d.show();
  }
}
