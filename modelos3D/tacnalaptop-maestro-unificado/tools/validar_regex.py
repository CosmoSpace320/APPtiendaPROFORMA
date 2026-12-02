#!/usr/bin/env python3
"""Extrae TODAS las regex del cerebro y las compila en Python, Node (ECMAScript) y Java (java.util.regex = Android/Kotlin).
Uso: python validar_regex.py <pc_compatibility_rules.json> [carpeta_salida]
Una cadena cuenta como regex si: su clave contiene regex/patron/pattern (o es palabras_clave/prefijo_nombre/include/exclude),
o esta dentro de form_factor_patterns / size_hints_fallback / slot_detection, o contiene escapes tipo \\b \\s \\d o grupos '(?'."""
import sys, os, re, json, shutil, subprocess

KEY = re.compile(r'regex|patron|pattern|^palabras_clave$|^prefijo_nombre$|^(include|exclude)$')
ANCESTROS = {'form_factor_patterns', 'size_hints_fallback', 'slot_detection'}
EXCLUIR = {'detection_order', 'match_fields_priority', 'confidence', 'pick'}
ESCAPES = re.compile(r'\\[bBsSdDwW.()\[\]+*?|]|\(\?')

def extraer(o, ruta='', anc=False, clave=''):
    if isinstance(o, dict):
        for k, v in o.items():
            if k in EXCLUIR: continue
            yield from extraer(v, ruta + '/' + k, anc or k in ANCESTROS, k)
    elif isinstance(o, list):
        for i, v in enumerate(o): yield from extraer(v, ruta + '[%d]' % i, anc, clave)
    elif isinstance(o, str):
        if KEY.search(clave) or anc or ESCAPES.search(o): yield ruta, o

def main(path, out=None):
    out = out or os.path.dirname(os.path.abspath(path)); R = json.load(open(path, encoding='utf-8'))
    pats = list(extraer(R)); res = {'total': len(pats)}
    tsv = os.path.join(out, 'regex_patrones.tsv')
    with open(tsv, 'w', encoding='utf-8') as f:
        for r, p in pats: f.write(r + '\t' + p + '\n')
    py = []
    for r, p in pats:
        try: re.compile(p)
        except re.error as e: py.append((r, p, str(e)))
    res['python'] = py
    here = os.path.dirname(os.path.abspath(__file__))
    if shutil.which('node'):
        js = ("const fs=require('fs');let bad=[];for(const l of fs.readFileSync(process.argv[1],'utf8').split('\\n')){if(!l)continue;"
              "const [r,p]=[l.slice(0,l.indexOf('\\t')),l.slice(l.indexOf('\\t')+1)];try{new RegExp(p)}catch(e){bad.push(r+'\\t'+e.message)}}"
              "console.log(JSON.stringify(bad))")
        res['node'] = json.loads(subprocess.run(['node', '-e', js, tsv], capture_output=True, text=True).stdout or '["node sin salida"]')
    else: res['node'] = None
    if shutil.which('java'):
        r = subprocess.run(['java', os.path.join(here, 'RegexCheck.java'), tsv], capture_output=True, text=True)
        res['java'] = [x for x in r.stdout.splitlines() if x.startswith('FALLA')] if r.returncode == 0 else ['java: ' + (r.stderr or r.stdout)[-300:]]
    else: res['java'] = None
    return res

if __name__ == '__main__':
    r = main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else None)
    print('regex extraidas: %d' % r['total'])
    for k, n in (('python', 'Python re'), ('node', 'Node (ECMAScript)'), ('java', 'Java java.util.regex')):
        v = r[k]
        print('%-22s %s' % (n, 'no disponible en este equipo' if v is None else ('OK %d/%d' % (r['total'], r['total']) if not v else 'FALLAN %d' % len(v))))
        for x in (v or [])[:10]: print('   ', x)
    sys.exit(0 if not (r['python'] or r['node'] or r['java']) else 1)
