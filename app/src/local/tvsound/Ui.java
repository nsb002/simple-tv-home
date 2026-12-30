package local.tvsound;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
/** Shared looks. */
final class Ui {
  static final int TEXT = 0xFFF2F5F3, SOFT = 0xB8F2F5F3, DARK = 0xFF10201A, DARK_SOFT = 0xFF4B5B54;

  static int dp(Context c, float n) { return Math.round(n * c.getResources().getDisplayMetrics().density); }

  static TextView text(Context c, String s, float size, int color, boolean light) {
    TextView v = new TextView(c);
    v.setText(s); v.setTextSize(size); v.setTextColor(color);
    if (light) v.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
    return v;
  }

  static GradientDrawable box(Context c, boolean focused, float radius) {
    GradientDrawable g = new GradientDrawable();
    g.setCornerRadius(dp(c, radius));
    g.setColor(focused ? 0xF5FFFFFF : 0x8A0D1512);
    if (!focused) g.setStroke(Math.max(1, dp(c, .75f)), 0x2EFFFFFF);
    return g;
  }

  /** A green dot for the top right corner of a tile. */
  static Drawable dot(Context c) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.OVAL);
    g.setColor(0xFF3DBB5E);
    g.setSize(dp(c, 9), dp(c, 9));
    return new InsetDrawable(g, dp(c, 13));
  }

  /** White with dark text when focused, dark glass otherwise. */
  static void focusable(View v, float scale, float radius, TextView main, TextView... soft) {
    v.setFocusable(true); v.setClickable(true);
    v.setDefaultFocusHighlightEnabled(false);
    View.OnFocusChangeListener look = (x, on) -> {
      x.setBackground(box(x.getContext(), on, radius));
      main.setTextColor(on ? DARK : TEXT);
      for (TextView s : soft) s.setTextColor(on ? DARK_SOFT : SOFT);
      x.animate().scaleX(on ? scale : 1).scaleY(on ? scale : 1).setDuration(130);
      x.setElevation(on ? dp(x.getContext(), 10) : 0);
    };
    look.onFocusChange(v, false);
    v.setOnFocusChangeListener(look);
  }
}
