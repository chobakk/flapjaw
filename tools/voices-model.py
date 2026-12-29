#!/usr/bin/env python3
"""Makes app/src/main/assets/voices/model.bin from the published PyTorch weights. Needs torch and asteroid-filterbanks.

  pip download --no-deps senko==0.2.2 && unzip senko-*.whl -d x
  tools/voices-model.py x/senko/models/pyannote_segmentation_3.0/senko_vad.pt \
      x/senko/models/speech_campplus_sv_zh_en_16k-common_advanced/campplus_cn_en_common.pt out/model.bin

pyannote segmentation-3.0 (MIT) and 3D-Speaker CAM++ zh_en common advanced (Apache 2.0). Changes made here: batch
normalisation folded into the layer before it, filters worked out, matrices turned, everything rounded to 16-bit floats.
VoiceNet.kt reads the numbers in exactly this order.
"""
import sys
import numpy as np
import torch
from asteroid_filterbanks import ParamSincFB

out = [b"FJV1"]
def put(x):
    x = np.ascontiguousarray(x, np.float32)
    assert np.isfinite(x).all() and abs(x).max() < 65000, (x.shape, abs(x).max())
    out.append(x.astype("<f2").tobytes())

s = torch.load(sys.argv[1], weights_only=True)["state_dict"]
n = lambda k: s[k].numpy()
fb = ParamSincFB(80, 251, stride=10, sample_rate=16000, min_low_hz=50, min_band_hz=50)
fb.load_state_dict({k.rsplit("filterbank.", 1)[1]: v for k, v in s.items() if "filterbank." in k})
put(n("sincnet.wav_norm1d.weight")); put(n("sincnet.wav_norm1d.bias"))
put(fb.filters().detach().numpy()[:, 0].T)                       # tap, filter
put(n("sincnet.norm1d.0.weight")); put(n("sincnet.norm1d.0.bias"))
for i in (1, 2):
    for k in (f"conv1d.{i}.weight", f"conv1d.{i}.bias", f"norm1d.{i}.weight", f"norm1d.{i}.bias"): put(n("sincnet." + k))
for l in range(4):
    for d in ("", "_reverse"):
        put(n(f"lstm.weight_ih_l{l}{d}").T); put(n(f"lstm.weight_hh_l{l}{d}").T)
        put(n(f"lstm.bias_ih_l{l}{d}") + n(f"lstm.bias_hh_l{l}{d}"))
for k in ("linear.0", "linear.1", "classifier"): put(n(k + ".weight").T); put(n(k + ".bias"))

s = torch.load(sys.argv[2], weights_only=True)
def bn(k):
    g = s[k + ".weight"].numpy() if k + ".weight" in s else 1.0
    b = s[k + ".bias"].numpy() if k + ".bias" in s else 0.0
    f = g / np.sqrt(s[k + ".running_var"].numpy() + 1e-5)
    return f, b - s[k + ".running_mean"].numpy() * f
def folded(conv, norm):
    f, b = bn(norm); w = n(conv + ".weight")
    put(w * f.reshape(-1, *[1] * (w.ndim - 1))); put(b)
folded("head.conv1", "head.bn1")
for l in ("layer1", "layer2"):
    for b in (0, 1):
        p = f"head.{l}.{b}."
        folded(p + "conv1", p + "bn1"); folded(p + "conv2", p + "bn2")
        if b == 0: folded(p + "shortcut.0", p + "shortcut.1")
folded("head.conv2", "head.bn2")
folded("xvector.tdnn.linear", "xvector.tdnn.nonlinear.batchnorm")
for b, layers in ((1, 12), (2, 24), (3, 16)):
    for i in range(1, layers + 1):
        p = f"xvector.block{b}.tdnnd{i}."
        for x in bn(p + "nonlinear1.batchnorm"): put(x)
        folded(p + "linear1", p + "nonlinear2.batchnorm")
        put(n(p + "cam_layer.linear_local.weight"))
        for k in ("linear1.weight", "linear1.bias", "linear2.weight", "linear2.bias"): put(n(p + "cam_layer." + k))
    for x in bn(f"xvector.transit{b}.nonlinear.batchnorm"): put(x)
    put(n(f"xvector.transit{b}.linear.weight"))
for x in bn("xvector.out_nonlinear.batchnorm"): put(x)
folded("xvector.dense.linear", "xvector.dense.nonlinear.batchnorm")
open(sys.argv[3], "wb").write(b"".join(out))
print(sum(map(len, out)), "bytes")
