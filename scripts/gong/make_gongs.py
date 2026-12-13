#!/usr/bin/env python3
"""Synthesise the gong sounds that ship with Hao Shield.

Every sound the gong timer plays is made here from first principles: a sum of decaying sine
partials (modal synthesis) struck by a short, soft mallet. No recording is involved, so there is
no one else's licence to honour. The script and the sounds it makes are dedicated to the public
domain under CC0 1.0 (see docs/gong-sounds.md).

    python3 scripts/gong/make_gongs.py            # writes app/src/main/res/raw/gong_*.ogg

Needs numpy and an ffmpeg built with libvorbis. Output is deterministic: the same script makes
the same files, so a change to a sound is a change to this script.
"""

import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

RATE = 44100
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")


def partial(t, freq, amp, decay, beat=0.0, bloom=0.0, glide=0.0):
    """One mode of the instrument.

    decay  -- seconds for the mode to fall by 60 dB (T60)
    beat   -- Hz between a pair of near-identical modes; real gongs and bowls are never perfectly
              round, so their modes come in pairs that beat slowly against each other
    bloom  -- seconds for the mode to swell to full strength; a large gong's upper modes grow
              after the strike as energy spreads out from the centre
    glide  -- relative pitch drift over the sound's life (negative falls)
    """
    k = np.log(1000.0) / decay
    env = np.exp(-k * t)
    if bloom > 0:
        env *= 1.0 - np.exp(-t / bloom)
    f = freq * (1.0 + glide * (1.0 - np.exp(-t / 2.5)))
    phase = 2 * np.pi * np.cumsum(f) / RATE
    tone = np.sin(phase)
    if beat > 0:
        f2 = f + beat
        tone = 0.5 * (tone + np.sin(2 * np.pi * np.cumsum(f2) / RATE + 0.7))
    return amp * env * tone


def mallet(t, length, brightness, seed):
    """The strike: a few milliseconds of filtered noise, soft as a padded beater."""
    rng = np.random.default_rng(seed)
    n = int(length * RATE)
    burst = rng.standard_normal(n)
    # A one-pole low-pass, run a few times: the lower the brightness, the softer the felt.
    a = np.exp(-2 * np.pi * brightness / RATE)
    for _ in range(3):
        out = np.empty_like(burst)
        acc = 0.0
        for i, x in enumerate(burst):
            acc = (1 - a) * x + a * acc
            out[i] = acc
        burst = out
    burst *= np.hanning(2 * n)[n:]  # falls away from the moment of contact
    sound = np.zeros_like(t)
    sound[:n] = burst / (np.max(np.abs(burst)) + 1e-12)
    return sound


def finish(signal, fade_seconds):
    """Click-free edges, no offset, peak at -1 dBFS."""
    signal = signal - np.mean(signal)
    attack = int(0.004 * RATE)
    signal[:attack] *= np.linspace(0, 1, attack)
    fade = int(fade_seconds * RATE)
    signal[-fade:] *= np.cos(np.linspace(0, np.pi / 2, fade)) ** 2
    return signal / np.max(np.abs(signal)) * 10 ** (-1 / 20)


def temple_gong(seconds=16.0):
    """A large hanging gong: a deep hum, a slow shimmer that blooms after the strike."""
    t = np.arange(int(seconds * RATE)) / RATE
    # Low enough to feel like a big gong, high enough that a phone's small speaker still carries
    # it: below about 150 Hz a phone gives little, so the upper modes are kept strong.
    f0 = 123.0
    modes = [
        # ratio, amp, T60, beat Hz, bloom s, glide
        (0.50, 0.30, 15.0, 0.13, 0.00, 0.000),
        (1.00, 1.00, 14.0, 0.21, 0.00, -0.004),
        (1.47, 0.60, 12.0, 0.33, 0.05, -0.003),
        (1.98, 0.55, 10.5, 0.41, 0.15, -0.002),
        (2.52, 0.46, 9.0, 0.55, 0.30, 0.000),
        (2.91, 0.38, 8.0, 0.62, 0.45, 0.000),
        (3.48, 0.30, 6.5, 0.80, 0.60, 0.000),
        (4.13, 0.22, 5.0, 1.10, 0.70, 0.000),
        (5.06, 0.14, 4.0, 1.40, 0.80, 0.000),
        (6.37, 0.08, 3.0, 1.90, 0.80, 0.000),
        (7.88, 0.05, 2.2, 2.50, 0.70, 0.000),
    ]
    tone = sum(partial(t, f0 * r, a, d, b, bl, g) for r, a, d, b, bl, g in modes)
    strike = mallet(t, 0.012, 900.0, seed=1) * 0.25
    return finish(tone + strike, fade_seconds=3.0)


def hand_gong(seconds=8.0):
    """A small gong held in the hand: brighter, quicker, still unhurried."""
    t = np.arange(int(seconds * RATE)) / RATE
    f0 = 262.0
    modes = [
        (1.00, 1.00, 7.0, 0.35, 0.00, -0.006),
        (1.59, 0.60, 6.0, 0.50, 0.00, -0.004),
        (2.14, 0.45, 5.0, 0.70, 0.04, 0.000),
        (2.83, 0.34, 4.2, 0.90, 0.08, 0.000),
        (3.61, 0.22, 3.4, 1.20, 0.10, 0.000),
        (4.57, 0.14, 2.6, 1.60, 0.10, 0.000),
        (5.79, 0.08, 1.8, 2.10, 0.10, 0.000),
    ]
    tone = sum(partial(t, f0 * r, a, d, b, bl, g) for r, a, d, b, bl, g in modes)
    strike = mallet(t, 0.008, 1800.0, seed=2) * 0.3
    return finish(tone + strike, fade_seconds=1.5)


def singing_bowl(seconds=14.0):
    """A standing bowl, struck: few, clear modes far apart, each a slowly beating pair."""
    t = np.arange(int(seconds * RATE)) / RATE
    f0 = 196.0
    modes = [
        (1.00, 1.00, 13.0, 0.9, 0.00, 0.0),
        (2.76, 0.42, 9.0, 1.7, 0.00, 0.0),
        (5.20, 0.17, 5.5, 2.6, 0.00, 0.0),
        (8.30, 0.07, 3.0, 3.4, 0.00, 0.0),
    ]
    tone = sum(partial(t, f0 * r, a, d, b, bl, g) for r, a, d, b, bl, g in modes)
    strike = mallet(t, 0.006, 2500.0, seed=3) * 0.18
    return finish(tone + strike, fade_seconds=2.5)


def write_ogg(name, signal):
    path = os.path.join(OUT_DIR, f"gong_{name}.ogg")
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, f"{name}.wav")
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(RATE)
            w.writeframes((signal * 32767).astype("<i2").tobytes())
        subprocess.run(
            [
                "ffmpeg", "-y", "-loglevel", "error", "-i", wav_path,
                "-c:a", "libvorbis", "-q:a", "4",
                # No encoder tags: the files carry nothing but the sound.
                "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                path,
            ],
            check=True,
        )
    print(f"{os.path.relpath(path, ROOT)}  {os.path.getsize(path) // 1024} KB  "
          f"{len(signal) / RATE:.1f} s")


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    write_ogg("temple", temple_gong())
    write_ogg("hand", hand_gong())
    write_ogg("bowl", singing_bowl())
    return 0


if __name__ == "__main__":
    sys.exit(main())
