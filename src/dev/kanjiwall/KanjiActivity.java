package dev.kanjiwall;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fullscreen page for one kanji. Swipe, the Prev/Next buttons or the page keys move through the list. */
public class KanjiActivity extends Activity {
    private static final String EXTRA_INDEX = "index";

    private KanjiStore store;
    private int index;
    private KanjiView kanjiView;
    private TextView position;
    private TextView meaning;
    private TextView onyomi;
    private TextView kunyomi;
    private Button toggle;
    private GestureDetector swipes;

    static void open(Activity from, Kanji k) {
        Intent i = new Intent(from, KanjiActivity.class);
        i.putExtra(EXTRA_INDEX, KanjiStore.get(from).indexOf(k));
        from.startActivity(i);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = KanjiStore.get(this);
        int start = state != null ? state.getInt(EXTRA_INDEX) : getIntent().getIntExtra(EXTRA_INDEX, 0);
        index = Math.max(0, Math.min(store.all.size() - 1, start));
        setContentView(buildUi());
        hideSystemBars();
        show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXTRA_INDEX, index);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setPadding(dp(16), dp(12), dp(16), dp(16));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Button back = button("‹ Back");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        position = text(16, false);
        position.setGravity(Gravity.CENTER);
        top.addView(position, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        toggle = button("");
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Kanji k = current();
                store.setEnabled(k, !store.isEnabled(k));
                Wall.scheduleApply(KanjiActivity.this, store);
                show();
            }
        });
        top.addView(toggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top);

        kanjiView = new KanjiView(this);
        kanjiView.setPadding(dp(8), dp(16), dp(8), dp(16));
        root.addView(kanjiView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        meaning = text(30, true);
        meaning.setGravity(Gravity.CENTER);
        root.addView(meaning);
        onyomi = text(22, false);
        onyomi.setGravity(Gravity.CENTER);
        onyomi.setPadding(0, dp(10), 0, 0);
        root.addView(onyomi);
        kunyomi = text(22, false);
        kunyomi.setGravity(Gravity.CENTER);
        kunyomi.setPadding(0, dp(4), 0, dp(16));
        root.addView(kunyomi);

        LinearLayout nav = new LinearLayout(this);
        Button prev = button("‹ Prev");
        prev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { step(-1); }
        });
        Button next = button("Next ›");
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { step(1); }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        half.setMarginEnd(dp(8));
        nav.addView(prev, half);
        nav.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(nav);

        swipes = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                kanjiView.replay();
                return true;
            }

            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null || b == null) return false;
                float dx = b.getX() - a.getX();
                float dy = b.getY() - a.getY();
                if (Math.abs(dx) < dp(60) || Math.abs(dx) < Math.abs(dy)) return false;
                step(dx < 0 ? 1 : -1);
                return true;
            }
        });
        kanjiView.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) { return swipes.onTouchEvent(e); }
        });
        return root;
    }

    private Kanji current() {
        return store.all.get(index);
    }

    private void step(int delta) {
        int n = store.all.size();
        index = (index + delta + n) % n;
        show();
    }

    private void show() {
        Kanji k = current();
        kanjiView.setKanji(k.ch);
        position.setText("Lesson " + k.lesson + "  ·  " + (index + 1) + " / " + store.all.size());
        meaning.setText(k.meaning);
        StringBuilder on = new StringBuilder();
        StringBuilder kun = new StringBuilder();
        for (String r : k.reading.split(";")) {
            r = r.trim();
            if (r.isEmpty()) continue;
            StringBuilder target = isKatakana(r) ? on : kun;
            if (target.length() > 0) target.append("、");
            target.append(r);
        }
        onyomi.setText(on.length() > 0 ? "音  " + on : "");
        onyomi.setVisibility(on.length() > 0 ? View.VISIBLE : View.GONE);
        kunyomi.setText(kun.length() > 0 ? "訓  " + kun : "");
        kunyomi.setVisibility(kun.length() > 0 ? View.VISIBLE : View.GONE);
        boolean en = store.isEnabled(k);
        toggle.setText(en ? "✓ On wall" : "Off wall");
        toggle.setTypeface(en ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    private static boolean isKatakana(String s) {
        int cp = s.codePointAt(0);
        return cp >= 0x30A0 && cp <= 0x30FF;
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_PAGE_DOWN:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                step(1);
                return true;
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_VOLUME_UP:
                step(-1);
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        Wall.applyIfChanged(this, store);
    }

    private TextView text(float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(Color.BLACK);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        return b;
    }
}
