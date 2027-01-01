#!/usr/bin/env python3
# Made by DiMattie123 · © 2026
# SPDX-License-Identifier: GPL-3.0-or-later
"""Calculates from a startup video how strong the bass is, per 60 ms, for Logo.bass().
Usage: tools/bass.py res/raw/start_en.mp4 ... (needs ffmpeg)"""
import array, math, subprocess, sys

RATE, STEP = 8000, 480
for f in sys.argv[1:]:
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", f, "-ac", "1", "-ar", str(RATE), "-af", "lowpass=f=120",
                          "-f", "s16le", "-"], stdout=subprocess.PIPE, check=True).stdout
    a = array.array("h", raw)
    v = [math.sqrt(sum(x * x for x in a[i:i + STEP]) / STEP) for i in range(0, len(a) - STEP + 1, STEP)]
    top = max(v)
    print(f, "".join(str(round(9 * x / top)) if x > .12 * top else "0" for x in v).rstrip("0"))
