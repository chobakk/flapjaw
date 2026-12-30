#!/usr/bin/env python3
"""Makes app/src/main/assets/talk/<fa|en>/<film>/<role>.m4a, the voices of the built-in films, from lines.json. Runs offline once it has the voices.

  curl -L https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-multi-lang-v1_0.tar.bz2 | tar xj
  pip install numpy scipy onnxruntime pyworld 'setuptools<81'     (and ffmpeg)
  tools/talk/make.py kokoro-multi-lang-v1_0 [film ...]

lines.json: film > its roles in the order of the film > one line a cue: Persian as people read it, the same as it is spoken, English, and what is special about it.
  Persian as spoken: a â e o i u, sh ch zh kh gh, ' for a stop, : holds a sound. The stress is on a word's last vowel; a capital vowel puts it elsewhere.
  English: words from the voices' own dictionary, or /sounds/. In both, " | " shares out the pauses of a line, so that a sneeze comes when it is due.
  "voice": number of the voice, half tones up or down, size of the mouth (small is big: below 1 is a giant, above 1 a child). "sing": the notes, as in Band.kt.
The voices have no Persian of their own: they read its sounds, and so have a slight accent. Cue times come from the films' code.
"""
import json, re, subprocess, sys
from pathlib import Path
import numpy as np, onnxruntime, pyworld
from scipy.signal import resample_poly

HERE = Path(__file__).parent; CODE = HERE / '../../app/src/main/kotlin/com/flapjaw/game'; OUT = HERE / '../../app/src/main/assets/talk'
SR = 24_000
# A line starts this long after its cue and ends that long before the cue does, so that a decoder's delay does no harm
HEAD, TAIL = .04, .09
# More hurry than this sounds rushed: shorten the text instead. And no line is drawn out by more than this
RUSH, DRAWL = 1 / 1.15, 1.1
# How fast they talk. At 1 they read short lines like a station's announcer; much over 1.5 they swallow words
TALK, FAST = 1.2, 1.5
PAUSE = SR // 10

def films():
    """film: (length in ms, {role: [(start, end) in ms]}), read from the code"""
    num = lambda s: [int(x.replace('_', '')) for x in re.findall(r'\d[\d_]*', s)]; pairs = lambda n: list(zip(n[::2], n[1::2])); all = {}
    for f in (CODE / 'scenes').glob('*.kt'):
        t = f.read_text()
        if m := re.search(r': Acted\("(\w+)", (\w+)\.LENGTH', t):
            play = (CODE / f'stage/{m[2]}.kt').read_text(); cues = re.search(r'val CUES = arrayOf\((.*?)\)\);|val CUES = arrayOf\((.*?)\)\)\s', play); rows = re.findall(r'intArrayOf\(([^)]*)', cues[0])
            all[m[1]] = (num(re.search(r'LENGTH = ([\d_]+)', play)[1])[0], dict(zip(re.findall(r'Part\("(\w+)"', t), (pairs(num(r)) for r in rows))))
        elif m := re.search(r': Film\("(\w+)", ([\d_]+)', t):
            all[m[1]] = (num(m[2])[0], {k: pairs(num(v)) for k, v in re.findall(r'Voice\("(\w+)", (?:0x\w+\.toInt\(\)|[\w.]+), ([\d_, ]+)\)', t)})
    return all

SOUNDS = {'sh': 'ʃ', 'ch': 'ʧ', 'zh': 'ʒ', 'kh': 'x', 'gh': 'ɣ', 'a': 'æ', 'â': 'ɑː', 'j': 'ʤ', 'y': 'j', 'g': 'ɡ', 'r': 'ɾ', "'": 'ʔ', ':': 'ː'}
LIGHT = set('o ro ke be az e ye to in un va tu bâ'.split())
def persian(text):
    out = []
    for w in text.split():
        low = w.lower(); vowels = [i for i, c in enumerate(low) if c in 'aâeiou']; marked = [i for i in vowels if w[i].isupper()]
        stress = marked or ([] if low.strip('.,!?') in LIGHT else vowels[-1:]); s = ''; i = 0
        while i < len(w):
            k = low[i:i + 2] if low[i:i + 2] in SOUNDS else low[i]; s += ('ˈ' if i in stress else '') + SOUNDS.get(k, k); i += len(k)
        out.append(s)
    return ' '.join(out)

UNSTRESSED = {'a': 'ɐ', 'an': 'ən', 'the': 'ðə', 'to': 'tə', 'and': 'ænd', 'of': 'ʌv', 'for': 'fɔɹ', 'my': 'mI', 'your': 'jʊɹ'}
def known(w, words):
    if w in words: return words[w]
    p = words[re.sub("'?s$", '', w)]; return p + ('s' if p[-1] in 'ptkfθ' else 'z')
def english(text, words):
    out = []
    for w in re.findall(r"/[^/]*/|[\w']+|[.,!?]", text):
        if w in '.,!?': out[-1] += w
        else: out.append(w.strip('/') if w[0] == '/' else UNSTRESSED.get(w.lower()) or known(w.lower(), words))
    return ' '.join(out)

class Voices:
    def __init__(self, home):
        self.net = onnxruntime.InferenceSession(str(home / 'model.onnx')); self.styles = np.fromfile(home / 'voices.bin', np.float32).reshape(-1, 510, 1, 256)
        self.ids = {a: int(b) for a, b in (l.rsplit(' ', 1) for l in (home / 'tokens.txt').read_text().splitlines())}
        self.words = {}
        for l in (home / 'lexicon-us-en.txt').read_text().splitlines(): w, *p = l.split(' '); self.words.setdefault(w, ''.join(p))
    def say(self, sounds, who, speed):
        """Spoken, without the silence around it and with no pause in it longer than a tenth of a second."""
        ids = [self.ids[c] for c in sounds]
        x = self.net.run(None, {'tokens': np.array([[0, *ids, 0]]), 'style': self.styles[who, len(ids)], 'speed': np.array([speed], np.float32)})[0].ravel()
        loud = np.convolve(np.abs(x), np.ones(240) / 240, 'same')
        on = np.flatnonzero(loud > .012 * loud.max()); on = np.concatenate([[on[0] - 300], on, [on[-1] + 300]]).clip(0, len(x) - 1)
        for a, b in reversed(list(zip(on, on[1:]))):
            if b - a > PAUSE: x = np.concatenate([x[:a + PAUSE // 2], x[b - PAUSE // 2:]])
        return x[on[0]:on[-1] + 1 - sum(max(0, b - a - PAUSE) for a, b in zip(on, on[1:]))].astype(float)

def act(x, voice, stretch, sing=None):
    """The same words from another throat: higher or lower, bigger or smaller, livelier, longer or shorter, or sung."""
    _, up, size = voice; f0, at = pyworld.harvest(x, SR, 60, 700); body = pyworld.cheaptrick(x, f0, at, SR); breath = pyworld.d4c(x, f0, at, SR)
    on = f0 > 0
    if on.any():
        mid = np.exp(np.log(f0[on]).mean())
        if sing: # to the end of the breath, not beyond it
            n = np.flatnonzero(on)[-1] + 3; stretch *= len(f0) / n; f0, on, body, breath = f0[:n], on[:n], body[:n], breath[:n]
            t = np.arange(len(f0)); note = np.repeat(sing, len(f0) // len(sing) + 1)[:len(f0)]; note = np.convolve(np.pad(note, 5, 'edge'), np.ones(11) / 11, 'valid') + .3 * np.sin(t * .005 * stretch * 2 * np.pi * 5.5)
            f0 = np.where(on, 440 * 2 ** ((note - 69 + up) / 12), 0)
        else: f0[on] = np.clip(mid * (f0[on] / mid) ** 1.3 * 2 ** (up / 12), 50, 900) # a puppet's tune goes further up and down
    bins = np.arange(body.shape[1]); warp = lambda m: np.stack([np.interp(bins / size, bins, r) for r in m])
    return pyworld.synthesize(f0, np.ascontiguousarray(warp(body)), np.ascontiguousarray(warp(breath)), SR, 5. * stretch)

def level(x):
    """As loud as Mumble, and as even: quiet ends of words come up a little."""
    e = np.sqrt(np.convolve(x * x, np.hanning(1200) / 600, 'same')); x = x * (np.maximum(e, .05 * e.max()) / e.max()) ** -.35
    talk = np.abs(x) > .02 * np.abs(x).max(); x = .95 * np.tanh(x * .13 / np.sqrt((x[talk] ** 2).mean())); n = 200
    x[:n] *= np.linspace(0, 1, n); x[-n:] *= np.linspace(1, 0, n); return x

def line(voices, lang, text, voice, room, sing):
    """The line's sound, at most [room] seconds long, and how much it had to hurry (below 1)."""
    sounds = [english(p, voices.words) if lang == 'en' else persian(p) for p in text.split(' | ')]; free = room - .06 * (len(sounds) - 1)
    def spoken(speed): parts = [voices.say(p, voice[0], speed) for p in sounds]; return parts, free * SR / sum(map(len, parts))
    parts, fit = spoken(TALK)
    if fit < 1: parts, fit = spoken(min(FAST, TALK / fit + .03))
    stretch = fit if sing else min(fit, DRAWL)
    parts = [level(act(p, voice, stretch, sing)) for p in parts]; gap = np.zeros(max(0, int((room * SR - sum(map(len, parts))) / max(1, len(parts) - 1))))
    out = parts[0]
    for p in parts[1:]: out = np.concatenate([out, gap, p])
    return out[:int(room * SR)], fit

def main():
    voices = Voices(Path(sys.argv[1])); book = json.loads((HERE / 'lines.json').read_text()); all = films(); assert all.keys() == book.keys(), all.keys() ^ book.keys(); bad = 0
    for film in sys.argv[2:] or book:
        length, cues = all[film]; assert list(cues) == [r['role'] for r in book[film]], film
        for n, role in enumerate(book[film]):
            assert len(role['lines']) == len(cues[role['role']]), (film, role['role'])
            for lang, col in (('fa', 1), ('en', 2)):
                pcm = np.zeros(length * SR // 1000)
                for (a, b), l in zip(cues[role['role']], role['lines']):
                    how = l[3] if len(l) > 3 else {}; x, fit = line(voices, lang, l[col], how.get('voice', role['voice']), (b - a) / 1000 - HEAD - TAIL, how.get('sing'))
                    at = int((a / 1000 + HEAD) * SR); pcm[at:at + len(x)] = x; late = fit < RUSH; bad += late
                    print(f"{film} {role['role']} {lang} {a} fit {fit:.2f}{' TOO LONG' if late else ''}  {l[col]}", flush=True)
                out = OUT / lang / film / f'{n}.m4a'; out.parent.mkdir(parents=True, exist_ok=True)
                wave = (np.clip(resample_poly(pcm, 2, 1), -1, 1) * 32767).astype('<i2')
                subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 's16le', '-ar', '48000', '-ac', '1', '-i', '-', '-c:a', 'aac', '-b:a', '64k', '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', str(out)], input=wave.tobytes(), check=True)
    sys.exit(f'{bad} lines are too long for their cues' if bad else 0)

if __name__ == '__main__': main()
