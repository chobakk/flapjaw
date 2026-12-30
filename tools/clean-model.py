#!/usr/bin/env python3
"""Makes app/src/main/assets/clean/model.bin from the published ONNX files. Needs numpy and onnx.

  curl -LO https://github.com/Rikorose/DeepFilterNet/raw/main/models/DeepFilterNet3_onnx.tar.gz
  tools/clean-model.py DeepFilterNet3_onnx.tar.gz app/src/main/assets/clean/model.bin

DeepFilterNet3 by Hendrik Schröter (MIT or Apache 2.0). Changes made here: the outputs the game doesn't use left out, everything
rounded to 16-bit floats. audio/CleanNet.kt and tools/clean.py read the numbers in exactly this order.
"""
import struct, sys, tarfile
import numpy as np, onnx
from onnx import numpy_helper

out = [struct.pack('>i', 0x464A4331)]; count = 0
with tarfile.open(sys.argv[1]) as tar:
    files = {m.name.rsplit('/', 1)[-1]: tar.extractfile(m).read() for m in tar if m.isfile()}
for part in ('enc', 'erb_dec', 'df_dec'):
    g = onnx.load_from_string(files[part + '.onnx']).graph; known = {i.name: numpy_helper.to_array(i) for i in g.initializer}
    known.update({n.output[0]: numpy_helper.to_array(n.attribute[0].t) for n in g.node if n.op_type == 'Constant'})
    for n in g.node:
        weighs = n.op_type in ('Conv', 'ConvTranspose', 'GRU', 'Einsum', 'MatMul') or n.op_type == 'Add' and any(i.endswith('.bias') for i in n.input)
        # How noisy it finds the take, and a switch for loud noise: answers that go unused
        if not weighs or '/lsnr_fc' in n.output[0] or '/df_fc_a' in n.output[0]: continue
        for i in n.input:
            if i in known:
                v = np.asarray(known[i], np.float32).reshape(-1); assert np.isfinite(v).all() and abs(v).max() < 65000
                out.append(v.astype('<f2').tobytes()); count += len(v)
assert count == 2133871, count
open(sys.argv[2], 'wb').write(b''.join(out)); print(count, 'numbers')
