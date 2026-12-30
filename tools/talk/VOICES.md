# Whose voices the films have

Ververoo is also sold, so a voice is only good here if its licence and everything it was trained on allow that, and if it isn't a real, known person's. Looked at in December 2026; the word of the makers, not a lawyer's.

**Taken: Kokoro 82M v1.0**, Apache License 2.0 (in `app/src/main/assets/talk/Kokoro-Apache.txt`, as it came in the voices' own archive). Its [makers](https://github.com/hexgrad/kokoro) write that the weights can be used "anywhere from production environments to personal projects". Its voices belong to nobody. They were partly trained on speech from closed speech programs; the makers don't say which or under which terms. Only the finished sound is in the app, not the model.

**There is no Persian voice we may use**, so Kokoro reads the sounds of Persian, written out by hand in `lines.json`. What there is:

| Voice | Why not |
| --- | --- |
| Piper `fa_IR-amir` | Labelled CC0, but it is the host of a podcast, who as far as Piper's own [list](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/COMMERCIAL_USE.md) knows never agreed. The copy at sherpa-onnx is also trained on from Piper's `lessac`, which is for research only |
| Piper `fa_IR-ganji`, `ganji_adabi` | Trained on from `amir` |
| Piper `fa_IR-gyro` | A copy of the voice of a Microsoft service |
| Piper `fa_IR-reza_ibrahim`, `fa_en-rezahedayatfar-ibrahimwalk` | Two real, named reciters, on top of `lessac` |
| Mimic 3 `fa/haaniye_low` | Says CC0, but the source of the recordings is "TBD" |
| Matcha `fa_en-khadijah`, `fa_en-musa` | No licence and no source with them |
| Meta MMS `fas` | Not for commercial use |
| Tacotron 2 on ManaTTS | CC0 and clean, but only on huggingface.co, which couldn't be reached. **The first to try** for a voice that has Persian of its own |

For English, Piper's `libritts_r` and `vctk` at sherpa-onnx are also trained on from `lessac`.

`make.py` turns a few Kokoro voices into 47 people: the voice, half tones, the size of the mouth. After changing a line, let a speech recogniser that knows Persian (Whisper turbo, from sherpa-onnx's `asr-models`) write down what it hears, and have somebody listen. In December 2026 Whisper got the English lines nearly all right; of the Persian letters about a quarter came out differently, mostly because it writes such talk as it sounds, but whole words too. Nobody has listened yet.
