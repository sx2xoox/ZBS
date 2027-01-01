#!/usr/bin/env python3
"""게임의 소리를 합성해 모드에 넣는다. 녹음이나 바닐라 소리는 쓰지 않는다.

한 발은 다섯 겹이다. 파열음(아주 짧고 날카로운 앞머리), 폭압(대역마다 다르게 스러지는 잡음),
저음(빠르게 내려가는 울림), 기계음(노리쇠와 탄피), 메아리(맵에 부딪혀 돌아오는 소리).
총마다 SHOTS의 수치가 다르고, 연사가 기계처럼 들리지 않게 세 가지씩 만든다.

증강과 알림은 FX, 발소리와 탄이 박히는 소리는 재질마다 GROUND와 IMPACTS에 있다. 블록의 바닐라 발소리와
타격음은 assets/minecraft/sounds.json으로 갈아 끼운다.

실행: python3 tools/build_sounds.py [파형 그림.png]   (numpy, ffmpeg 필요)
"""
import json
import subprocess
import sys
import wave
import zlib
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from tempfile import TemporaryDirectory

import numpy as np

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "client/src/main/resources/assets/zbs"
RATE = 44100
TAKES = 3

BANDS = [(35, 110), (110, 300), (300, 800), (800, 2200), (2200, 6000), (6000, 15000)]


class Synth:
    def __init__(self, seed: str, seconds: float):
        self.rng = np.random.default_rng(zlib.crc32(seed.encode()))
        self.n = int(seconds * RATE)
        self.t = np.arange(self.n) / RATE
        self.out = np.zeros(self.n)

    def about(self, value, spread=0.05):
        return value * self.rng.uniform(1 - spread, 1 + spread)

    def noise(self, low, high):
        """대역 잡음. 크기는 대역 폭과 상관없이 1이다."""
        spectrum = np.fft.rfft(self.rng.standard_normal(self.n))
        f = np.fft.rfftfreq(self.n, 1 / RATE)
        shape = 1 / np.sqrt(1 + (low / np.maximum(f, 1)) ** 6) / np.sqrt(1 + (f / high) ** 6)
        x = np.fft.irfft(spectrum * shape, self.n)
        return x / (x.std() + 1e-9)

    def decay(self, start, fall, rise=0.0004):
        t = self.t - start
        live = np.maximum(t, 0)
        return np.where(t >= 0, (1 - np.exp(-live / rise)) * np.exp(-live / fall), 0)

    def add(self, x):
        self.out += x
        return self

    def tone(self, start, f0, f1, slide, fall, gain, rise=0.001):
        """f0에서 f1로 미끄러지는 음."""
        t = np.maximum(self.t - start, 0)
        phase = 2 * np.pi * (f1 * t + (f0 - f1) * slide * (1 - np.exp(-t / slide)))
        return self.add(gain * np.sin(phase) * self.decay(start, fall, rise))

    def hiss(self, start, low, high, fall, gain, rise=0.002):
        return self.add(gain * 0.35 * self.noise(low, high) * self.decay(start, fall, rise))

    def metal(self, start, pitch, fall, gain, modes=7):
        """쇠붙이가 부딪는 소리. 배음이 어긋난 여러 울림과 짧은 접촉음."""
        ratios = np.array([1, 1.47, 2.09, 2.56, 3.39, 4.08, 5.21, 6.3])[:modes]
        for i, ratio in enumerate(ratios):
            f = min(self.about(pitch * ratio, 0.03), 16000)
            self.tone(start, f, f, 1, fall / (1 + i * 0.5), gain * self.rng.uniform(0.15, 0.4) / (1 + i * 0.25), 0.0002)
        return self.hiss(start, pitch, min(pitch * 5, 15000), 0.004, gain * 0.9, 0.0002)

    def wood(self, start, pitch, fall, gain):
        for ratio in (1, 1.6, 2.4, 3.7):
            f = self.about(pitch * ratio, 0.04)
            self.tone(start, f * 1.1, f, 0.004, fall / ratio, gain * 0.4 / ratio, 0.0005)
        return self.hiss(start, pitch * 2, pitch * 9, 0.006, gain * 0.5, 0.0004)

    def rush(self, start, seconds, f0, f1, gain, steps=9):
        """대역이 옮겨 가는 바람 소리."""
        for i in range(steps):
            share = i / (steps - 1)
            f = f0 * (f1 / f0) ** share
            bell = np.exp(-(((self.t - start) / seconds - 0.1 - 0.8 * share) * steps * 0.55) ** 2)
            self.add(gain * 0.3 * self.noise(f * 0.75, f * 1.35) * bell)
        return self

    def brass(self, start, f, seconds, gain, rise=0.02, bright=9):
        """톱니파를 겹친 굵은 소리. 처음에 밝고 점점 어두워진다."""
        t = self.t - start
        shape = np.clip(t / rise, 0, 1) * np.exp(-np.maximum(t - seconds * 0.5, 0) / (seconds * 0.22)) * (t >= 0)
        for detune in (0.994, 1, 1.007):
            for k in range(1, 14):
                if f * k < 9000:
                    fade = np.exp(-k / (bright * (0.35 + 0.65 * np.exp(-np.maximum(t, 0) / (seconds * 0.4)))))
                    self.add(gain * 0.3 / k ** 0.7 * fade * shape
                             * np.sin(2 * np.pi * f * detune * k * self.t + k * detune * 40))
        return self

    def buzz(self, start, seconds, gain, rate=120, low=900, high=9000):
        """전류가 튀는 소리."""
        gate = np.maximum(0, np.sin(2 * np.pi * rate * self.t + 3 * self.noise(5, 40))) ** 6
        arcs = np.clip(self.noise(8, 60), 0, 2.5)
        t = self.t - start
        shape = (t >= 0) * np.clip(t / 0.003, 0, 1) * np.exp(-np.maximum(t, 0) / (seconds * 0.4))
        return self.add(gain * self.noise(low, high) * gate * (0.3 + arcs) * shape * 0.6)

    def crumbs(self, start, count, spread, pitch, gain, fall=0.006):
        """잔 조각이 흩어지는 소리."""
        for _ in range(count):
            f = self.about(pitch, 0.4)
            self.hiss(start + self.rng.exponential(spread), f, f * 2.2, fall, gain * self.rng.uniform(0.2, 1), 0.0004)
        return self

    def squash(self, drive):
        peak = np.abs(self.out).max() + 1e-9
        self.out = np.tanh(self.out / peak * drive) / np.tanh(drive)
        return self

    def echo(self, taps, low, high):
        """벽에 부딪혀 돌아온 소리. taps는 (늦은 시간, 크기)."""
        spectrum = np.fft.rfft(self.out)
        f = np.fft.rfftfreq(self.n, 1 / RATE)
        soft = np.fft.irfft(spectrum / (1 + (f / high) ** 2) / np.sqrt(1 + (low / np.maximum(f, 1)) ** 4), self.n)
        for late, gain in taps:
            shift = int(self.about(late, 0.08) * RATE)
            if shift < self.n:
                self.out[shift:] += gain * soft[:self.n - shift]
        return self

    def finish(self, level=0.95):
        x = self.out - self.out.mean()
        end = int(min(0.06, self.n / RATE / 4) * RATE)
        x[-end:] *= np.linspace(1, 0, end) ** 2
        return x / (np.abs(x).max() + 1e-9) * level


def shot(seed, seconds=0.9, crack=1.0, body=1.0, length=1.0, bright=0.0, thump=1.0, low=48, high=170, thump_fall=0.09,
         drive=3.0, tail=0.3, tail_fall=0.28, slap=0.25, bolt=0.35, bolt_pitch=2300, rack=None, hits=1):
    """화약이 터지는 총.

    length 폭압이 스러지는 시간의 배율, bright 높은 대역을 더하거나 뺌, rack 쏜 뒤의 수동 장전 (방식, 시각)
    """
    s = Synth(seed, seconds)
    for k in range(hits):
        at = 0.0005 + k * 0.009
        gain = 1 - 0.25 * k
        # 앞머리. 충격파 한 번과 날카로운 잡음.
        width = s.about(0.00045, 0.1)
        x = (s.t - at) / width
        s.add(gain * crack * 2.2 * np.where((x >= 0) & (x < 2), 1 - x, 0))
        s.hiss(at, 1800, 15000, s.about(0.0035), gain * crack * 3.0, 0.0001)
        falls = np.array([0.075, 0.066, 0.052, 0.04, 0.027, 0.016]) * length
        gains = np.array([0.28, 0.72, 1.05, 1.2, 1.0, 0.75]) * body
        for i, (band, fall, level) in enumerate(zip(BANDS, falls, gains)):
            level *= 2 ** (bright * (i - 2.5) * 0.5)
            s.hiss(at, *band, s.about(fall), gain * level * 1.5, 0.0005)
        s.tone(at, s.about(high), low, 0.022, thump_fall, gain * thump * 0.95)
    s.squash(drive)
    if bolt:
        # 노리쇠가 뒤로 갔다가 닫힌다.
        s.metal(s.about(0.022), bolt_pitch, 0.02, bolt * 0.6)
        s.metal(s.about(0.055), bolt_pitch * 0.8, 0.026, bolt)
    s.echo([(0.047, slap), (0.083, slap * 0.7), (0.131, slap * 0.5), (0.21, slap * 0.3)], 150, 3000)
    for band, share, fall in (((60, 300), 0.6, 1.25), ((300, 1200), 0.5, 1.0), ((1200, 4000), 0.16, 0.6)):
        s.hiss(0.012, *band, tail_fall * fall, tail * share, 0.03)
    if rack:
        kind, at = rack
        action(s, kind, at)
    return s.finish()


def action(s, kind, at):
    if kind == "pump":
        s.hiss(at, 500, 5000, 0.035, 0.35, 0.015).metal(at + 0.05, 900, 0.03, 0.38)
        s.hiss(at + 0.13, 500, 5000, 0.03, 0.3, 0.012).metal(at + 0.175, 1150, 0.035, 0.5).wood(at + 0.176, 260, 0.03, 0.3)
    elif kind == "bolt":
        s.metal(at, 1900, 0.02, 0.3).hiss(at + 0.03, 1200, 7000, 0.04, 0.22, 0.02).metal(at + 0.11, 1400, 0.03, 0.42)
        s.hiss(at + 0.22, 1200, 7000, 0.04, 0.2, 0.02).metal(at + 0.29, 1650, 0.03, 0.45).metal(at + 0.36, 2300, 0.02, 0.35)


def hushed(seed, puff=1.0, weight=0.5, bolt=0.9, bolt_pitch=2600, fall=0.03, seconds=0.4):
    """소음기. 터지는 소리 대신 바람 빠지는 소리와 기계음만 남는다."""
    s = Synth(seed, seconds)
    s.hiss(0.0005, 250, 1400, fall, puff * 1.4, 0.001).hiss(0.0005, 1400, 5200, fall * 0.7, puff * 0.9, 0.0015)
    s.hiss(0.004, 4500, 11000, fall * 1.6, puff * 0.25, 0.004)
    s.tone(0.0005, 210, 85, 0.015, 0.035, weight)
    s.squash(1.6)
    s.metal(s.about(0.018), bolt_pitch, 0.016, bolt * 0.45).metal(s.about(0.046), bolt_pitch * 0.78, 0.022, bolt * 0.6)
    s.echo([(0.05, 0.1), (0.09, 0.06)], 200, 1500)
    return s.finish(0.62)


def musket(seed, seconds=1.7, **more):
    """흑색 화약. 앞머리는 무디고 저음과 메아리가 길다."""
    look = dict(crack=0.55, body=1.25, length=2.2, bright=-0.45, thump=1.5, low=38, high=120, thump_fall=0.2, drive=3.6,
                tail=0.5, tail_fall=0.5, slap=0.38, bolt=0)
    look.update(more)
    x = shot(seed, seconds, **look)
    s = Synth(seed + "pan", seconds)
    s.metal(0.0, 2600, 0.012, 0.25).hiss(0.003, 3000, 12000, 0.14, 0.3, 0.02)
    s.out = s.out * 0.5 + x
    return s.finish()


def potato(seed):
    s = Synth(seed, 0.8)
    for ratio, gain in ((1, 1.5), (2.02, 0.7), (3.05, 0.35), (4.1, 0.2)):
        f = s.about(92, 0.02) * ratio
        s.tone(0.001, f * 1.7, f, 0.03, 0.13 / ratio ** 0.5, gain, 0.002)
    s.hiss(0.001, 200, 1500, 0.045, 1.5, 0.001).hiss(0.02, 1500, 9000, 0.12, 0.5, 0.02).squash(2.4)
    s.echo([(0.06, 0.3), (0.12, 0.2), (0.2, 0.12)], 80, 1200)
    return s.finish()


def slime(seed):
    s = Synth(seed, 0.42)
    f = s.about(190, 0.12)
    wobble = 1 + 0.35 * np.sin(2 * np.pi * 27 * s.t) * np.exp(-s.t / 0.09)
    sweep = f * (0.55 + 1.9 * np.exp(-s.t / 0.03) + 0.9 * (1 - np.exp(-s.t / 0.14))) * wobble
    phase = 2 * np.pi * np.cumsum(sweep) / RATE
    s.add((np.sin(phase) + 0.45 * np.sin(2 * phase + 1) + 0.2 * np.sin(3 * phase)) * s.decay(0, 0.085, 0.002))
    grain = np.maximum(0, np.sin(2 * np.pi * 61 * s.t)) ** 3
    s.add(0.35 * s.noise(700, 3800) * grain * s.decay(0, 0.05, 0.002)).squash(1.8)
    return s.finish(0.8)


def air(seed):
    s = Synth(seed, 0.75)
    s.tone(0.0005, 140, 42, 0.03, 0.12, 1.7).hiss(0.0005, 150, 900, 0.07, 1.6, 0.001)
    s.hiss(0.002, 900, 4500, 0.06, 1.1, 0.002).hiss(0.03, 3500, 13000, 0.16, 0.5, 0.03).squash(2.6)
    s.metal(0.09, 1700, 0.03, 0.2).echo([(0.055, 0.25), (0.11, 0.15)], 100, 1500)
    return s.finish()


def popper(seed):
    s = Synth(seed, 1.0)
    s.out[:] = shot(seed, 1.0, crack=1.4, length=0.8, bright=0.35, thump=0.7, bolt=0, tail=0.15)
    for _ in range(46):
        s.hiss(0.05 + s.rng.exponential(0.16), 3000, 13000, 0.004, s.rng.uniform(0.04, 0.22), 0.0005)
    return s.finish()


def dart(seed):
    s = Synth(seed, 0.3)
    f = s.about(330, 0.04)
    s.tone(0.001, f * 1.6, f, 0.012, 0.045, 0.7).tone(0.001, f * 3.4, f * 2.7, 0.01, 0.03, 0.35)
    s.hiss(0.001, 700, 5000, 0.014, 1.1, 0.0008).wood(0.012, 900, 0.02, 0.6).hiss(0.01, 3000, 9000, 0.04, 0.2, 0.01)
    return s.finish(0.7)


SHOTS = {
    # 권총: 짧고 딱 끊긴다
    "p9_standard": lambda n: shot(n, 0.65, length=0.75, bright=0.25, thump=0.9, low=62, high=210, thump_fall=0.06, tail=0.2),
    "p9_silent": lambda n: hushed(n, 0.9, 0.45),
    "p9_revolver": lambda n: shot(n, 1.1, crack=1.3, length=1.35, bright=0.05, thump=1.35, low=46, high=165, thump_fall=0.12,
                                  drive=3.8, tail=0.38, slap=0.34, bolt=0),
    "p9_burst": lambda n: shot(n, 0.5, length=0.62, bright=0.35, thump=0.8, low=70, high=230, thump_fall=0.05, tail=0.14,
                               slap=0.18, bolt=0.45),
    "p9_rapid": lambda n: shot(n, 0.42, crack=0.9, length=0.52, bright=0.45, thump=0.7, low=78, high=240, thump_fall=0.042,
                               tail=0.1, slap=0.13, bolt=0.5, bolt_pitch=2900),
    # 산탄총: 넓고 무겁다
    "s12_pump": lambda n: shot(n, 1.15, crack=0.85, body=1.3, length=1.7, bright=-0.1, thump=1.4, low=42, high=145, thump_fall=0.13,
                               drive=4.0, tail=0.4, slap=0.33, bolt=0, rack=("pump", 0.36)),
    "s12_double": lambda n: shot(n, 1.2, crack=1.0, body=1.45, length=2.0, bright=-0.12, thump=1.6, low=38, high=140, thump_fall=0.16,
                                 drive=4.6, tail=0.48, tail_fall=0.36, slap=0.38, bolt=0, hits=2),
    "s12_slug": lambda n: shot(n, 1.15, crack=1.35, body=1.2, length=1.5, bright=0.02, thump=1.6, low=40, high=170, thump_fall=0.15,
                               drive=4.2, tail=0.42, slap=0.36, bolt=0, rack=("pump", 0.38)),
    "s12_auto": lambda n: shot(n, 0.8, crack=0.9, body=1.25, length=1.25, bright=0.0, thump=1.2, low=48, high=155, thump_fall=0.1,
                               drive=3.8, tail=0.26, bolt=0.6, bolt_pitch=1500),
    "s12_wide": lambda n: shot(n, 1.3, crack=0.7, body=1.5, length=2.1, bright=-0.05, thump=1.35, low=40, high=135, thump_fall=0.14,
                               drive=4.4, tail=0.45, slap=0.36, bolt=0, hits=2, rack=("pump", 0.42)),
    # 기관단총: 가볍고 기계음이 잘 들린다
    "m9_standard": lambda n: shot(n, 0.42, crack=0.9, length=0.6, bright=0.3, thump=0.85, low=66, high=205, thump_fall=0.048,
                                  tail=0.13, slap=0.15, bolt=0.5),
    "m9_rapid": lambda n: shot(n, 0.34, crack=0.85, length=0.44, bright=0.5, thump=0.65, low=80, high=250, thump_fall=0.034,
                               tail=0.08, slap=0.1, bolt=0.55, bolt_pitch=3100),
    "m9_silent": lambda n: hushed(n, 0.8, 0.4, 1.0, 2300, 0.024, 0.32),
    "m9_drum": lambda n: shot(n, 0.42, crack=0.8, length=0.66, bright=0.1, thump=1.0, low=60, high=180, thump_fall=0.052,
                              tail=0.13, slap=0.15, bolt=0.6, bolt_pitch=1700),
    "m9_assault": lambda n: shot(n, 0.5, crack=1.0, length=0.8, bright=0.12, thump=1.05, low=56, high=185, thump_fall=0.062,
                                 drive=3.4, tail=0.18, bolt=0.45, bolt_pitch=1900),
    # 소총: 앞머리가 세고 메아리가 뒤따른다
    "r5_standard": lambda n: shot(n, 0.75, crack=1.3, length=0.95, bright=0.15, thump=1.15, low=52, high=185, thump_fall=0.075,
                                  drive=3.8, tail=0.26, slap=0.26, bolt=0.32),
    "r5_precise": lambda n: shot(n, 0.8, crack=1.5, length=0.85, bright=0.3, thump=1.0, low=54, high=200, thump_fall=0.07,
                                 drive=3.6, tail=0.3, slap=0.3, bolt=0.28, bolt_pitch=2700),
    "r5_short": lambda n: shot(n, 0.6, crack=1.25, body=1.2, length=1.05, bright=0.25, thump=1.0, low=58, high=175, thump_fall=0.065,
                               drive=4.4, tail=0.2, slap=0.22, bolt=0.36),
    "r5_burst": lambda n: shot(n, 0.6, crack=1.3, length=0.75, bright=0.25, thump=1.0, low=58, high=200, thump_fall=0.06,
                               drive=3.7, tail=0.2, slap=0.22, bolt=0.4, bolt_pitch=2500),
    "r5_heavy": lambda n: shot(n, 0.95, crack=1.35, body=1.2, length=1.35, bright=-0.08, thump=1.5, low=44, high=165, thump_fall=0.11,
                               drive=4.4, tail=0.34, slap=0.32, bolt=0.4, bolt_pitch=1500),
    # 지정사수: 갈라지는 소리가 멀리 퍼진다
    "d7_standard": lambda n: shot(n, 1.2, crack=1.6, length=1.15, bright=0.12, thump=1.3, low=46, high=180, thump_fall=0.1,
                                  drive=4.0, tail=0.42, tail_fall=0.36, slap=0.36, bolt=0.32, bolt_pitch=1900),
    "d7_bolt": lambda n: shot(n, 1.5, crack=1.8, length=1.4, bright=0.08, thump=1.5, low=42, high=175, thump_fall=0.13,
                              drive=4.3, tail=0.5, tail_fall=0.42, slap=0.42, bolt=0, rack=("bolt", 0.5)),
    "d7_light": lambda n: shot(n, 0.85, crack=1.4, length=0.85, bright=0.28, thump=1.0, low=56, high=205, thump_fall=0.07,
                               drive=3.6, tail=0.28, slap=0.28, bolt=0.36, bolt_pitch=2500),
    "d7_heavy": lambda n: shot(n, 1.8, crack=1.7, body=1.5, length=2.3, bright=-0.12, thump=2.0, low=33, high=150, thump_fall=0.22,
                               drive=5.2, tail=0.62, tail_fall=0.55, slap=0.46, bolt=0, rack=("bolt", 0.62)),
    "d7_silent": lambda n: hushed(n, 1.1, 0.8, 0.7, 1900, 0.045, 0.5),
    # 화승총: 흑색 화약
    "ml_standard": lambda n: musket(n),
    "ml_twin": lambda n: musket(n, 1.5, length=1.8, thump=1.3, tail=0.42),
    "ml_long": lambda n: musket(n, 1.9, crack=0.95, length=2.0, bright=-0.25, tail=0.58, tail_fall=0.58),
    "ml_blunderbuss": lambda n: musket(n, 1.6, body=1.6, length=2.6, bright=-0.2, hits=2, drive=4.8),
    "ml_siege": lambda n: musket(n, 2.4, body=1.7, length=3.4, bright=-0.6, thump=2.3, low=29, high=95, thump_fall=0.36, drive=5.4,
                                 tail=0.75, tail_fall=0.75, slap=0.5),
    # 예능
    "fun_potato": potato, "fun_slime": slime, "fun_air": air, "fun_popper": popper, "fun_dart": dart,
}


def part(seconds, build, level=0.7, loop=False):
    def make(seed):
        s = Synth(seed, seconds)
        build(s)
        if loop:
            return s.out / np.abs(s.out).max() * level
        return s.finish(level)
    return make


def slide(s, start, gain=0.4, fall=0.05, low=1200, high=7000):
    return s.hiss(start, low, high, fall, gain, fall * 0.5)


def shells(s):
    for i in range(6):
        s.metal(0.02 + i * 0.045 + s.rng.uniform(0, 0.03), s.about(3600, 0.2), 0.05, s.rng.uniform(0.2, 0.5), 4)


def pour(s):
    grain = np.clip(s.noise(20, 90), 0, 3)
    s.add(0.12 * s.noise(2500, 11000) * grain * np.sin(np.pi * np.clip(s.t / 0.42, 0, 1)) ** 0.7)


def boom(s):
    s.hiss(0.001, 40, 260, 0.26, 2.0).hiss(0.001, 260, 1400, 0.13, 1.7).hiss(0.001, 1400, 9000, 0.045, 1.4)
    s.tone(0.001, 110, 30, 0.05, 0.3, 2.2).squash(4.5)
    s.echo([(0.09, 0.3), (0.19, 0.2), (0.33, 0.13)], 60, 900)
    s.hiss(0.03, 60, 700, 0.5, 0.35, 0.05)


PARTS = {
    "mag_out": part(0.24, lambda s: slide(s.metal(0.004, 2100, 0.018, 0.6), 0.03, 0.5, 0.035).wood(0.1, 420, 0.03, 0.35)),
    "mag_in": part(0.26, lambda s: slide(s, 0.0, 0.35, 0.03).metal(0.07, 1300, 0.028, 0.9).wood(0.071, 300, 0.035, 0.6)),
    "slide": part(0.26, lambda s: slide(s.metal(0.003, 2700, 0.014, 0.45), 0.012, 0.4, 0.025).metal(0.085, 1900, 0.03, 0.95)),
    "bolt": part(0.36, lambda s: slide(slide(s.metal(0.003, 1700, 0.02, 0.5), 0.015, 0.45, 0.035).metal(0.09, 1300, 0.025, 0.6),
                                       0.13, 0.4, 0.03).metal(0.19, 1500, 0.035, 1.0).wood(0.19, 260, 0.03, 0.4)),
    "cylinder_open": part(0.24, lambda s: s.metal(0.003, 2500, 0.018, 0.7).metal(0.055, 1600, 0.04, 0.8)),
    "shells_drop": part(0.55, shells, 0.5),
    "rounds_in": part(0.34, lambda s: [s.metal(0.01 + i * 0.08, s.about(2300), 0.016, 0.6) for i in range(3)]),
    "cylinder_close": part(0.26, lambda s: slide(s, 0.0, 0.2, 0.03).metal(0.05, 1500, 0.03, 1.0).metal(0.085, 2900, 0.015, 0.4)),
    "shell_in": part(0.2, lambda s: s.wood(0.003, 520, 0.02, 0.5).hiss(0.01, 700, 4500, 0.03, 0.4, 0.012).metal(0.075, 1900, 0.018, 0.7)),
    "break_open": part(0.3, lambda s: s.metal(0.003, 1500, 0.025, 0.7).wood(0.08, 210, 0.05, 0.9).metal(0.082, 1000, 0.04, 0.5)),
    "break_close": part(0.28, lambda s: s.metal(0.012, 1150, 0.045, 1.0).wood(0.012, 190, 0.05, 0.9)),
    "powder": part(0.45, pour, 0.4),
    "ram": part(0.32, lambda s: slide(s, 0.0, 0.5, 0.06, 500, 3500).wood(0.14, 340, 0.045, 1.0).metal(0.141, 1700, 0.02, 0.3)),
    "cock": part(0.2, lambda s: s.metal(0.003, 1400, 0.02, 0.5).metal(0.06, 1900, 0.025, 1.0).wood(0.06, 480, 0.02, 0.4)),
    "stuff": part(0.3, lambda s: slide(s, 0.0, 0.8, 0.07, 300, 2600).wood(0.13, 230, 0.04, 0.8)),
    "snap": part(0.18, lambda s: s.wood(0.003, 700, 0.02, 0.8).wood(0.05, 980, 0.018, 0.9)),
    "casing": part(0.34, lambda s: s.metal(0.002, 4300, 0.035, 1.0, 5).metal(0.075, 4700, 0.028, 0.5, 5)
                   .metal(0.128, 5000, 0.022, 0.28, 4).metal(0.17, 5200, 0.02, 0.16, 4), 0.5),
    "casing_shell": part(0.3, lambda s: s.wood(0.002, 1250, 0.022, 0.9).metal(0.003, 2600, 0.016, 0.35, 4)
                         .wood(0.09, 1400, 0.018, 0.45).wood(0.15, 1550, 0.014, 0.22), 0.5),
    "last": part(0.1, lambda s: s.metal(0.001, 3600, 0.02, 0.9, 4), 0.4),
    "dry": part(0.12, lambda s: s.metal(0.002, 2900, 0.01, 0.8).wood(0.002, 800, 0.012, 0.3), 0.5),
    "gear": part(0.2, lambda s: slide(s, 0.0, 0.5, 0.05, 500, 3500).metal(0.05, 2300, 0.015, 0.25), 0.35),
    "hit": part(0.09, lambda s: s.hiss(0.0005, 900, 4200, 0.009, 1.4, 0.0003).tone(0.0005, 900, 420, 0.006, 0.014, 0.9), 0.7),
    "head": part(0.3, lambda s: s.hiss(0.0005, 1800, 9000, 0.006, 1.2, 0.0002).metal(0.001, 2350, 0.07, 1.0, 5)
                 .tone(0.0005, 520, 190, 0.01, 0.03, 0.8), 0.75),
    "kill": part(0.42, lambda s: s.tone(0.0005, 190, 52, 0.03, 0.11, 1.7).hiss(0.0005, 300, 2400, 0.03, 1.4)
                 .metal(0.004, 1250, 0.09, 0.55, 5).squash(2.2), 0.85),
    "ricochet": part(0.45, lambda s: s.metal(0.0005, 2600, 0.03, 0.8).tone(0.003, 3900, 1500, 0.16, 0.12, 0.5, 0.004)
                     .tone(0.003, 5700, 2300, 0.14, 0.08, 0.25, 0.004), 0.6),
    "toss": part(0.28, lambda s: s.hiss(0.0, 350, 2600, 0.06, 1.0, 0.03), 0.4),
    "clank": part(0.25, lambda s: s.metal(0.001, 1250, 0.05, 1.0).wood(0.001, 420, 0.02, 0.4), 0.6),
    "squish": part(0.2, lambda s: s.tone(0.001, 150, 420, 0.05, 0.04, 0.9, 0.003).hiss(0.001, 600, 3200, 0.02, 0.8, 0.003), 0.5),
    "pop": part(0.3, lambda s: s.tone(0.0005, 420, 95, 0.012, 0.05, 1.3).hiss(0.0005, 500, 5000, 0.018, 1.5, 0.0004), 0.8),
    "explosion": part(1.5, boom, 0.95),
}


def heart(s):
    for at, gain in ((0.0, 1.0), (0.19, 0.75), (0.62, 0.9), (0.8, 0.65)):
        s.tone(at, 95, 44, 0.03, 0.075, gain * 1.6, 0.004).hiss(at, 60, 260, 0.03, gain * 0.9, 0.003)
    s.squash(1.8).rush(0.02, 0.55, 500, 2600, 0.22)


def ringing(s):
    for f, gain in ((3150, 0.5), (3168, 0.35), (6290, 0.12)):
        s.add(gain * np.sin(2 * np.pi * f * s.t) * np.clip(s.t / 0.02, 0, 1) * np.exp(-s.t / 0.9))
    s.hiss(0, 90, 420, 0.5, 0.5, 0.05)


def bang(s):
    s.out[:] = shot(f"bang{s.rng.integers(9)}", s.n / RATE, crack=2.0, body=1.0, length=1.1, bright=0.4, thump=1.2, bolt=0,
                    drive=5, tail=0.35, slap=0.4)
    s.metal(0.002, 2900, 0.12, 0.35)


def confetti(s):
    s.tone(0.0005, 520, 130, 0.012, 0.05, 1.0).hiss(0.0005, 700, 6000, 0.02, 1.4, 0.0004)
    s.crumbs(0.05, 40, 0.2, 5200, 0.35, 0.004)


def barricade(s):
    s.rush(0.0, 0.09, 700, 300, 0.7).metal(0.085, 310, 0.17, 1.2, 8).metal(0.088, 830, 0.1, 0.8, 8)
    s.tone(0.085, 120, 48, 0.02, 0.1, 1.7).squash(2.4)
    s.metal(0.17, 1500, 0.03, 0.35).metal(0.23, 1750, 0.025, 0.25).echo([(0.07, 0.2), (0.13, 0.12)], 150, 2500)


def pad(s):
    for f, gain in ((70, 1.3), (143, 0.8), (229, 0.45)):
        wobble = 1 + 0.12 * np.sin(2 * np.pi * 21 * s.t) * np.exp(-s.t / 0.15)
        s.add(gain * np.sin(2 * np.pi * np.cumsum(f * wobble * (1 + 0.9 * s.t / 0.3)) / RATE) * s.decay(0, 0.11, 0.002))
    s.metal(0.001, 620, 0.06, 0.8).rush(0.02, 0.3, 500, 3800, 1.0).squash(1.8)


def smoke(s):
    s.metal(0.0, 2400, 0.02, 0.5).tone(0.0, 210, 80, 0.02, 0.05, 0.8)
    swell = np.clip(s.t / 0.05, 0, 1) * np.exp(-np.maximum(s.t - 0.35, 0) / 0.4)
    s.add(0.30 * s.noise(1300, 7500) * swell * (1 + 0.25 * s.noise(4, 18))).add(0.2 * s.noise(200, 900) * swell)


def beep(s, f, at=0.0, long=0.05, gain=0.6):
    edge = np.clip((s.t - at) / 0.003, 0, 1) * np.clip((at + long - s.t) / 0.012, 0, 1)
    return s.add(gain * (np.sin(2 * np.pi * f * s.t) + 0.3 * np.sin(2 * np.pi * 3 * f * s.t)) * edge)


def radar(s):
    s.tone(0.0, 1180, 1120, 0.05, 0.11, 0.8, 0.002).tone(0.0, 2350, 2240, 0.05, 0.05, 0.25, 0.002)
    s.echo([(0.13, 0.45), (0.26, 0.2)], 400, 2500)


def revive(s):
    s.rush(0.0, 0.3, 250, 2400, 0.7).tone(0.27, 130, 55, 0.02, 0.12, 1.6).metal(0.27, 1100, 0.05, 0.5)
    s.brass(0.27, 146.8, 0.5, 0.35).brass(0.27, 220, 0.5, 0.3).squash(1.6)


def avenge(s):
    s.tone(0.0, 110, 36, 0.04, 0.3, 1.7).metal(0.002, 480, 0.2, 0.7, 8).brass(0.0, 55, 0.8, 0.6, 0.01, 12)
    s.brass(0.0, 82.4, 0.8, 0.35, 0.01).squash(2.6)


def lift(s):
    sweep = 90 + 330 * np.clip(s.t / 0.45, 0, 1) ** 1.6
    phase = 2 * np.pi * np.cumsum(sweep * (1 + 0.04 * np.sin(2 * np.pi * 17 * s.t))) / RATE
    s.add((np.sin(phase) + 0.5 * np.sin(2.01 * phase)) * np.clip(s.t / 0.03, 0, 1) * np.exp(-np.maximum(s.t - 0.3, 0) / 0.08) * 0.8)
    s.tone(0.0, 160, 60, 0.02, 0.06, 1.2).rush(0.05, 0.4, 400, 2200, 0.4)


def horn(s, notes, long=0.42):
    for at, f in notes:
        s.brass(at, f, long, 0.55).brass(at, f / 2, long, 0.45).tone(at, 120, 50, 0.02, 0.07, 0.9)
    s.squash(1.7).echo([(0.08, 0.22), (0.17, 0.12)], 120, 2500)


def alarm(s):
    for k, f in enumerate((185, 147, 185, 147)):
        s.brass(k * 0.27, f, 0.3, 0.6, 0.03).brass(k * 0.27, f * 1.5, 0.3, 0.2, 0.03)
    s.buzz(0.0, 1.3, 0.35).tone(0.0, 80, 38, 0.05, 0.4, 1.0).squash(1.8)


def hum(s):
    """이음매 없이 되풀이되는 자기장 소리. 음은 모두 1초에 딱 떨어지는 진동수만 쓴다."""
    for f, gain in ((50, 0.9), (100, 0.7), (150, 0.3), (200, 0.35), (301, 0.12), (400, 0.12)):
        s.add(gain * np.sin(2 * np.pi * f * s.t) * (1 + 0.3 * np.sin(2 * np.pi * 3 * s.t + f)))
    for _ in range(9):
        at = s.rng.uniform(0.1, s.n / RATE - 0.4)
        s.buzz(at, s.rng.uniform(0.05, 0.25), s.rng.uniform(0.25, 0.7), 100)


def flick(s, at, gain=1.0):
    return s.hiss(at, 1800, 9000, 0.012, gain, 0.006).wood(at + 0.018, 900, 0.01, gain * 0.5)


# 증강, 몸, 알림.
FX = {
    "dash": part(0.36, lambda s: s.rush(0.0, 0.26, 420, 3200, 1.3).tone(0.0, 150, 70, 0.02, 0.05, 0.7), 0.7),
    "jump": part(0.3, lambda s: s.rush(0.0, 0.2, 700, 2600, 1.0).tone(0.0, 110, 230, 0.05, 0.05, 0.8, 0.004), 0.6),
    "kick": part(0.24, lambda s: s.wood(0.0005, 240, 0.03, 1.2).hiss(0.0005, 300, 3500, 0.02, 1.3).crumbs(0.02, 8, 0.03, 2600, 0.3), 0.65),
    "deny": part(0.12, lambda s: s.wood(0.0005, 330, 0.014, 0.9).wood(0.055, 270, 0.014, 0.8), 0.45),
    "barricade": part(0.6, barricade, 0.9),
    "pad_set": part(0.32, lambda s: s.metal(0.001, 720, 0.05, 1.0).tone(0.001, 140, 65, 0.02, 0.05, 1.1).metal(0.11, 1600, 0.025, 0.5), 0.7),
    "pad": part(0.5, pad, 0.85),
    "smoke": part(1.4, smoke, 0.75),
    "bang": part(1.2, bang, 0.95),
    "ringing": part(2.6, ringing, 0.6),
    "confetti": part(0.9, confetti, 0.75),
    "decoy": part(0.3, lambda s: beep(beep(s, 880, 0.0), 1320, 0.09, 0.08), 0.5),
    "radar": part(0.6, radar, 0.5),
    "cloak": part(0.4, lambda s: s.rush(0.0, 0.34, 2600, 380, 1.0), 0.4),
    "slam": part(0.45, lambda s: s.tone(0.0005, 130, 38, 0.03, 0.12, 2.0).hiss(0.0005, 150, 1800, 0.05, 1.6).squash(2.5)
                 .crumbs(0.03, 22, 0.08, 1500, 0.6), 0.9),
    "mirror": part(0.6, lambda s: s.metal(0.0005, 1650, 0.11, 1.2, 8).hiss(0.0005, 2500, 12000, 0.008, 1.3, 0.0002)
                   .tone(0.004, 1900, 4300, 0.08, 0.1, 0.45).crumbs(0.03, 16, 0.09, 6200, 0.35, 0.005), 0.85),
    "arc": part(0.45, lambda s: s.hiss(0.0005, 1500, 14000, 0.005, 1.6, 0.0002).buzz(0.002, 0.4, 1.6).tone(0.0005, 240, 90, 0.02, 0.04, 0.6), 0.75),
    "shock": part(0.3, lambda s: s.buzz(0.0, 0.26, 1.5, 100).tone(0.0, 100, 100, 1, 0.06, 0.5), 0.6),
    "lift": part(0.6, lift, 0.6),
    "flag": part(0.3, lambda s: beep(beep(s, 660, 0.0, 0.07), 990, 0.0, 0.07, 0.25), 0.5),
    "revive": part(1.0, revive, 0.85),
    "avenge": part(1.3, avenge, 0.9),
    "heart": part(1.1, heart, 0.8),
    # 몸
    "hurt": part(0.2, lambda s: s.tone(0.0005, 170, 72, 0.012, 0.035, 1.5).hiss(0.0005, 250, 2200, 0.018, 1.4)
                 .hiss(0.02, 900, 4500, 0.03, 0.35, 0.01), 0.75),
    "fall": part(0.85, lambda s: s.rush(0.0, 0.16, 1500, 500, 0.5).tone(0.17, 120, 46, 0.02, 0.09, 1.7).hiss(0.17, 120, 1300, 0.05, 1.4)
                 .metal(0.2, 1300, 0.04, 0.5).tone(0.33, 95, 48, 0.02, 0.05, 0.8).metal(0.37, 1750, 0.03, 0.4)
                 .metal(0.46, 2050, 0.025, 0.25), 0.85),
    "land": part(0.25, lambda s: s.tone(0.0005, 120, 52, 0.015, 0.05, 1.5).hiss(0.0005, 200, 2000, 0.025, 1.2)
                 .hiss(0.05, 700, 4000, 0.03, 0.4, 0.015), 0.7),
    # 알림
    "click": part(0.07, lambda s: s.metal(0.0005, 2600, 0.007, 0.8, 4).wood(0.0005, 700, 0.01, 0.6), 0.35),
    "cards": part(0.42, lambda s: flick(flick(flick(s, 0.0), 0.09), 0.18, 1.2).tone(0.2, 150, 70, 0.02, 0.04, 0.6), 0.6),
    "pick": part(0.35, lambda s: s.wood(0.0005, 260, 0.035, 1.2).tone(0.0005, 140, 58, 0.02, 0.06, 1.3).metal(0.012, 1900, 0.05, 0.4), 0.7),
    "tick": part(0.12, lambda s: s.metal(0.0005, 1900, 0.016, 0.8, 5).wood(0.0005, 620, 0.018, 0.8), 0.5),
    "start": part(1.0, lambda s: horn(s, [(0.0, 146.8), (0.13, 220)], 0.55), 0.75),
    "alarm": part(1.5, alarm, 0.75),
    "win": part(1.2, lambda s: horn(s, [(0.0, 146.8), (0.14, 185), (0.28, 220)], 0.6), 0.7),
    "lose": part(1.2, lambda s: horn(s, [(0.0, 146.8), (0.2, 116.5)], 0.65), 0.65),
    "hum": part(4.0, hum, 0.6, True),
}


def step(seconds=0.24, thump=0.8, low=62, grit=0.5, band=(500, 3500), scuff=0.4, extra=None, level=0.7):
    """군화 한 걸음. 뒤꿈치가 닿고 앞코가 끌린다."""
    def build(s):
        toe = s.about(0.055, 0.2)
        s.tone(0.0005, s.about(low * 2.1), low, 0.012, 0.028, thump * 1.4).hiss(0.0005, *band, 0.011, grit * 1.6, 0.0008)
        s.tone(toe, s.about(low * 1.7), low, 0.01, 0.02, thump * 0.5).hiss(toe, *band, 0.024, scuff, 0.008)
        if extra:
            extra(s, toe)
    return part(seconds, build, level)


GROUND = {
    "stone": step(extra=lambda s, toe: s.wood(0.0005, 430, 0.012, 0.35)),
    "metal": step(0.4, 0.7, 70, 0.4, (900, 5000), 0.25, lambda s, toe: s.metal(0.001, 380, 0.09, 0.6, 7).metal(toe, 610, 0.05, 0.25)),
    "wood": step(0.26, 0.9, 78, 0.35, (400, 2600), 0.25, lambda s, toe: s.wood(0.0005, 175, 0.045, 1.1).wood(toe, 235, 0.03, 0.5)),
    "glass": step(0.28, 0.5, 70, 0.5, (1200, 7000), 0.4, lambda s, toe: s.crumbs(0.002, 9, 0.03, 5200, 0.35)),
    "grit": step(0.28, 0.6, 58, 0.6, (900, 6000), 0.8, lambda s, toe: s.crumbs(0.0, 26, 0.045, 2600, 0.5, 0.004)),
    "cloth": step(0.24, 0.9, 55, 0.25, (200, 1400), 0.35, level=0.55),
}

IMPACTS = {
    "stone": part(0.3, lambda s: s.hiss(0.0003, 1500, 12000, 0.006, 1.7, 0.0002).wood(0.0005, 620, 0.018, 0.8).tone(0.0005, 260, 110, 0.01, 0.02, 0.8)
                  .crumbs(0.012, 16, 0.045, 3200, 0.4)),
    "metal": part(0.5, lambda s: s.hiss(0.0003, 2500, 13000, 0.004, 1.4, 0.0002).metal(0.0005, s.about(1500, 0.15), 0.1, 1.2, 8)
                  .tone(0.003, 3300, 1900, 0.1, 0.05, 0.25)),
    "wood": part(0.28, lambda s: s.wood(0.0004, 340, 0.035, 1.5).hiss(0.0003, 900, 6000, 0.008, 1.3, 0.0003).crumbs(0.008, 9, 0.03, 1900, 0.4)),
    "glass": part(0.6, lambda s: [s.hiss(0.0003, 3000, 14000, 0.01, 1.5, 0.0002).crumbs(0.004, 22, 0.08, 6500, 0.35, 0.004)]
                  + [s.metal(0.003 + s.rng.exponential(0.09), s.about(4600, 0.3), 0.03, s.rng.uniform(0.1, 0.45), 4) for _ in range(9)]),
    "grit": part(0.32, lambda s: s.tone(0.0005, 190, 70, 0.012, 0.03, 1.2).hiss(0.0004, 400, 3800, 0.018, 1.4, 0.0006)
                 .crumbs(0.01, 30, 0.06, 2300, 0.45)),
    "cloth": part(0.2, lambda s: s.tone(0.0005, 170, 75, 0.012, 0.03, 1.2).hiss(0.0004, 250, 1700, 0.02, 1.3, 0.001), 0.6),
}

# 바닐라 블록 소리 이름에 든 말로 재질을 가른다. 위에서부터 먼저 맞는 것을 쓴다.
FAMILIES = (
    ("cloth", "wool moss carpet snow sponge slime honey cobweb straw sculk soul wart shroomlight resin mud petals litter ghast frogspawn"),
    ("wood", "wood bamboo ladder scaffolding shelf bookshelf sign stem heart"),
    ("metal", "anvil chain copper iron metal lantern heavy_core netherite_block spawner vault lodestone"),
    ("glass", "glass amethyst ice icicle froglight crystal candle pot"),
    ("grit", "grass gravel sand dirt roots vine vines leaves azalea dripleaf nylium sprouts sapling blossom fungus coral_block"),
)
BLOCKS = """amethyst_block amethyst_cluster ancient_debris anvil azalea azalea_leaves bamboo bamboo_wood
bamboo_wood_hanging_sign basalt big_dripleaf bone_block calcite candle cave_vines chain cherry_leaves cherry_sapling
cherry_wood cherry_wood_hanging_sign chiseled_bookshelf cobweb copper copper_bulb copper_grate coral_block
creaking_heart decorated_pot deepslate deepslate_bricks deepslate_tiles dripstone_block flowering_azalea froglight
fungus gilded_blackstone glass grass gravel hanging_roots hanging_sign heavy_core honey_block iron ladder lantern
leaf_litter lodestone mangrove_roots metal moss moss_carpet mud mud_bricks muddy_mangrove_roots nether_bricks
nether_gold_ore nether_ore nether_sprouts nether_wood nether_wood_hanging_sign netherite_block netherrack nylium
packed_mud pink_petals pointed_dripstone polished_deepslate polished_tuff powder_snow resin resin_bricks rooted_dirt
roots sand scaffolding sculk shelf shroomlight slime_block small_dripleaf snow soul_sand soul_soil spawner sponge
spore_blossom stem stone suspicious_gravel suspicious_sand trial_spawner tuff tuff_bricks vault vine wart_block
weeping_vines wet_grass wood wool""".split()


def family(block):
    if block.endswith("bricks"):
        return "stone"
    words = block.split("_")
    return next((name for name, keys in FAMILIES if any(k == block or k in words for k in keys.split())), "stone")


def vanilla():
    """바닐라 소리 이름을 우리 소리로 돌린다."""
    def ours(name, **more):
        return {"replace": True, "sounds": [{"name": f"zbs:{name}_{i}", **more} for i in range(TAKES)]}
    events = {}
    for block in BLOCKS:
        kind = family(block)
        events[f"block.{block}.step"] = ours(f"step/{kind}")
        events[f"block.{block}.fall"] = ours(f"step/{kind}")
        events[f"block.{block}.hit"] = ours(f"impact/{kind}")
    for name in ("small_fall", "big_fall"):
        events[f"entity.player.{name}"] = ours("fx/land")
    return events


def encode(job):
    name, samples = job
    path = ASSETS / f"sounds/{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory() as folder:
        raw = f"{folder}/x.wav"
        with wave.open(raw, "wb") as out:
            out.setnchannels(1)
            out.setsampwidth(2)
            out.setframerate(RATE)
            out.writeframes((samples * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", raw, "-map_metadata", "-1", "-fflags", "+bitexact",
                        "-flags:a", "+bitexact", "-c:a", "libvorbis", "-q:a", "4", str(path)], check=True)


def main() -> None:
    jobs, events = [], {}
    for group, table in (("gun", SHOTS), ("part", PARTS), ("fx", FX), ("step", GROUND), ("impact", IMPACTS)):
        for name, make in table.items():
            takes = [f"{group}/{name}_{i}" for i in range(TAKES)]
            jobs += [(take, make(take)) for take in takes]
            events[f"{group}.{name}"] = {"sounds": [f"zbs:{take}" for take in takes]}
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(encode, jobs))
    (ASSETS / "sounds.json").write_text(json.dumps(events, indent=1) + "\n")
    swapped = ASSETS.parent / "minecraft/sounds.json"
    swapped.parent.mkdir(exist_ok=True)
    swapped.write_text(json.dumps(vanilla(), indent=1) + "\n")
    print(f"소리 {len(jobs)}개 → {ASSETS / 'sounds'}")
    if len(sys.argv) > 1:
        report(dict(jobs), sys.argv[1])


def report(samples, target):
    """귀 대신 눈으로 견주는 표. 앞머리가 치솟는 시간, 길이, 밝기, 저음 비율."""
    from PIL import Image, ImageDraw
    names = [f"gun/{n}_0" for n in SHOTS]
    sheet = Image.new("RGB", (5 * 380, 7 * 190), "#1E1C21")
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        x = samples[name]
        spectrum = np.abs(np.fft.rfft(x)) ** 2
        f = np.fft.rfftfreq(len(x), 1 / RATE)
        total = spectrum.sum()
        power = np.cumsum(x ** 2) / (x ** 2).sum()
        line = "%-15s 치솟음 %4.1fms  90%%까지 %4.0fms  중심 %5.0fHz  120Hz 아래 %2.0f%%  크기 %5.1fdB" % (
            name[4:-2], np.argmax(np.abs(x) > 0.5) / RATE * 1000, np.argmax(power > 0.9) / RATE * 1000,
            (f * spectrum).sum() / total, 100 * spectrum[f < 120].sum() / total,
            10 * np.log10(np.mean(x[:int(0.15 * RATE)] ** 2)))
        print(line)
        # 스펙트로그램
        step, size = 256, 1024
        frames = np.lib.stride_tricks.sliding_window_view(np.pad(x, (0, size)), size)[::step] * np.hanning(size)
        db = 20 * np.log10(np.abs(np.fft.rfft(frames, axis=1)) + 1e-4)
        grey = np.clip((db + 40) / 80, 0, 1)[:, :300].T[::-1]
        picture = Image.fromarray((grey * 255).astype("uint8")).resize((int(len(frames) * 1.9), 160))
        ox, oy = i % 5 * 380 + 6, i // 5 * 190 + 22
        sheet.paste(picture.crop((0, 0, min(picture.width, 368), 160)), (ox, oy))
        draw.text((ox, oy - 16), name[4:-2], fill="#E7B62B")
    sheet.save(target)


if __name__ == "__main__":
    main()
