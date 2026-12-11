package dev.kanjiwall;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Draws the standby image: every kanji in a grid, enabled ones black and bold, disabled ones light gray. */
final class WallRenderer {
    static final int INK = Color.BLACK;
    static final int FADED = Color.rgb(0xC4, 0xC4, 0xC4);
    private static final int LABEL = Color.rgb(0x70, 0x70, 0x70);

    private WallRenderer() {}

    static Bitmap render(KanjiStore store, int width, int height) {
        List<Kanji> shown = new ArrayList<>();
        for (Kanji k : store.all) {
            if (!store.wallOnlyEnabled() || store.isEnabled(k)) shown.add(k);
        }

        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);

        float unit = width / 1264f;
        float side = 28 * unit;
        float top = 70 * unit;      // title line
        float bottom = 80 * unit;   // room for the BOOX "Press power button" footer

        Paint title = textPaint(LABEL, 30 * unit, false);
        title.setTextAlign(Paint.Align.LEFT);
        c.drawText("Genki kanji", side, 46 * unit, title);
        title.setTextAlign(Paint.Align.RIGHT);
        c.drawText(store.enabledCount() + " / " + store.all.size(), width - side, 46 * unit, title);

        if (shown.isEmpty()) {
            Paint p = textPaint(LABEL, 44 * unit, false);
            c.drawText("No kanji enabled yet", width / 2f, height / 2f, p);
            return bmp;
        }

        float areaW = width - 2 * side;
        float areaH = height - top - bottom;
        int n = shown.size();
        int cols = 1;
        float cell = 0;
        for (int cc = 1; cc <= n; cc++) {
            int rows = (n + cc - 1) / cc;
            float s = Math.min(areaW / cc, areaH / rows);
            if (s > cell) {
                cell = s;
                cols = cc;
            }
        }
        int rows = (n + cols - 1) / cols;
        float x0 = side + (areaW - cols * cell) / 2f;
        float y0 = top + (areaH - rows * cell) / 2f;

        Paint on = textPaint(INK, cell * 0.74f, true);
        Paint off = textPaint(FADED, cell * 0.74f, false);
        Paint lessonTag = textPaint(LABEL, Math.max(14 * unit, cell * 0.17f), false);
        lessonTag.setTextAlign(Paint.Align.LEFT);
        Paint.FontMetrics fm = on.getFontMetrics();
        float baselineShift = -(fm.ascent + fm.descent) / 2f;

        int lastLesson = -1;
        for (int i = 0; i < n; i++) {
            Kanji k = shown.get(i);
            float cx = x0 + (i % cols) * cell;
            float cy = y0 + (i / cols) * cell;
            boolean enabled = store.isEnabled(k);
            c.drawText(k.ch, cx + cell / 2f, cy + cell / 2f + baselineShift, enabled ? on : off);
            if (k.lesson != lastLesson) {
                c.drawText(String.valueOf(k.lesson), cx + 2 * unit, cy + lessonTag.getTextSize(), lessonTag);
                lastLesson = k.lesson;
            }
        }
        return bmp;
    }

    static Paint textPaint(int color, float size, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setColor(color);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextLocale(Locale.JAPAN);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, bold ? Typeface.BOLD : Typeface.NORMAL));
        p.setFakeBoldText(bold);
        return p;
    }
}
