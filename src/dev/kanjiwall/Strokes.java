package dev.kanjiwall;

import android.content.Context;
import android.graphics.Path;
import android.graphics.PointF;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stroke-order data from KanjiVG (assets/kanji_strokes.tsv, built by tools/kanjivg_to_tsv.py).
 * Coordinates are in KanjiVG's 109 x 109 box.
 */
final class Strokes {
    static final float BOX = 109f;

    final List<Path> paths;
    /** Where KanjiVG puts each stroke's number, or null when the data has none. */
    final List<PointF> numbers;

    private Strokes(List<Path> paths, List<PointF> numbers) {
        this.paths = paths;
        this.numbers = numbers;
    }

    private static Map<String, String> raw;

    /** Stroke data for one kanji, or null if there is none. */
    static synchronized Strokes get(Context context, String ch) {
        if (raw == null) raw = load(context);
        String line = raw.get(ch);
        if (line == null) return null;
        String[] parts = line.split("\t", -1);
        List<Path> paths = new ArrayList<>();
        for (String d : parts[1].split("\\|")) paths.add(parsePath(d));
        List<PointF> numbers = null;
        if (!parts[0].isEmpty()) {
            numbers = new ArrayList<>();
            for (String xy : parts[0].split(" ")) {
                int comma = xy.indexOf(',');
                numbers.add(new PointF(Float.parseFloat(xy.substring(0, comma)), Float.parseFloat(xy.substring(comma + 1))));
            }
            if (numbers.size() != paths.size()) numbers = null;
        }
        return new Strokes(paths, numbers);
    }

    private static Map<String, String> load(Context context) {
        Map<String, String> m = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open("kanji_strokes.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                int tab = line.indexOf('\t');
                if (tab > 0) m.put(line.substring(0, tab), line.substring(tab + 1));
            }
        } catch (IOException e) {
            // No stroke data: the page falls back to the font glyph.
        }
        return m;
    }

    /** Minimal SVG path parser: M/m, L/l, H/h, V/v, C/c, S/s, Z/z (KanjiVG uses M, C, c, S, s). */
    static Path parsePath(String d) {
        Path p = new Path();
        int[] pos = {0};
        char cmd = 'M';
        float x = 0, y = 0, cx = 0, cy = 0, sx = 0, sy = 0;
        while (true) {
            skipSeparators(d, pos);
            if (pos[0] >= d.length()) break;
            char c = d.charAt(pos[0]);
            if (Character.isLetter(c)) {
                cmd = c;
                pos[0]++;
                if (cmd == 'Z' || cmd == 'z') {
                    p.close();
                    x = sx; y = sy; cx = x; cy = y;
                }
                continue;
            }
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? x : 0, oy = rel ? y : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    x = ox + num(d, pos); y = oy + num(d, pos);
                    p.moveTo(x, y);
                    sx = x; sy = y; cx = x; cy = y;
                    cmd = rel ? 'l' : 'L'; // extra pairs after M are line-tos
                    break;
                }
                case 'L': {
                    x = ox + num(d, pos); y = oy + num(d, pos);
                    p.lineTo(x, y);
                    cx = x; cy = y;
                    break;
                }
                case 'H': {
                    x = ox + num(d, pos);
                    p.lineTo(x, y);
                    cx = x; cy = y;
                    break;
                }
                case 'V': {
                    y = oy + num(d, pos);
                    p.lineTo(x, y);
                    cx = x; cy = y;
                    break;
                }
                case 'C': {
                    float x1 = ox + num(d, pos), y1 = oy + num(d, pos);
                    float x2 = ox + num(d, pos), y2 = oy + num(d, pos);
                    x = ox + num(d, pos); y = oy + num(d, pos);
                    p.cubicTo(x1, y1, x2, y2, x, y);
                    cx = x2; cy = y2;
                    break;
                }
                case 'S': {
                    float x1 = 2 * x - cx, y1 = 2 * y - cy;
                    float x2 = ox + num(d, pos), y2 = oy + num(d, pos);
                    x = ox + num(d, pos); y = oy + num(d, pos);
                    p.cubicTo(x1, y1, x2, y2, x, y);
                    cx = x2; cy = y2;
                    break;
                }
                default:
                    pos[0]++; // unknown command: skip a character so we never loop forever
            }
        }
        return p;
    }

    private static void skipSeparators(String d, int[] pos) {
        while (pos[0] < d.length()) {
            char c = d.charAt(pos[0]);
            if (c == ' ' || c == ',' || c == '\n' || c == '\t' || c == '\r') pos[0]++;
            else break;
        }
    }

    /** Reads one number; handles "-1.5,50.39-5.12" and ".5.5" style packing. */
    private static float num(String d, int[] pos) {
        skipSeparators(d, pos);
        int start = pos[0];
        int i = start;
        if (i < d.length() && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
        boolean dot = false;
        while (i < d.length()) {
            char c = d.charAt(i);
            if (c >= '0' && c <= '9') {
                i++;
            } else if (c == '.' && !dot) {
                dot = true;
                i++;
            } else if ((c == 'e' || c == 'E') && i > start) {
                i++;
                if (i < d.length() && (d.charAt(i) == '-' || d.charAt(i) == '+')) i++;
            } else {
                break;
            }
        }
        pos[0] = i;
        return i > start ? Float.parseFloat(d.substring(start, i)) : 0f;
    }
}
