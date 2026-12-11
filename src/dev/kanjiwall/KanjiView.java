package dev.kanjiwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * One kanji over dashed centre guides, drawn stroke by stroke in KanjiVG stroke order.
 * The whole kanji shows faintly underneath while each stroke is written over it in black.
 * Tap (handled by the activity) calls {@link #replay()}. Without stroke data it falls back to the font glyph.
 */
final class KanjiView extends View {
    private static final float STROKE_WIDTH = 3.6f;   // in KanjiVG units (109 box)
    private static final long MS_PER_UNIT = 6;        // drawing speed along the stroke
    private static final long MIN_STROKE_MS = 220;
    private static final long PAUSE_MS = 180;         // gap between strokes, like lifting the brush

    private final Paint glyph;
    private final Paint guide;
    private final Paint ink;
    private final Paint ghost;
    private final Paint caption;
    private final RectF box = new RectF();
    private final Path segment = new Path();

    private String ch = "";
    private Strokes strokes;
    private final List<Path> scaled = new ArrayList<>();
    private final List<PathMeasure> measures = new ArrayList<>();
    private long[] strokeStart = new long[0];
    private long[] strokeEnd = new long[0];
    private long startTime = -1;  // -1 = not animating (everything drawn)
    private float scale = 1f;

    KanjiView(Context context) {
        super(context);
        float d = getResources().getDisplayMetrics().density;
        glyph = WallRenderer.textPaint(Color.BLACK, 100, false);
        // Serif CJK (Mincho-style) shows stroke starts, ends and hooks the way textbooks print them.
        glyph.setTypeface(mincho());
        guide = new Paint(Paint.ANTI_ALIAS_FLAG);
        guide.setStyle(Paint.Style.STROKE);
        guide.setStrokeWidth(1f * d);
        guide.setColor(Color.rgb(0xB0, 0xB0, 0xB0));
        guide.setPathEffect(new DashPathEffect(new float[]{8 * d, 6 * d}, 0));
        ink = strokePaint(Color.BLACK);
        ghost = strokePaint(Color.rgb(0xDC, 0xDC, 0xDC));
        caption = new Paint(Paint.ANTI_ALIAS_FLAG);
        caption.setColor(Color.rgb(0x70, 0x70, 0x70));
        caption.setTextAlign(Paint.Align.RIGHT);
        caption.setTextSize(15 * d);
    }

    private static Paint strokePaint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        return p;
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
        strokes = Strokes.get(getContext(), ch);
        scaled.clear();
        measures.clear();
        if (getWidth() > 0) layoutStrokes();
        replay();
    }

    /** Starts the stroke-order animation from the first stroke. */
    void replay() {
        startTime = strokes != null ? -2 : -1; // -2 = start on the next frame
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        layoutStrokes();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        startTime = -1;
    }

    private void layoutStrokes() {
        float side = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(),
                getHeight() - getPaddingTop() - getPaddingBottom());
        float left = getPaddingLeft() + (getWidth() - getPaddingLeft() - getPaddingRight() - side) / 2f;
        float top = getPaddingTop() + (getHeight() - getPaddingTop() - getPaddingBottom() - side) / 2f;
        box.set(left, top, left + side, top + side);
        scale = side / Strokes.BOX;

        scaled.clear();
        measures.clear();
        if (strokes == null) return;
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(box.left, box.top);
        int n = strokes.paths.size();
        strokeStart = new long[n];
        strokeEnd = new long[n];
        long t = 0;
        for (int i = 0; i < n; i++) {
            Path p = new Path();
            strokes.paths.get(i).transform(m, p);
            scaled.add(p);
            PathMeasure pm = new PathMeasure(p, false);
            measures.add(pm);
            float units = pm.getLength() / scale;
            strokeStart[i] = t;
            t += Math.max(MIN_STROKE_MS, (long) (units * MS_PER_UNIT));
            strokeEnd[i] = t;
            t += PAUSE_MS;
        }
        ink.setStrokeWidth(STROKE_WIDTH * scale);
        ghost.setStrokeWidth(STROKE_WIDTH * scale);
    }

    @Override protected void onDraw(Canvas c) {
        c.drawLine(box.centerX(), box.top, box.centerX(), box.bottom, guide);
        c.drawLine(box.left, box.centerY(), box.right, box.centerY(), guide);

        if (strokes == null || scaled.isEmpty()) {
            glyph.setTextSize(box.width() * 0.86f);
            Paint.FontMetrics fm = glyph.getFontMetrics();
            c.drawText(ch, box.centerX(), box.centerY() - (fm.ascent + fm.descent) / 2f, glyph);
            return;
        }

        long now = SystemClock.uptimeMillis();
        if (startTime == -2) startTime = now;
        long t = startTime < 0 ? Long.MAX_VALUE : now - startTime;
        int n = scaled.size();

        for (Path p : scaled) c.drawPath(p, ghost);

        int done = 0;
        for (int i = 0; i < n; i++) {
            if (t >= strokeEnd[i]) {
                c.drawPath(scaled.get(i), ink);
                done++;
            } else if (t > strokeStart[i]) {
                PathMeasure pm = measures.get(i);
                float frac = (t - strokeStart[i]) / (float) (strokeEnd[i] - strokeStart[i]);
                segment.reset();
                pm.getSegment(0, pm.getLength() * frac, segment, true);
                c.drawPath(segment, ink);
                done = i + 1;
                break;
            } else {
                break;
            }
        }

        boolean finished = t >= strokeEnd[n - 1];
        String label = finished ? n + (n == 1 ? " stroke" : " strokes") + "  ·  tap to replay" : done + " / " + n;
        c.drawText(label, box.right - caption.getTextSize() * 0.6f, box.bottom - caption.getTextSize() * 0.7f, caption);

        if (finished) startTime = -1;
        else postInvalidateOnAnimation();
    }
}
