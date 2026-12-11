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
