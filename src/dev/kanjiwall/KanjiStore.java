package dev.kanjiwall;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Genki kanji list (bundled asset) plus the user's enabled set (SharedPreferences). */
final class KanjiStore {
    private static final String PREFS = "kanji_wall";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_ONLY_ENABLED = "wall_only_enabled";

    final List<Kanji> all;
    final Map<Integer, List<Kanji>> byLesson;
    private final Set<String> enabled;
    private final SharedPreferences prefs;
    /** Bumped on every enable/disable so screens can tell whether the wall needs re-rendering. */
    private int version;

    private static KanjiStore instance;

    /** One shared store so the list screen and the kanji page always agree. */
    static synchronized KanjiStore get(Context context) {
        if (instance == null) instance = new KanjiStore(context.getApplicationContext());
        return instance;
    }

    private KanjiStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        all = Collections.unmodifiableList(load(context));
        byLesson = new LinkedHashMap<>();
        for (Kanji k : all) {
            List<Kanji> list = byLesson.get(k.lesson);
            if (list == null) {
                list = new ArrayList<>();
                byLesson.put(k.lesson, list);
            }
            list.add(k);
        }
        enabled = new HashSet<>(prefs.getStringSet(KEY_ENABLED, Collections.<String>emptySet()));
    }

    private static List<Kanji> load(Context context) {
        List<Kanji> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                context.getAssets().open("genki_kanji.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split("\t", -1);
                if (f.length < 4) continue;
                out.add(new Kanji(Integer.parseInt(f[0]), f[1], f[2], f[3]));
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read kanji asset", e);
        }
        return out;
    }

    boolean isEnabled(Kanji k) {
        return enabled.contains(k.ch);
    }

    void setEnabled(Kanji k, boolean on) {
        boolean changed = on ? enabled.add(k.ch) : enabled.remove(k.ch);
        if (changed) version++;
    }

    int version() {
        return version;
    }

    int indexOf(Kanji k) {
        return all.indexOf(k);
    }

    void setEnabled(List<Kanji> list, boolean on) {
        for (Kanji k : list) setEnabled(k, on);
    }

    int enabledCount() {
        int n = 0;
        for (Kanji k : all) if (enabled.contains(k.ch)) n++;
        return n;
    }

    int enabledCount(List<Kanji> list) {
        int n = 0;
        for (Kanji k : list) if (enabled.contains(k.ch)) n++;
        return n;
    }

    boolean wallOnlyEnabled() {
        return prefs.getBoolean(KEY_ONLY_ENABLED, false);
    }

    void setWallOnlyEnabled(boolean v) {
        version++;
        prefs.edit().putBoolean(KEY_ONLY_ENABLED, v).apply();
    }

    void save() {
        prefs.edit().putStringSet(KEY_ENABLED, new HashSet<>(enabled)).apply();
    }
}
