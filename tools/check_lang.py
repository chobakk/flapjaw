#!/usr/bin/env python3
"""Checks translations against English: same keys, same {0} slots, nothing much longer. Usage: tools/check_lang.py [code ...]"""
import glob, json, os, re, sys
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../app/src/main/assets/lang')
en = {os.path.basename(f): json.load(open(f, encoding='utf-8')) for f in glob.glob(root + '/en/*.json')}
slots = lambda s: sorted(re.findall(r'\{\d}', s))
bad = 0
for code in sys.argv[1:] or sorted(set(os.listdir(root)) - {'en'}):
    for name, want in en.items():
        path = f'{root}/{code}/{name}'
        try: got = json.load(open(path, encoding='utf-8'))
        except (OSError, ValueError) as e: print(code, name, e); bad += 1; continue
        for k in want.keys() ^ got.keys(): print(code, name, 'missing' if k in want else 'unknown', k); bad += 1
        for k in want.keys() & got.keys():
            if slots(want[k]) != slots(got[k]) or not got[k].strip(): print(code, k, 'slots differ or empty:', got[k]); bad += 1
            elif len(got[k]) > len(want[k]) * 1.6 + 6: print(code, k, f'long ({len(want[k])} -> {len(got[k])}):', got[k])
print('errors:', bad); sys.exit(bad > 0)
