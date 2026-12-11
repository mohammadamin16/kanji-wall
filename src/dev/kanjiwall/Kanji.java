package dev.kanjiwall;

final class Kanji {
    final int lesson;
    final String ch;
    final String reading;
    final String meaning;

    Kanji(int lesson, String ch, String reading, String meaning) {
        this.lesson = lesson;
        this.ch = ch;
        this.reading = reading;
        this.meaning = meaning;
    }
}
