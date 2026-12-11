package dev.kanjiwall;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    /** BOOX standby images live in /sdcard/Pictures; writing there means the launcher uses our file in place. */
    static final String WALL_FILE = "kanji_wall.png";
    private static final int REQ_STORAGE = 1;

    private KanjiStore store;
    private TextView countView;
    private final List<View> grids = new ArrayList<>();
    private final List<TextView> lessonCounts = new ArrayList<>();
    private final List<List<Kanji>> lessonLists = new ArrayList<>();
    private boolean dirty;
    private boolean applyAfterPermission;
    private final Handler main = new Handler(Looper.getMainLooper());
    /** Re-render shortly after each change so the image is current before the power button is pressed. */
    private final Runnable autoApply = new Runnable() {
        @Override public void run() {
            if (dirty) applyWall(false);
        }
    };

    private void markDirty() {
        dirty = true;
        main.removeCallbacks(autoApply);
        main.postDelayed(autoApply, 1500);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new KanjiStore(this);
        setContentView(buildUi());
        refreshCounts();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(16), dp(12), dp(16), dp(8));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Kanji Wall", 24, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        countView = text("", 18, false);
        titleRow.addView(countView);
        bar.addView(titleRow);

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(0, dp(8), 0, 0);
        actions.addView(button("All", new View.OnClickListener() {
            @Override public void onClick(View v) { setAll(true); }
        }));
        actions.addView(button("None", new View.OnClickListener() {
            @Override public void onClick(View v) { setAll(false); }
        }));
        actions.addView(button("Preview", new View.OnClickListener() {
            @Override public void onClick(View v) { preview(); }
        }));
        Button apply = button("Set standby", new View.OnClickListener() {
            @Override public void onClick(View v) { applyWall(true); }
        });
        apply.setTypeface(Typeface.DEFAULT_BOLD);
        actions.addView(apply);
        bar.addView(actions);

        CheckBox onlyEnabled = new CheckBox(this);
        onlyEnabled.setText("Standby shows only enabled kanji (bigger)");
        onlyEnabled.setTextColor(Color.BLACK);
        onlyEnabled.setTextSize(15);
        onlyEnabled.setChecked(store.wallOnlyEnabled());
        onlyEnabled.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean checked) {
                store.setWallOnlyEnabled(checked);
                markDirty();
            }
        });
        bar.addView(onlyEnabled);

        TextView hint = text("Tap a kanji to enable or disable it. Long-press for reading and meaning. "
                + "Tap a lesson title to toggle the whole lesson.", 13, false);
        hint.setTextColor(Color.DKGRAY);
        bar.addView(hint);
        root.addView(bar);

        View rule = new View(this);
        rule.setBackgroundColor(Color.BLACK);
        root.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1.5f)));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), dp(4), dp(12), dp(24));

        LessonGridView.Listener listener = new LessonGridView.Listener() {
            @Override public void onToggled() {
                markDirty();
                refreshCounts();
            }

            @Override public void onDetails(Kanji k) {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(k.ch + "   (lesson " + k.lesson + ")")
                        .setMessage(k.meaning + "\n\n" + k.reading)
                        .setPositiveButton("OK", null)
                        .show();
            }
        };

        for (Map.Entry<Integer, List<Kanji>> e : store.byLesson.entrySet()) {
            final List<Kanji> lesson = e.getValue();
            LinearLayout header = new LinearLayout(this);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(4), dp(16), dp(4), dp(4));
            header.addView(text("Lesson " + e.getKey(), 19, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView lc = text("", 15, false);
            header.addView(lc);
            final int index = lessonLists.size();
            header.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean allOn = store.enabledCount(lesson) == lesson.size();
                    store.setEnabled(lesson, !allOn);
                    grids.get(index).invalidate();
                    markDirty();
                    refreshCounts();
                }
            });
            list.addView(header);
            LessonGridView grid = new LessonGridView(this, store, lesson, listener);
            list.addView(grid);
            grids.add(grid);
            lessonCounts.add(lc);
            lessonLists.add(lesson);
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return root;
    }

    private TextView text(String s, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.BLACK);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMarginEnd(dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    private void setAll(boolean on) {
        store.setEnabled(store.all, on);
        for (View g : grids) g.invalidate();
        markDirty();
        refreshCounts();
    }

    private void refreshCounts() {
        countView.setText(store.enabledCount() + " / " + store.all.size() + " on");
        for (int i = 0; i < lessonLists.size(); i++) {
            List<Kanji> l = lessonLists.get(i);
            lessonCounts.get(i).setText(store.enabledCount(l) + " / " + l.size());
        }
    }

    private Bitmap renderWall() {
        DisplayMetrics m = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(m);
        int w = Math.min(m.widthPixels, m.heightPixels);
        int h = Math.max(m.widthPixels, m.heightPixels);
        return WallRenderer.render(store, w, h);
    }

    private void preview() {
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(renderWall());
        iv.setAdjustViewBounds(true);
        iv.setBackgroundColor(Color.WHITE);
        new AlertDialog.Builder(this).setView(iv).setPositiveButton("Close", null).show();
    }

    private boolean hasStoragePermission() {
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Renders the wall to /sdcard/Pictures and tells the BOOX launcher to use it as the standby image. */
    private void applyWall(final boolean userAction) {
        store.save();
        if (!hasStoragePermission()) {
            if (userAction) {
                applyAfterPermission = true;
                requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            }
            return;
        }
        final Bitmap bmp = renderWall();
        new Thread(new Runnable() {
            @Override public void run() {
                final String error = writeAndRegister(bmp);
                if (!userAction) return;
                main.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(MainActivity.this,
                                error == null ? "Standby updated. Press the power button to see it." : error,
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
        dirty = false;
    }

    private String writeAndRegister(Bitmap bmp) {
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
        if (!dir.exists() && !dir.mkdirs()) return "Cannot create " + dir;
        File out = new File(dir, WALL_FILE);
        File tmp = new File(dir, WALL_FILE + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        } catch (IOException e) {
            return "Write failed: " + e.getMessage();
        }
        if (!tmp.renameTo(out)) return "Cannot replace " + out;
        // Onyx launcher (com.onyx ScreensaverReceiver): type 16 = fixed standby image.
        Intent i = new Intent("onyx.action.SCREENSAVER");
        i.putExtra("type", 16);
        i.putExtra("file", out.getAbsolutePath());
        i.putExtra("show_result_hint", false);
        sendBroadcast(i);
        return null;
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == REQ_STORAGE && applyAfterPermission) {
            applyAfterPermission = false;
            if (hasStoragePermission()) applyWall(true);
            else Toast.makeText(this, "Storage permission is needed to save the standby image", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onPause() {
        super.onPause();
        main.removeCallbacks(autoApply);
        store.save();
        // Leaving the app (e.g. pressing power) keeps the standby image in sync without tapping "Set standby".
        if (dirty) applyWall(false);
    }
}
