package dev.kanjiwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.View;

import java.io.File;

/**
 * One kanji drawn as large as fits, on a practice-paper square with dashed centre guides.
 * Stroke-order animation will replace the glyph drawing in {@link #drawGlyph} later.
 */
final class KanjiView extends View {
    private final Paint glyph;
    private final Paint frame;
    private final Paint guide;
    private final RectF box = new RectF();
    private String ch = "";

    KanjiView(Context context) {
        super(context);
        float d = getResources().getDisplayMetrics().density;
        glyph = WallRenderer.textPaint(Color.BLACK, 100, false);
        // Serif CJK (Mincho-style) shows stroke starts, ends and hooks the way textbooks print them.
        glyph.setTypeface(mincho());
        frame = new Paint(Paint.ANTI_ALIAS_FLAG);
        frame.setStyle(Paint.Style.STROKE);
        frame.setStrokeWidth(2f * d);
        frame.setColor(Color.BLACK);
        guide = new Paint(Paint.ANTI_ALIAS_FLAG);
        guide.setStyle(Paint.Style.STROKE);
        guide.setStrokeWidth(1f * d);
        guide.setColor(Color.rgb(0xB0, 0xB0, 0xB0));
        guide.setPathEffect(new DashPathEffect(new float[]{8 * d, 6 * d}, 0));
    }

    /**
     * BOOX lists its own Onyx font first for Japanese, and that font draws kanji as plain blocks.
     * Load Noto Serif CJK (TTC index 0 = Japanese) straight from the system fonts instead.
     */
    private static Typeface mincho() {
        File f = new File("/system/fonts/NotoSerifCJK-Regular.ttc");
        if (Build.VERSION.SDK_INT >= 26 && f.canRead()) {
            try {
                Typeface t = new Typeface.Builder(f).setTtcIndex(0).build();
                if (t != null) return t;
            } catch (RuntimeException ignored) {
            }
        }
        return Typeface.create(Typeface.SERIF, Typeface.NORMAL);
    }

    void setKanji(String ch) {
        this.ch = ch;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float side = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(),
                getHeight() - getPaddingTop() - getPaddingBottom());
        float left = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - side) / 2f;
        float top = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - side) / 2f;
        box.set(left, top, left + side, top + side);

        c.drawLine(box.centerX(), box.top, box.centerX(), box.bottom, guide);
        c.drawLine(box.left, box.centerY(), box.right, box.centerY(), guide);
        c.drawRect(box, frame);
        drawGlyph(c, box);
    }

    private void drawGlyph(Canvas c, RectF box) {
        glyph.setTextSize(box.width() * 0.86f);
        Paint.FontMetrics fm = glyph.getFontMetrics();
        float baseline = box.centerY() - (fm.ascent + fm.descent) / 2f;
        c.drawText(ch, box.centerX(), baseline, glyph);
    }
}
