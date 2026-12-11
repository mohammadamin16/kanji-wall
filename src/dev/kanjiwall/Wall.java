package dev.kanjiwall;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Renders the kanji wall and hands it to the BOOX launcher as the standby image. */
final class Wall {
    /** BOOX standby images live in /sdcard/Pictures; writing there means the launcher uses our file in place. */
    static final String FILE_NAME = "kanji_wall.png";

    interface Done {
        /** @param error null on success */
        void onDone(String error);
    }

    private Wall() {}

    /** Store version the current standby image was rendered from (-1 = not yet this process). */
    private static int appliedVersion = -1;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Runnable pending;

    /**
     * Re-renders shortly after a change so the image is current before the power button is pressed.
     * Debounced, so tapping several kanji in a row writes once.
     */
    static void scheduleApply(final Activity a, final KanjiStore store) {
        if (pending != null) MAIN.removeCallbacks(pending);
        pending = new Runnable() {
            @Override public void run() {
                pending = null;
                if (!a.isDestroyed()) applyIfChanged(a, store);
            }
        };
        MAIN.postDelayed(pending, 1500);
    }

    /** Saves the selection and, if it changed since the last render, updates the standby image now. */
    static void applyIfChanged(Activity a, KanjiStore store) {
        if (pending != null) {
            MAIN.removeCallbacks(pending);
            pending = null;
        }
        store.save();
        if (store.version() != appliedVersion) applyAsync(a, store, null);
    }

    static boolean canWrite(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    static Bitmap render(Activity a, KanjiStore store) {
        DisplayMetrics m = new DisplayMetrics();
        a.getWindowManager().getDefaultDisplay().getRealMetrics(m);
        int w = Math.min(m.widthPixels, m.heightPixels);
        int h = Math.max(m.widthPixels, m.heightPixels);
        return WallRenderer.render(store, w, h);
    }

    /** Renders on the calling (UI) thread, writes and broadcasts on a worker; {@code done} runs on the UI thread. */
    static void applyAsync(Activity a, KanjiStore store, final Done done) {
        store.save();
        final Context app = a.getApplicationContext();
        if (!canWrite(app)) {
            if (done != null) done.onDone("Storage permission is needed to save the standby image");
            return;
        }
        appliedVersion = store.version();
        final Bitmap bmp = render(a, store);
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                final String error = writeAndRegister(app, bmp);
                bmp.recycle();
                if (done == null) return;
                main.post(new Runnable() {
                    @Override public void run() { done.onDone(error); }
                });
            }
        }).start();
    }

    private static String writeAndRegister(Context c, Bitmap bmp) {
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
        if (!dir.exists() && !dir.mkdirs()) return "Cannot create " + dir;
        File out = new File(dir, FILE_NAME);
        File tmp = new File(dir, FILE_NAME + ".tmp");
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
        c.sendBroadcast(i);
        return null;
    }
}
