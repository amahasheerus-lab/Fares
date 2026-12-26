"""يولّد المقاطع المحلية من content/voice.csv بنموذج Piper ar_JO-clartts-medium (بيانات CC BY 4.0).

pip install piper-tts faster-whisper numpy
python3 tools/voice_build.py MODEL.onnx OUT_DIR [REGEX]

النطق من tools/voice_phonemes.py لا من محلل النص. الاسم أو الكلمة أو المقطع المفرد يُولَّد بعد جملة
حاملة ثم يُقص عند الوقفة، لأن النموذج مدرَّب على جمل ويبتلع الكلمة المنعزلة. نجرب عدة محاولات ونفضّل
ما يتعرف عليه Whisper-small، ونقيس الحركة في المقاطع بترددات الحنجرة. هذا فرز آلي فقط:
كل مقطع يبقى بانتظار سماع بشري. السجل يُكتب في OUT_DIR/log-*.csv.
"""
import csv
import os
import re
import subprocess
import sys
import wave
from itertools import islice
from pathlib import Path

import numpy as np
import onnxruntime
from faster_whisper import WhisperModel
from piper_tts import PiperVoice, SynthesisConfig

from voice_phonemes import phonemes

root = Path(__file__).resolve().parents[1]
CARRIERS = {
    "name": ["hˈaːðaː ħˈarf", "ʔˈismuhu", "ʔˈunðu.r ʔˈilaː alħˈarf"],
    "syl": ["ʔˈismaʕ", "nˈaqra.ʔu hˈunaː", "hˈaːðaː sˈa.ut"],
    "word": ["ʔˈunðu.r ʔˈilaː alħˈarf", "hˈaːðihi", "ʔˈismaʕ alkˈalima"],
}
TRIES = int(os.environ.get("TRIES", "3"))
SINGLE = ("name_", "syl_", "word_", "long_", "fa_short", "fa_long", "fares")
MARKS = "[\u064b-\u0652]"


def bare(s):
    s = re.sub(r"[^\u0621-\u064a ]", "", re.sub(MARKS, "", s))
    return re.sub("[إأآٱ]", "ا", s).replace("ة", "ه").replace("ى", "ي").strip()


class Studio:
    def __init__(self, model):
        self.voice = PiperVoice.load(model)
        self.rate = self.voice.config.sample_rate
        self.ear = WhisperModel("small", device="cpu", compute_type="int8", cpu_threads=int(os.environ.get("THREADS", "2")))
        self.lead = self.trim(self.synth("ʔˈunðu.r ʔˈilaː alħˈarf.", 1.15))

    def synth(self, p, slow):
        config = SynthesisConfig(noise_scale=0.4, noise_w_scale=0.2, length_scale=slow)
        a = self.voice.phoneme_ids_to_audio(self.voice.phonemes_to_ids(list(p)), config)
        return np.asarray(a[0] if isinstance(a, tuple) else a, dtype=np.float64).ravel()

    def quiet(self, x):
        n = self.rate // 100
        e = np.array([np.sqrt(np.mean(x[i:i + n] ** 2)) for i in range(0, len(x) - n, n)])
        return e < e.max() * 0.03

    def runs(self, x):
        """[(بداية، نهاية)] للأجزاء المسموعة بوحدة 10 مللي ثانية."""
        q, out = self.quiet(x), []
        for i, silent in enumerate(q):
            if silent:
                continue
            if out and i - out[-1][1] <= 5:
                out[-1][1] = i + 1
            else:
                out.append([i, i + 1])
        return out

    def trim(self, x):
        r = self.runs(x)
        n = self.rate // 100
        x = x[max(0, r[0][0] * n - 5 * n):r[-1][1] * n + 9 * n].copy()
        x[:n] *= np.linspace(0, 1, n)
        x[-4 * n:] *= np.linspace(1, 0, 4 * n)
        return x

    def after(self, carrier, p, slow):
        """ما بعد وقفة الجملة الحاملة، أو قائمة فارغة إن لم تظهر وقفة واضحة."""
        base = self.runs(self.synth(carrier + ",", slow))
        want = base[-1][1] - base[0][0]
        x = self.synth(f"{carrier}, {p}", slow)
        r = self.runs(x)
        gaps = [(abs(r[i][1] - r[0][0] - want), i) for i in range(len(r) - 1) if r[i + 1][0] - r[i][1] >= 8]
        if not gaps or min(gaps)[0] > 0.35 * want + 8:
            return []
        i = min(gaps)[1] + 1
        n = self.rate // 100
        cut = lambda k: self.trim(x[(r[k - 1][1] + r[k][0]) // 2 * n:])
        # قد يسبق الكلمة نفَس معزول ليس منها، فنعرض النسختين والسمع الآلي يفصل بينهما.
        breath = i < len(r) - 1 and r[i][1] - r[i][0] <= 18
        return [cut(i + 1), cut(i)] if breath else [cut(i)]

    def before(self, carrier, p, slow):
        """الكلمة في أول الجملة قبل الوقفة: بداية أنظف حين يسبق الحرف الأول نفَس."""
        x = self.synth(f"{p.rstrip('.')}, {carrier}.", slow)
        r = self.runs(x)
        gaps = [(r[i + 1][0] - r[i][1], i) for i in range(len(r) - 1) if r[i][1] - r[0][0] <= 110]
        if not gaps or max(gaps)[0] < 9:
            return []
        i = max(gaps)[1]
        return [self.trim(x[:(r[i][1] + r[i + 1][0]) // 2 * (self.rate // 100)])]

    def level(self, x):
        active = x[np.abs(x) > 0.02 * np.abs(x).max()]
        x = x * (0.11 / np.sqrt(np.mean(active**2)))
        return x * min(1, 0.89 / np.abs(x).max())

    def hear(self, x, lead=True):
        gap = np.zeros(int(0.28 * self.rate))
        x = np.concatenate([gap, *([self.level(self.lead), gap] if lead else []), self.level(x), gap, gap])
        y = np.interp(np.arange(0, len(x), self.rate / 16000), np.arange(len(x)), x).astype(np.float32)
        s, _ = self.ear.transcribe(y, language="ar", beam_size=3, condition_on_previous_text=False, without_timestamps=True)
        t = bare("".join(k.text for k in s))
        return t.split("الحرف", 1)[1].strip() if lead and "الحرف" in t else t

    def vowel(self, x):
        """أعلى ترددين رنانين في منتصف الحركة بالتنبؤ الخطي."""
        y = np.interp(np.arange(0, len(x), self.rate / 10000), np.arange(len(x)), x)
        e = np.convolve(y**2, np.ones(250), "same")
        c = int(np.argmax(e))
        f = y[max(0, c - 150):c + 150]
        f = np.append(f[0], f[1:] - 0.95 * f[:-1]) * np.hamming(len(f))
        r = np.correlate(f, f, "full")[len(f) - 1:len(f) + 12]
        m = np.array([[r[abs(i - j)] for j in range(12)] for i in range(12)]) + np.eye(12) * r[0] * 1e-6
        roots = np.roots(np.append(1, -np.linalg.solve(m, r[1:13])))
        roots = roots[(roots.imag > 0) & (np.abs(roots) > 0.8)]
        hz = sorted(h for h in np.angle(roots) * 10000 / 2 / np.pi if 200 < h < 3800)
        return (hz + [0, 0])[:2]


def right_vowel(want, f1, f2):
    return {"a": f1 > 480, "i": f1 < 520 and f2 > 1500, "u": f1 < 560 and f2 < 1400}[want]


def accepts(key, text, heard):
    w, h = bare(text).replace(" ", ""), heard.replace(" ", "")
    if key.startswith("name_"):
        return h in {w, w.rstrip("ء"), "ال" + w, *([w[0]] if len(w) == 3 and w.endswith("اء") else [])}
    if key.startswith("syl_") or key in ("fa_short", "fa_long"):
        return bool(h) and h[0] == w[0] and len(h) <= 3
    return h == w


def takes(studio, key, text):
    p = phonemes(key, text)
    kind = key.split("_")[0]
    single = kind == "syl" or key in ("fa_short", "fa_long")
    carriers = CARRIERS["syl" if single else kind if kind in CARRIERS else "word"]
    for slow in (1.3, 1.15, 1.45, 1.22, 1.38, 1.05):
        for c in carriers:
            cuts = studio.after(c, p, slow)
            # المقطع المفرد نفَس واحد، فالجزء المعزول قبله ليس منه.
            for x in [*studio.before(c, p, slow), *(cuts[:1] if single else cuts)]:
                if len(x) > 0.2 * studio.rate:
                    yield x


def build(studio, key, text):
    if not key.startswith(SINGLE):
        best = None
        for slow in (1.18, 1.25, 1.1, 1.3, 1.15, 1.22)[:TRIES]:
            x = studio.trim(studio.synth(phonemes(key, text), slow))
            heard = studio.hear(x, lead=False)
            ok = heard.replace(" ", "") in (bare(text).replace(" ", ""), bare(text).replace("حرف ال", "حرف").replace(" ", ""))
            best = best if best and not ok else (x, heard, ok, "")
            if ok:
                break
        return best
    want = None
    if kind := re.fullmatch(r"syl_\w+?_([aiu])", key):
        want = kind[1]
    best, score = None, -1
    # التعرف الآلي ضعيف مع المقطع المفرد، فتكفي له محاولات أقل ويُعتمد قياس الحركة.
    for x in islice(takes(studio, key, text), 2 * TRIES if key.startswith("syl_") else 4 * TRIES):
        heard = studio.hear(x)
        ok = accepts(key, text, heard)
        note, good = "", True
        if want:
            f1, f2 = studio.vowel(x)
            good = right_vowel(want, f1, f2) and len(x) < 0.75 * studio.rate
            note = f"{want} F1={f1:.0f} F2={f2:.0f} {'ok' if good else 'no'}"
        s = 2 * good + ok
        if s > score:
            best, score = (x, heard, ok and good, note), s
        if s == 3:
            break
    return best


def main():
    model, out, *only = sys.argv[1:]
    studio, out = Studio(model), Path(out)
    out.mkdir(parents=True, exist_ok=True)
    rows = [r for r in csv.DictReader((root / "content/voice.csv").open(encoding="utf-8")) if not only or re.fullmatch(only[0], r["key"])]
    part, parts = map(int, os.environ.get("PART", "0/1").split("/"))
    with (out / f"log-{os.getpid()}.csv").open("w", encoding="utf-8") as log:
        for r in rows[part::parts]:
            x, heard, ok, note = build(studio, r["key"], r["text"]) or (studio.trim(studio.synth(phonemes(r["key"], r["text"]), 1.3)), "", False, "بلا وقفة")
            print(r["key"], r["text"].replace(",", "،"), heard, "ok" if ok else "review", note, f"{len(x) / studio.rate:.2f}", sep=",", file=log, flush=True)
            tmp = out / f"{r['key']}.wav"
            with wave.open(str(tmp), "wb") as w:
                w.setnchannels(1)
                w.setsampwidth(2)
                w.setframerate(studio.rate)
                w.writeframes((studio.level(x) * 32767).astype("<i2").tobytes())
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(tmp), "-c:a", "libvorbis", "-q:a", "4",
                            "-map_metadata", "-1", str(tmp.with_suffix(".ogg"))], check=True)
            tmp.unlink()


if __name__ == "__main__":
    onnxruntime.set_seed(7)
    main()
