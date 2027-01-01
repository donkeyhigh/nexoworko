"""Records what the app's own voices say. See README.md in this folder.

Usage: python record.py WORKDIR [voice ...]
Reads app/build/voices/<voice>.tsv, which the unit tests write, and fills app/src/main/assets/voice/<voice>.
Only what is missing is recorded, and every sound is checked by speech recognition.
"""
import difflib, json, re, subprocess, sys, time
from pathlib import Path

import librosa, numpy as np, soundfile as sf, torch
from qwen_tts import Qwen3TTSModel
from transformers import pipeline

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
# What is said in the reference recordings.
REFERENCE = json.loads((HERE / "reference.json").read_text("utf-8"))
RATE, TRIES = 24000, 6

ONES = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split()
TENS = "twenty thirty forty fifty sixty seventy eighty ninety".split()
NUMBER = {w: i for i, w in enumerate(ONES)} | {w: 20 + 10 * i for i, w in enumerate(TENS)}


def digits(text):
    """Numbers in words become digits, because the recogniser writes both."""
    out, now, point = [], None, False
    for w in text.split():
        if w in NUMBER and not point and (now is None or (now % 10 == 0 and now % 100 >= 20 and NUMBER[w] < 10) or (now % 100 == 0 and now > 0)):
            now = (now or 0) + NUMBER[w]
        elif w == "hundred":
            now = (now or 1) * 100
        elif w == "and" and now is not None and now % 100 == 0:
            continue
        else:
            if now is not None: out.append(str(now)); now = None
            if w in NUMBER: now = NUMBER[w]
            else: out.append(w)
    if now is not None: out.append(str(now))
    return re.sub(r"(\d+) (?:point|dot) (\d+)", r"\1.\2", " ".join(out))


def words(text):
    """Digits become words. The voice sometimes reads 18 as one eight."""
    def whole(n):
        if n < 20: return ONES[n]
        if n < 100: return TENS[n // 10 - 2] + ("-" + ONES[n % 10] if n % 10 else "")
        return ONES[n // 100] + " hundred" + (" " + whole(n % 100) if n % 100 else "")
    t = re.sub(r"\d+(?:\.\d+)?", lambda m: whole(int(m[0].split(".")[0])) + (" point " + ONES[int(m[0].split(".")[1])] if "." in m[0] else ""), text)
    return t[0].upper() + t[1:]


def plain(text):
    t = text.lower().replace("’", "'").replace("-", " ").replace("%", " percent")
    t = re.sub(r"(?<=\d),(?=\d{3})", "", t)
    t = t.replace("beige and", "bayesian").replace("40th", "fortieth")  # Sounds the same.
    t = re.sub(r"\bkgs?\b|\bkilograms?\b|\bkilo's\b|\bkilo\b", "kilos", t)
    t = re.sub(r"\blbs?\b", "pounds", t)
    t = re.sub(r"(\d)(kilos|pounds|reps|sets|days)", r"\1 \2", t)
    t = re.sub(r"(?<!\d)\.|\.(?!\d)", " ", t)
    return digits(re.sub(r"[^a-z0-9.' ]", " ", t).replace("'", ""))


def right(want, heard, seconds):
    a, b = plain(want), plain(heard)
    if re.findall(r"[\d.]+", a) != re.findall(r"[\d.]+", b): return False
    if seconds > 2.2 + 0.11 * len(want): return False
    near = difflib.SequenceMatcher(None, a.replace(" ", ""), b.replace(" ", "")).ratio()
    return near >= (0.8 if len(a) < 30 else 0.9)


def tidy(x, text):
    """Without the silence around it, equally loud, and with the pause that belongs to the last sign."""
    x = librosa.effects.trim(x, top_db=38, frame_length=512, hop_length=128)[0]
    voiced = x[np.abs(x) > 0.02]
    if len(voiced): x = x * (10 ** (-17 / 20) / np.sqrt(np.mean(voiced ** 2)))
    x = np.tanh(x * 1.0) if np.max(np.abs(x)) > 0.98 else x
    n = int(0.008 * RATE)
    x[:n] *= np.linspace(0, 1, n); x[-n:] *= np.linspace(1, 0, n)
    pause = 0.05 if text.endswith(",") else 0.1 if text.endswith(":") else 0.2
    return np.concatenate([np.zeros(int(0.02 * RATE)), x, np.zeros(int(pause * RATE))]).astype(np.float32)


@torch.inference_mode()
def main():
    torch.cuda.set_per_process_memory_fraction(0.85)  # An error is better than crawling along in shared memory.
    work = Path(sys.argv[1]); work.mkdir(parents=True, exist_ok=True)
    tts = Qwen3TTSModel.from_pretrained("Qwen/Qwen3-TTS-12Hz-1.7B-Base", device_map="cuda:0", dtype=torch.bfloat16)
    hear = pipeline("automatic-speech-recognition", "openai/whisper-large-v3-turbo", dtype=torch.float16, device="cuda:0")
    for voice in sys.argv[2:] or REFERENCE:
        out = ROOT / "app/src/main/assets/voice" / voice; out.mkdir(parents=True, exist_ok=True)
        todo = [l.split("\t", 1) for l in (ROOT / f"app/build/voices/{voice}.tsv").read_text("utf-8").split("\n")]
        keys = {k for k, _ in todo}
        for f in out.glob("*.ogg"):
            if f.stem not in keys: f.unlink()
        todo = sorted((t for t in todo if not (out / f"{t[0]}.ogg").exists()), key=lambda t: len(t[1]))
        prompt = tts.create_voice_clone_prompt(ref_audio=str(HERE / f"reference/{voice}.flac"), ref_text=REFERENCE[voice])
        log = open(work / f"{voice}.log", "a", encoding="utf-8")
        for attempt in range(TRIES):
            failed, start = [], time.time()
            torch.manual_seed(100 + attempt)
            at, few = 0, False
            while at < len(todo):
                # As many at a time as the card has room for, and it is the longest one that counts.
                size = 1 if few else next((n for n, most in ((10, 30), (6, 120)) if len(todo[min(at + n, len(todo)) - 1][1]) < most), 1)
                part = todo[at:at + size]; at += size; few = False
                texts = [t for _, t in part]
                try:
                    sounds, rate = tts.generate_voice_clone(text=[words(t) for t in texts], language=["English"] * len(part), voice_clone_prompt=prompt, max_new_tokens=60 + max(map(len, texts)) * 2)
                except torch.OutOfMemoryError:
                    torch.cuda.empty_cache(); few = True
                    if len(part) > 1: at -= size  # Once more, one at a time.
                    else: failed += part
                    continue
                torch.cuda.empty_cache()
                small = [np.pad(librosa.resample(np.asarray(x, np.float32), orig_sr=rate, target_sr=16000), 3200) for x in sounds]
                heard = [h["text"] for h in hear([x.copy() for x in small], batch_size=8, generate_kwargs={"language": "en", "task": "transcribe"}, return_timestamps=any(len(x) > 16000 * 29 for x in small))]
                for (key, text), x, h in zip(part, sounds, heard):
                    x = np.asarray(x, np.float32)
                    if not right(text, h, len(x) / rate):
                        failed.append([key, text]); log.write(f"{attempt}\t{text}\t{h.strip()}\t{len(x) / rate:.1f}\n"); continue
                    sf.write(work / "now.wav", tidy(x, text), rate)
                    subprocess.run(["ffmpeg", "-nostdin", "-y", "-loglevel", "error", "-i", str(work / "now.wav"), "-c:a", "libopus", "-b:a", "14k", "-application", "voip", "-frame_duration", "60", "-map_metadata", "-1", str(out / f"{key}.ogg")], check=True)
                torch.cuda.empty_cache(); log.flush()
            print(voice, "try", attempt + 1, "recorded", len(todo) - len(failed), "wrong", len(failed), f"{time.time() - start:.0f}s", flush=True)
            todo = failed
            if not todo: break
        for _, t in todo: print("  MISSING", t, flush=True)


main()
