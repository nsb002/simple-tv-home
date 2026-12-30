package local.tvsound;
import android.app.Activity;
import android.widget.*;
/** What the app did lately. */
public class HistoryActivity extends Activity {
  @Override protected void onResume() {
    super.onResume();
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(0xFF0B0F0D);
    page.setPadding(Ui.dp(this, 48), Ui.dp(this, 28), Ui.dp(this, 48), 0);
    page.addView(Ui.text(this, getString(R.string.history), 26, Ui.TEXT, true));
    TextView t = Ui.text(this, History.tail(this, 18), 14, Ui.SOFT, false);
    t.setPadding(0, Ui.dp(this, 12), 0, 0);
    t.setLineSpacing(0, 1.15f);
    page.addView(t);
    setContentView(page);
  }
}
