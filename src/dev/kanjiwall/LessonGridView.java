package dev.kanjiwall;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/** One lesson's kanji as a tappable grid. Tap toggles; long-press shows reading and meaning. */
final class LessonGridView extends View {
    interface Listener {
        void onToggled();
        void onDetails(Kanji k);
    }

    private final KanjiStore store;
    private final List<Kanji> kanji;
    private final Listener listener;
    private final float minCell;
    private final Paint on;
    private final Paint off;
    private final Paint box;
    private final Paint boxOff;
    private final GestureDetector gestures;
    private int cols = 1;
    private float cell;

    LessonGridView(Context context, KanjiStore store, List<Kanji> kanji, Listener listener) {
        super(context);
        this.store = store;
        this.kanji = kanji;
        this.listener = listener;
        float d = getResources().getDisplayMetrics().density;
        minCell = 76 * d;
        on = WallRenderer.textPaint(WallRenderer.INK, 10, true);
        off = WallRenderer.textPaint(WallRenderer.FADED, 10, false);
        box = new Paint(Paint.ANTI_ALIAS_FLAG);
        box.setStyle(Paint.Style.STROKE);
        box.setStrokeWidth(2.5f * d);
        box.setColor(Color.BLACK);
        boxOff = new Paint(box);
        boxOff.setStrokeWidth(1f * d);
        boxOff.setColor(WallRenderer.FADED);
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onSingleTapUp(MotionEvent e) {
                Kanji k = hit(e);
                if (k == null) return false;
                store.setEnabled(k, !store.isEnabled(k));
                invalidate();
                listener.onToggled();
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                Kanji k = hit(e);
                if (k != null) listener.onDetails(k);
            }
        });
    }

    private Kanji hit(MotionEvent e) {
        int c = (int) (e.getX() / cell);
        int r = (int) (e.getY() / cell);
        if (c < 0 || c >= cols) return null;
        int i = r * cols + c;
        return i >= 0 && i < kanji.size() ? kanji.get(i) : null;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        cols = Math.max(1, (int) (w / minCell));
        cell = w / (float) cols;
        int rows = (kanji.size() + cols - 1) / cols;
        on.setTextSize(cell * 0.62f);
        off.setTextSize(cell * 0.62f);
        setMeasuredDimension(w, (int) Math.ceil(rows * cell));
    }

    @Override protected void onDraw(Canvas c) {
        Paint.FontMetrics fm = on.getFontMetrics();
        float shift = -(fm.ascent + fm.descent) / 2f;
        float pad = cell * 0.08f;
        for (int i = 0; i < kanji.size(); i++) {
            Kanji k = kanji.get(i);
            float x = (i % cols) * cell;
            float y = (i / cols) * cell;
            boolean en = store.isEnabled(k);
            c.drawRect(x + pad, y + pad, x + cell - pad, y + cell - pad, en ? box : boxOff);
            c.drawText(k.ch, x + cell / 2f, y + cell / 2f + shift, en ? on : off);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        return gestures.onTouchEvent(e) || super.onTouchEvent(e);
    }
}
