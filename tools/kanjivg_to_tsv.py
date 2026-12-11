#!/usr/bin/env python3
"""Pack KanjiVG stroke data for the Genki kanji into assets/kanji_strokes.tsv.

Usage: tools/kanjivg_to_tsv.py <dir with KanjiVG 0xxxx.svg files>

Each output line:  kanji <TAB> stroke-number positions <TAB> stroke paths
  positions: "x,y x,y ..." (one per stroke, in the 109x109 KanjiVG box)
  paths:     SVG path data per stroke, in stroke order, separated by "|"

Stroke data (c) Ulrich Apel and the KanjiVG project, CC BY-SA 3.0, http://kanjivg.tagaini.net
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SVG_NS = "{http://www.w3.org/2000/svg}"


def strokes(svg_path):
    tree = ET.parse(svg_path)
    paths = []
    for el in tree.iter(SVG_NS + "path"):
        m = re.search(r"-s(\d+)$", el.get("id", ""))
        if m:
            paths.append((int(m.group(1)), re.sub(r"\s+", " ", el.get("d").strip())))
    paths.sort()
    nums = []
    for el in tree.iter(SVG_NS + "text"):
        m = re.search(r"matrix\(1 0 0 1 ([\d.\-]+) ([\d.\-]+)\)", el.get("transform", ""))
        if m and el.text and el.text.strip().isdigit():
            nums.append((int(el.text.strip()), m.group(1) + "," + m.group(2)))
    nums.sort()
    return [p for _, p in paths], [xy for _, xy in nums]


def main():
    src = sys.argv[1]
    kanji = [l.split("\t")[1] for l in open(os.path.join(ROOT, "assets", "genki_kanji.tsv"), encoding="utf-8") if l.strip()]
    out = []
    for ch in kanji:
        paths, nums = strokes(os.path.join(src, "%05x.svg" % ord(ch)))
        if not paths:
            sys.exit("no strokes for " + ch)
        if len(nums) != len(paths):
            nums = []
        out.append(ch + "\t" + " ".join(nums) + "\t" + "|".join(paths))
    with open(os.path.join(ROOT, "assets", "kanji_strokes.tsv"), "w", encoding="utf-8") as f:
        f.write("# Stroke data from KanjiVG (c) Ulrich Apel, CC BY-SA 3.0, http://kanjivg.tagaini.net\n")
        f.write("\n".join(out) + "\n")
    print("wrote %d kanji, %d strokes" % (len(out), sum(l.count("|") + 1 for l in out)))


if __name__ == "__main__":
    main()
