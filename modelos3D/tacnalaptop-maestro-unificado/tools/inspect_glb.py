import json, struct, sys
import numpy as np
def load(path):
    d = open(path,'rb').read()
    magic, ver, total = struct.unpack('<4sII', d[:12])
    jl, jt = struct.unpack('<II', d[12:20]); js = json.loads(d[20:20+jl])
    o = 20+jl; bl, bt = struct.unpack('<II', d[o:o+8]); b = d[o+8:o+8+bl]
    return js, b, total
if __name__=='__main__':
    js,b,total = load(sys.argv[1])
    print('total',total,'bin',len(b))
    print(json.dumps({k:v for k,v in js.items() if k not in('accessors','bufferViews')}, indent=1)[:6000])
    print('accessors',len(js['accessors']))
    for i,a in enumerate(js['accessors']): print(i,a['type'],a['count'],a.get('min'),a.get('max'))
