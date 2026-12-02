"""Implementacion de REFERENCIA (Python) de pc_compatibility_rules.json.
Sirve para probar las regex y como especificacion ejecutable para portar a Kotlin."""
import json, re, math, unicodedata

def normalizar(s):
    s = (s or "").lower()
    s = "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")
    s = re.sub(r"[™®©]", " ", s)
    s = re.sub(r"[\-_/,;:()\[\]\"']", " ", s)
    return re.sub(r"\s+", " ", s).strip()

class Engine:
    def __init__(self, path):
        self.R = json.load(open(path, encoding="utf-8"))

    # ---------- utilidades
    @staticmethod
    def _first(rules, texts):
        for t in texts:
            if not t: continue
            for r in rules:
                if r.get("patron") is None: continue
                m = re.search(r["patron"], t)
                if m: return r, m
        return None, None

    def textos(self, p):
        principal = normalizar(f'{p.get("modelo","")} {p.get("nombre","")} {p.get("marca","")}')
        return [principal, normalizar(p.get("descripcion", ""))]

    # ---------- categoria
    def categoria(self, p):
        rules = self.R["categorias"]["reglas"]
        cat = normalizar(p.get("categoria", ""))
        for r in rules:
            if cat and re.search(r["patron"], cat): return r["valor"]
        nom = normalizar(p.get("nombre", ""))
        for r in rules:
            if r.get("prefijo_nombre") and re.search(r["prefijo_nombre"], nom): return r["valor"]
        return None

    # ---------- sockets de CPU
    def cpu_socket(self, p):
        S = self.R["sockets"]; T = self.textos(p)[:1]      # v2: modelo de CPU SOLO en modelo+nombre+marca
        r, m = self._first(S["procesadores"]["reglas"], T)
        if r: return {"socket": r["socket"], "regla": r["id"], "confianza": "alta"}
        for nsr in S["no_soportados"]["valores"]:
            pat = nsr.get("cpu_patron")
            if pat and any(re.search(pat, t) for t in T if t): return {"socket": nsr["id"], "regla": "no_soportado", "confianza": "media", "soportado": False}
        r, m = self._first(S["procesadores"]["fallback_generacion_intel"]["reglas"], T)
        if r: return {"socket": r["socket"], "regla": r["id"], "confianza": "baja"}
        for s in S["valores"]:
            if any(re.search(k, t) for k in s["palabras_clave"] for t in T if t): return {"socket": s["id"], "regla": "mencion_explicita", "confianza": "media"}
        return None

    # ---------- placas
    def placa(self, p):
        S = self.R["sockets"]["placas"]; T = self.textos(p)
        r, m = self._first(S["chipsets"], T)
        out = {"chipset": None, "socket": None, "ram": None, "requiere_confirmacion_tipo_ram": False, "slots": None, "slots_confianza": None}
        if r:
            out.update(chipset=r["chipset"], socket=r["socket"], ram=list(r["ram"]))
        else:
            for nsr in self.R["sockets"]["no_soportados"]["valores"]:
                pat = nsr.get("placa_patron")
                if pat and any(re.search(pat, t) for t in T if t):
                    out.update(socket=nsr["id"], soportado=False); break
            else:
                for s in self.R["sockets"]["valores"]:
                    if any(re.search(k, t) for k in s["palabras_clave"] for t in T if t):
                        out.update(socket=s["id"], ram=list(s["ram"])); break
        # tipo de RAM por texto (prevalece sobre el chipset)
        rr, _ = self._first(self.R["ram_types"]["placas"]["reglas_tipo_ram"]["reglas"], [" ".join(T)])
        if rr and rr.get("valor") != "usar chipsets[].ram": out["ram"] = list(rr["valor"])
        if out["ram"] and len(out["ram"]) > 1 and not (rr and rr.get("valor") != "usar chipsets[].ram" and len(rr["valor"]) == 1):
            out["requiere_confirmacion_tipo_ram"] = True
        # slots
        SL = self.R["ram_types"]["placas"]["slots_dimm"]
        sr, sm = self._first(SL["reglas"], [" ".join(T)])
        if sr:
            out["slots"] = int(sm.group(sr["grupo"])) if "grupo" in sr else sr["slots"]; out["slots_confianza"] = sr["confianza"]
        else:
            out["slots"] = SL["por_defecto"]; out["slots_confianza"] = "baja"
        return out

    # ---------- RAM
    def ram(self, p):
        D = self.R["ram_types"]["deteccion_en_memorias"]; T = [" ".join(self.textos(p))]
        out = {}
        r, _ = self._first(D["tipo"], T); out["tipo"] = r["valor"] if r else None
        r, _ = self._first(D["formato"], T); out["formato"] = r["valor"] if r else "DIMM"
        r, m = self._first(D["velocidad_mhz"], T); out["velocidad"] = int(m.group(r["grupo"])) if r else None
        mods, gb = 1, None
        kit = D["kit"][0]; m = re.search(kit["patron"], T[0])
        if m: mods, gb = int(m.group(1)), int(m.group(2))
        else:
            m = re.search(D["kit"][1]["patron"], T[0]); gb = int(m.group(1)) if m else None
        out["modulos"] = mods; out["gb_por_modulo"] = gb; out["gb_total"] = mods * gb if gb else None
        return out

    # ---------- enfriamiento
    def enfriamiento(self, p):
        C = self.R["cooling_tiers"]; T = self.textos(p); txt = " ".join(T)
        orden = {k: v["orden"] for k, v in C["niveles"].items()}
        nivel, hits = "stock_suficiente", []
        for d in C["disparadores"]:
            if re.search(d["patron"], txt if d.get("campos") == "completo" else T[0]):
                hits.append(d["id"])
                if orden[d["nivel"]] > orden[nivel]: nivel = d["nivel"]
        ci = C["cooler_incluido"]
        explicit_sin = bool(re.search(ci["no_incluye"][0]["patron"], txt))
        explicit_con = bool(re.search(ci["si_incluye"][0]["patron"], txt))
        model_sin = bool(re.search(ci["no_incluye"][1]["patron"], txt))
        return {"nivel": nivel, "disparadores": hits, "sin_cooler": explicit_sin or (model_sin and not explicit_con)}

    def cooler(self, p):
        C = self.R["cooling_tiers"]; txt = " ".join(self.textos(p))
        r, _ = self._first(C["cooler_clasificacion"]["reglas"], [txt])
        tipo = r["valor"] if r else C["cooler_clasificacion"]["por_defecto"]
        socks = [x["socket"] for x in C["cooler_sockets"]["reglas"] if re.search(x["patron"], txt)]
        m = re.search(C["cooler_clasificacion"]["radiador_mm"]["patron"], txt)
        return {"tipo": tipo, "sockets": socks, "radiador_mm": int(m.group(1)) if m else None}

    # ---------- iGPU
    def igpu(self, p):
        r, _ = self._first(self.R["integrated_graphics"]["reglas"], self.textos(p)[:1])
        return r["veredicto"] if r else None

    # ---------- PSU
    def cpu_w(self, p):
        r, _ = self._first(self.R["psu_watts"]["cpu"]["reglas"], self.textos(p)[:1])
        return (r["w_pico"], r["id"]) if r else (self.R["psu_watts"]["cpu"]["por_defecto"]["w_pico"], "generica")

    def gpu_w(self, p):
        r, _ = self._first(self.R["psu_watts"]["gpu"]["reglas"], self.textos(p))
        return (r["w_tgp"], r["id"]) if r else (self.R["psu_watts"]["gpu"]["por_defecto"]["w_tgp"], "generica")

    def fuente_w(self, p):
        d = self.R["psu_watts"]["deteccion_fuente"]["potencia_w"]
        m = re.search(d["patron"], " ".join(self.textos(p)))
        if not m: return None
        w = int(m.group(d["grupo"])); lo, hi = d["rango_valido"]
        return w if lo <= w <= hi else None

    def psu_estado(self, cpu_p, gpu_p, psu_p):
        F = self.R["psu_watts"]["formula"]
        cw, _ = self.cpu_w(cpu_p)
        gw = 0 if gpu_p is None else self.gpu_w(gpu_p)[0]
        total = cw + gw + F["sistema_base_w"]
        rec_raw = total * (1 + F["margen_seguridad"])
        rec = next((x for x in F["redondeo_comercial_w"] if x >= rec_raw), math.ceil(rec_raw / 100) * 100)
        w = self.fuente_w(psu_p)
        if w is None: return {"estado": None, "total": total, "recomendada": rec}
        estado = "rojo" if w < total else ("amarillo" if w < rec_raw else "verde")
        return {"estado": estado, "total": total, "recomendada": rec, "fuente_w": w}

    # =====================================================================  v2.0.0
    def _t(self, p):
        return " ".join(self.textos(p))

    # ---------- formato placa / gabinete
    def formato_placa(self, p):
        D = self.R["formatos_placa_gabinete"]["mobo_detection"]; t = self._t(p)
        for k in D["detection_order"]:
            if re.search(D[k]["regex"], t): return k
        return "ATX" if self.placa(p)["chipset"] else None

    def formato_gabinete(self, p):
        C = self.R["formatos_placa_gabinete"]["case_detection"]; t = self._t(p)
        rank = {"Mini-ITX": 0, "Micro-ATX": 1, "ATX": 2}
        found = [k for k in rank if re.search(C["explicit"][k]["regex"], t)]
        if found: return max(found, key=rank.get)
        for k, v in C["size_hints_fallback"].items():
            if k != "confidence" and re.search(v, t): return k
        return None

    def compat_formato(self, placa, gabinete):
        comp = self.R["formatos_placa_gabinete"]["compatibility"]
        pf, gf = self.formato_placa(placa), self.formato_gabinete(gabinete)
        if pf is None or gf is None: return {"nivel": "amarillo", "placa": pf, "gabinete": gf}
        return {"nivel": "verde" if pf in comp[gf]["accepts"] else "naranja", "placa": pf, "gabinete": gf}

    # ---------- RAM: ranuras y canal dual
    def canal_dual(self, modulos_totales, slots_placa):
        return modulos_totales == 1 and slots_placa >= 2

    # ---------- M.2
    def m2_puertos(self, p):
        M = self.R["limites_ranuras"]["m2"]; t = self._t(p)
        m = re.search(M["explicit_slot_count_regex"], t)
        if m: return int(next(g for g in m.groups() if g)), "explicito"
        for c in M["chipset_defaults"]:
            if re.search(c["regex"], t): return c["slots"], "chipset"
        ff = self.formato_placa(p)
        if ff: return M["form_factor_defaults"][{"Mini-ITX": "mini_itx", "Micro-ATX": "micro_atx", "ATX": "atx"}[ff]], "formato"
        return None, "desconocido"

    # ---------- solo HDD
    def solo_hdd(self, almacenamiento):
        H = self.R["recomendaciones"]["hdd_only"]; ts = [self._t(p) for p in almacenamiento]
        hdd = any(re.search(H["hdd_regex"], t) for t in ts); ssd = any(re.search(H["ssd_regex"], t) for t in ts)
        return hdd and not ssd

    # ---------- UPS / estabilizador
    def ups(self, cpu_p, gpu_p):
        B = self.R["recomendaciones"]["power_backup"]; F = self.R["psu_watts"]["formula"]
        cw = self.cpu_w(cpu_p)[0] if cpu_p else 0
        gw = self.gpu_w(gpu_p)[0] if gpu_p else 0
        total = cw + gw + F["sistema_base_w"]
        rec = math.ceil(total * (1 + B["safety_margin"]))
        return {"total": total, "recomendada": rec, "tipo": "ups" if total <= B["ups_threshold_watts"] else "ups_o_estabilizador"}

    # ---------- holguras fisicas (mm)
    @staticmethod
    def _num(rx, t):
        m = re.search(rx, t)
        return int(next(g for g in m.groups() if g)) if m else None

    def gpu_largo_mm(self, p):
        for r in self.R["holguras_fisicas"]["gpu"]["length_mm_patterns"]:
            v = self._num(r["regex"], self._t(p))
            if v: return v
        return None

    def gabinete_max_gpu_mm(self, p):
        return self._num(self.R["holguras_fisicas"]["gpu"]["case_max_length_mm_regex"], self._t(p))

    def holgura_gpu(self, gpu_p, case_p):
        g, c = self.gpu_largo_mm(gpu_p), self.gabinete_max_gpu_mm(case_p)
        if g is None or c is None: return {"nivel": "amarillo", "gpu_mm": g, "max_mm": c}
        return {"nivel": "naranja" if g > c else "verde", "gpu_mm": g, "max_mm": c}

    def holgura_cooler(self, cooler_p, case_p):
        C = self.R["holguras_fisicas"]["cooler"]; tc, tg = self._t(cooler_p), self._t(case_p)
        rad, rmax = self._num(C["aio_radiator_mm_regex"], tc), self._num(C["case_max_radiator_mm_regex"], tg)
        alto, amax = self._num(C["height_mm_regex"], tc), self._num(C["case_max_height_mm_regex"], tg)
        malo = (rad and rmax and rad > rmax) or (alto and amax and alto > amax)
        conocido = (rad and rmax) or (alto and amax)
        return {"nivel": "naranja" if malo else ("verde" if conocido else "amarillo"), "radiador": (rad, rmax), "altura": (alto, amax)}

    # ---------- conectores y calidad de fuente
    def conectores(self, gpu_p, psu_p):
        C = self.R["conectores_poder"]; tg, tp = self._t(gpu_p), self._t(psu_p)
        req16 = bool(re.search(C["gpu_16_pin_required_regex"], tg)); has16 = bool(re.search(C["psu_16_pin_present_regex"], tp))
        reqgold = bool(re.search(C["gpu_gold_required_regex"], tg)); gold = bool(re.search(C["psu_gold_certification_regex"], tp))
        basic = bool(re.search(C["psu_basic_certification_regex"], tp))
        return {"falta_16pin": req16 and not has16, "falta_gold": reqgold and not gold, "calidad_dudosa": req16 and (basic or not gold)}

    # ---------- selector de modelos 3D
    def modelo_3d(self, categoria, p):
        for e in self.R["modelos_3d"].get(categoria, []):
            if re.search(e["patron"], self._t(p)): return e["variante"], e["archivo"]
        return None
