#!/usr/bin/env python3
"""Переносит справочники из cruze_knowledge.h (ПК-версия) в assets/kb.json для Android.
Один источник данных: правки артикулов делаются в .h, затем этот скрипт пересобирает kb.json."""
import re, json, sys

src = open(sys.argv[1], encoding='utf-8').read()
CONSTS = {'CAT_TO_FILTERS': 0, 'CAT_CRUZE_FIXES': 1, 'CAT_FLUIDS_SPEC': 2, 'CAT_BRAKES_SUSP': 3,
          'CAT_ENGINE_ELEC': 4, 'CAT_BULBS_WHEELS': 5, 'CAT_CUSTOM': 6,
          'ENG_18_141': 0, 'ENG_16_124': 1, 'ENG_16_109': 2,
          'EM_ECOTEC': 3, 'EM_F16D3': 4, 'EM_ALL': 7, 'EM_16_ALL': 6}


def skip_str(s, j):
    """j указывает на открывающую кавычку; вернуть индекс после закрывающей."""
    j += 1
    while s[j] != '"':
        j += 2 if s[j] == '\\' else 1
    return j + 1


def strip_comments(s):
    out = []; i = 0; n = len(s)
    while i < n:
        if s[i] == "'":                      # символьный литерал вроде '"' или ','
            j = i + 1
            while s[j] != "'":
                j += 2 if s[j] == '\\' else 1
            out.append(s[i:j + 1]); i = j + 1
        elif s[i] == '"':
            j = skip_str(s, i); out.append(s[i:j]); i = j
        elif s.startswith('//', i):
            j = s.find('\n', i); i = n if j < 0 else j
        elif s.startswith('/*', i):
            i = s.find('*/', i) + 2
        else:
            out.append(s[i]); i += 1
    return ''.join(out)


def value(t):
    if t == 'true': return True
    if t == 'false': return False
    try: return int(t)
    except ValueError: pass
    try: return float(t)
    except ValueError: pass
    expr = t
    for k, v in CONSTS.items():
        expr = re.sub(r'\b%s\b' % k, str(v), expr)
    if not re.fullmatch(r'[0-9 ()<|+\-]+', expr):
        raise SystemExit('не понимаю значение: %r' % t)
    return eval(expr)


def tokenize(body):
    toks = []; i = 0; n = len(body)
    while i < n:
        c = body[i]
        if c.isspace(): i += 1; continue
        if c in '{},': toks.append(c); i += 1; continue
        if c == 'L' and i + 1 < n and body[i + 1] == '"': i += 1; continue
        if c == '"':
            j = i + 1; buf = []
            while body[j] != '"':
                if body[j] == '\\':
                    e = body[j + 1]
                    buf.append({'n': '\n', '"': '"', '\\': '\\', 't': '\t'}.get(e, e)); j += 2
                else:
                    buf.append(body[j]); j += 1
            s = ''.join(buf)
            if toks and isinstance(toks[-1], tuple) and toks[-1][0] == 's':
                toks[-1] = ('s', toks[-1][1] + s)      # склейка соседних литералов
            else:
                toks.append(('s', s))
            i = j + 1; continue
        m = re.match(r'[^,{}"]+', body[i:])
        t = m.group(0); i += len(t); t = t.strip()
        if t: toks.append(('v', value(t)))
    return toks


def array(name):
    m = re.search(r'%s\[\]\s*=\s*\{' % name, src)
    if not m: raise SystemExit('нет массива ' + name)
    i = m.end(); depth = 1; j = i
    while depth:
        if src[j] == '"': j = skip_str(src, j); continue
        if src[j] == '{': depth += 1
        elif src[j] == '}': depth -= 1
        j += 1
    rows = []; cur = None
    for t in tokenize(src[i:j - 1]):
        if t == '{': cur = []
        elif t == '}': rows.append([x[1] for x in cur]); cur = None
        elif t == ',': pass
        else: cur.append(t)
    return rows


src = strip_comments(src)
spec = {
    'parts': ('CRUZE_PARTS_DB', ['cat', 'eng', 'gbx', 'name', 'oemBrand', 'oem', 'altBrand', 'alt', 'note', 'verified']),
    'diy': ('CRUZE_DIY', ['title', 'subtitle', 'eng', 'minutes', 'difficulty', 'interval', 'tools', 'parts', 'steps', 'warn', 'reference']),
    'codes': ('CRUZE_CODES_DB', ['obd', 'sev', 'code', 'title', 'advice']),
    'cities': ('RU_CITIES', ['name', 'lat', 'lon']),
}
out = {}
for key, (arr, fields) in spec.items():
    rows = array(arr)
    for r in rows:
        if len(r) != len(fields): raise SystemExit('%s: неверная строка %r' % (key, r))
    out[key] = [dict(zip(fields, r)) for r in rows]
json.dump(out, open(sys.argv[2], 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print(' '.join('%s=%d' % (k, len(v)) for k, v in out.items()))
