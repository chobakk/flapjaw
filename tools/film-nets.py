#!/usr/bin/env python3
"""Makes the networks in app/src/main/assets/nets from what their authors published. Needs git, g++ and
torch, onnx<1.17, onnxruntime and omegaconf.   tools/film-nets.py <work folder> [app/src/main/assets/nets]

  speech.onnx  Silero VAD (MIT): when anybody speaks
  voice.onnx   WeSpeaker ResNet152-LM (CC BY 4.0, learnt from VoxCeleb): whose voice
  face.onnx    YuNet, libfacedetection (BSD): where faces are
  lips-*.onnx  LR-ASD (MIT): how much a face is the one speaking; -v sees, -a hears, -b joins both
  who.onnx     dlib's face network (public domain): whose face
  unmix.onnx   BandIt v2 multilingual (code Apache 2.0): speech out of film sound
Weights are kept in 16 bit and widened when a network is loaded. Next to them lies mean.bin, the average print of CAM++ and ResNet152
side by side over 18 free test scenes (AMI, LibriSpeech, Blender's open films), which can't be made again from here."""
import hashlib, os, re, subprocess, sys, urllib.request
import numpy as np, onnx, torch
from onnx import TensorProto as TP, helper as h, numpy_helper as nh
from torch import nn
W = os.path.abspath(sys.argv[1]) + "/"; O = (sys.argv[2] if len(sys.argv) > 2 else os.path.dirname(os.path.abspath(__file__)) + "/../app/src/main/assets/nets") + "/"
os.makedirs(W, exist_ok=True); os.makedirs(O, exist_ok=True)

def get(url, sha):
    f = W + url.rsplit("/", 1)[1]
    if not os.path.exists(f): urllib.request.urlretrieve(url, f + ".part"); os.rename(f + ".part", f)
    assert hashlib.sha256(open(f, "rb").read()).hexdigest() == sha, f + " has changed"
    return f
def repo(url, commit):
    d = W + url.rsplit("/", 1)[1]
    if not os.path.exists(d): subprocess.run(f"git init -q {d} && cd {d} && git fetch -q --depth 1 {url} {commit} && git checkout -q FETCH_HEAD", shell=True, check=True)
    return d
def halved(src, name):
    m = src if isinstance(src, onnx.ModelProto) else onnx.load(src); g = m.graph; keep = []; cast = []
    for t in g.initializer:
        a = nh.to_array(t)
        if t.data_type == TP.FLOAT and a.size > 256 and np.abs(a).max() < 65000: keep.append(nh.from_array(a.astype(np.float16), t.name + "_h")); cast.append(h.make_node("Cast", [t.name + "_h"], [t.name], to=TP.FLOAT))
        else: keep.append(t)
    nodes = list(g.node); del g.initializer[:], g.node[:]; g.initializer.extend(keep); g.node.extend(cast + nodes)
    onnx.checker.check_model(m); onnx.save(m, O + name); print(name, os.path.getsize(O + name))
def export(m, args, name, i, o, dyn, opset): torch.onnx.export(m.eval(), args, W + name, input_names=i, output_names=o, dynamic_axes=dyn, opset_version=opset, dynamo=False); halved(W + name, name)
class Fn(nn.Module):
    def __init__(s, m, f): super().__init__(); s.m = m; s.f = f
    def forward(s, *a): return s.f(*a)

def speech_voice_face():
    f = get("https://raw.githubusercontent.com/snakers4/silero-vad/master/src/silero_vad/data/silero_vad.onnx", "f6f4407b41e05e277e7f5cfd9b9ae957b1dfe763c6076a934734c0b448e09b31")
    open(O + "speech.onnx", "wb").write(open(f, "rb").read())
    halved(get("https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/wespeaker_en_voxceleb_resnet152_LM.onnx", "4ff3f07cad88fb4697ecf3358ab5634f7217e8398b24bd6da43bf48dd3567423"), "voice.onnx")
    f = get("https://raw.githubusercontent.com/ShiqiYu/libfacedetection.train/3e238d4f3653cfcc0e17ec8f744146a845967a00/onnx/yunet_n_dynamic.onnx", "104ee26c71d5c270ce79a6b3dced91c91013260d29a6bf18f9296c5b8c4c2b12")
    open(O + "face.onnx", "wb").write(open(f, "rb").read())

def lips():
    d = repo("https://github.com/Junhua-Liao/LR-ASD", "1b6dcd2d8fc2895683de6508ec6294ec47d388ca"); sys.path.insert(0, d)
    from model.Model import ASD_Model
    m = ASD_Model(); fc = nn.Linear(128, 2); w = torch.load(d + "/weight/pretrain_AVA.model", map_location="cpu")
    m.load_state_dict({k[6:]: v for k, v in w.items() if k.startswith("model.")}); fc.load_state_dict({k[10:]: v for k, v in w.items() if k.startswith("lossAV.FC.")})
    for p in ("pool1", "pool2"): setattr(m.audioEncoder, p, nn.MaxPool2d((1, 3), (1, 2), (0, 1)))  # the original pools 4D input with a 3D pool, which means the same but does not export
    T = 50
    export(Fn(m, m.forward_visual_frontend), (torch.rand(1, T, 112, 112) * 255,), "lips-v.onnx", ["faces"], ["v"], {"faces": {1: "t"}, "v": {1: "t"}}, 13)
    export(Fn(m, m.forward_audio_frontend), (torch.rand(1, 4 * T, 13),), "lips-a.onnx", ["mfcc"], ["a"], {"mfcc": {1: "t4"}, "a": {1: "t"}}, 13)
    both = Fn(nn.ModuleList([m, fc]), lambda x, y: (lambda q: q[:, 1] - q[:, 0])(fc(m.forward_audio_visual_backend(x, y))))
    export(both, (torch.rand(1, T, 128), torch.rand(1, T, 128)), "lips-b.onnx", ["a", "v"], ["score"], {"a": {1: "t"}, "v": {1: "t"}, "score": {0: "t"}}, 13)

def who():
    f = get("https://raw.githubusercontent.com/davisking/dlib-models/master/dlib_face_recognition_resnet_model_v1.dat.bz2", "abb1f61041e434465855ce81c2bd546e830d28bcbed8d27ffbe5bb408b11553a")
    d = repo("https://github.com/davisking/dlib", "refs/tags/v20.0"); here = os.path.dirname(os.path.abspath(__file__))
    if not os.path.exists(W + "net.xml"): subprocess.run(f"bunzip2 -k -c {f} > {W}net.dat && g++ -O1 -std=c++14 -DDLIB_NO_GUI_SUPPORT -I{d} {here}/film-nets-face.cpp {d}/dlib/all/source.cpp -lpthread -o {W}dump && {W}dump {W}net.dat {W}net.xml", shell=True, check=True)
    L = [(m.group(1), m.group(2) or "", m.group(3) or "") for m in re.finditer(r"<layer idx='\d+' type='(\w+)'([^>]*?)/?>(.*?)(?=<layer |</net>)", open(W + "net.xml").read(), re.S)][::-1]
    at = lambda s, k: int(re.search(k + r"='(\d+)'", s).group(1)); nums = lambda s: np.array(re.sub(r"<[^>]*>", "", s).split(), np.float32)
    N = []; I = []; cur = "x"; tag = {}; ch = 3; size = 150; dims = {}
    def put(a): I.append(nh.from_array(np.ascontiguousarray(a, np.float32), f"w{len(I)}")); return I[-1].name
    def op(t, *x, **k): N.append(h.make_node(t, x, [f"v{len(N)}"], **k)); return N[-1].output[0]
    for typ, a, body in L:
        if typ == "input": cur = op("Mul", op("Sub", cur, put(np.array([122.782, 117.001, 104.298]).reshape(1, 3, 1, 1))), put(np.array([1 / 256.])))
        elif typ == "tag": tag[at(a, "id")] = cur; dims[at(a, "id")] = (ch, size)
        elif typ == "skip": cur = tag[at(a, "id")]; ch, size = dims[at(a, "id")]
        elif typ == "comp":
            kind = re.match(r"\s*<(\w+)", body).group(1); v = nums(body)
            if kind == "con":
                o, k, s, p = at(body, "num_filters"), at(body, "nr"), at(body, "stride_y"), at(body, "padding_y")
                cur = op("Conv", cur, put(v[:-o].reshape(o, ch, k, k)), put(v[-o:]), strides=[s, s], pads=[p] * 4); ch = o; size = (size + 2 * p - k) // s + 1
            elif kind.startswith("affine"): cur = op("Add", op("Mul", cur, put(v[:ch].reshape(1, ch, 1, 1))), put(v[ch:].reshape(1, ch, 1, 1)))
            elif kind == "relu": cur = op("Relu", cur)
            elif kind == "avg_pool" and at(body, "nr") == 0: cur = op("Flatten", op("GlobalAveragePool", cur))
            elif kind in ("max_pool", "avg_pool"):
                k, s, p = at(body, "nr"), at(body, "stride_y"), at(body, "padding_y"); cur = op("MaxPool" if kind == "max_pool" else "AveragePool", cur, kernel_shape=[k, k], strides=[s, s], pads=[p] * 4); size = (size + 2 * p - k) // s + 1
            elif kind == "add_prev":
                t = at(body, "tag"); c2, s2 = dims[t]; C, S = max(ch, c2), max(size, s2)
                fit = lambda x, c, s: x if (c, s) == (C, S) else op("Pad", x, mode="constant", pads=[0, 0, 0, 0, 0, C - c, S - s, S - s])
                cur = op("Add", fit(cur, ch, size), fit(tag[t], c2, s2)); ch, size = C, S
            elif kind == "fc_no_bias": cur = op("MatMul", cur, put(v.reshape(ch, -1)))
            else: sys.exit("what is " + kind)
    N[-1].output[0] = "print"
    m = h.make_model(h.make_graph(N, "who", [h.make_tensor_value_info("x", TP.FLOAT, ["n", 3, 150, 150])], [h.make_tensor_value_info("print", TP.FLOAT, ["n", 128])], I), opset_imports=[h.make_opsetid("", 10)]); m.ir_version = 8
    halved(m, "who.onnx")

def unmix():
    """Only the speech output; the spectrum is made by the caller: (1, T, 1025, 2) in, a complex mask of the same shape out."""
    from torch.nn import functional as F
    sys.path.insert(0, repo("https://github.com/ZFTurbo/Music-Source-Separation-Training", "978174db98e6896f0541b1a605a0118d2176c709"))
    for k in [k for k in sys.modules if k.split(".")[0] == "utils"]: del sys.modules[k]
    from models.bandit_v2.bandit import Bandit
    s = torch.load(get("https://github.com/TRvlvr/model_repo/releases/download/all_public_uvr_models/checkpoint-multi_fixed.ckpt", "20bcd513dc7eb0541dd045909a4e7dff8dab474cc2efba4904101c76524aee85"), map_location="cpu", weights_only=False)
    m = Bandit(in_channels=1, stems=["speech", "music", "sfx"], band_type="musical", n_bands=64, normalize_channel_independently=False, treat_channel_as_feature=True, n_sqm_modules=8, emb_dim=128, rnn_dim=256, bidirectional=True, rnn_type="GRU",
        mlp_dim=512, hidden_activation="Tanh", hidden_activation_kwargs=None, complex_mask=True, use_freq_weights=True, n_fft=2048, win_length=2048, hop_length=512, window_fn="hann_window", wkwargs=None, power=None, center=True, normalized=True, pad_mode="reflect", onesided=True)
    for k in ("state", "state_dict", "model_state_dict", "model"):
        if isinstance(s, dict) and k in s: s = s[k]
    assert not m.load_state_dict({k: v.float() if v.is_floating_point() else v for k, v in s.items()}, strict=False).missing_keys
    m.eval().float(); B = [(int(a), int(b)) for a, b in m.band_split.band_specs]; me = m.mask_estim["speech"]
    def run(x):
        z = torch.stack([n.combined(x[:, :, a:b].flatten(2)) for (a, b), n in zip(B, m.band_split.norm_fc_modules)], 1)[0]  # (bands, T, 128)
        for l in m.tf_model.seqband: z = z + l.fc(l.rnn(l.norm(z))[0]) if hasattr(l, "rnn") else z.transpose(0, 1)
        lay = []  # every band's mask in its place; neighbours overlap, so they go to layers in which they fit side by side
        for i, (a, b) in enumerate(B):
            q = me.norm_mlp[i].combined(z[i][None]).unflatten(2, (b - a, 2))
            if me.use_freq_weights: q = q * me.get_buffer(f"freq_weights/{i}")[:, None]
            for L in lay:
                if L[0] <= a: L[1] += [F.pad(q, (0, 0, a - L[0], 0)) if a > L[0] else q]; L[0] = b; break
            else: lay.append([b, [F.pad(q, (0, 0, a, 0)) if a else q]])
        return sum(F.pad(torch.cat(L[1], 2), (0, 0, 0, 1025 - L[0])) for L in lay)
    export(Fn(m, run), (torch.randn(1, 376, 1025, 2),), "unmix.onnx", ["spec"], ["mask"], {"spec": {1: "T"}, "mask": {1: "T"}}, 17)

with torch.no_grad():
    speech_voice_face(); lips(); who(); unmix()
