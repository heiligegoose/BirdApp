#!/usr/bin/env python3
"""Puts better information into the bird data, from almost any file.

  python3 replace.py                               what is filled in, and from which source
  python3 replace.py --map m.json new.csv          show what would change (nothing is saved)
  python3 replace.py --map m.json new.csv --save   save it

The new file may be .csv, .tsv, .json, .geojson, .xlsx or .db/.sqlite. The map file (see
maps/example.json) says which of its columns belongs to which of ours. README.md explains both.
"""
import argparse, csv, json, os, re, sqlite3, sys, unicodedata

HERE = os.path.dirname(os.path.abspath(__file__))
BIRDS, SHEET, RANGES = (os.path.join(HERE, n) for n in ('app/birds.json', 'birds.csv', 'app/ranges.geojson'))
# every field a bird has, and what kind of value it holds
FIELDS = {'id': 'text', 'names.af': 'text', 'names.en': 'text', 'names.scientific': 'text', 'names.scientific_other': 'list',
          'external_ids.my_list_export': 'number', 'external_ids.ebird': 'text', 'group': 'text', 'family': 'text', 'size_cm': 'number',
          'identify.size_step': 'number', 'identify.colours': 'list', 'identify.seen_at': 'list',
          'months.present': 'months', 'months.breeding': 'months',
          **{f'text.{lang}.{part}': 'text' for lang in ('af', 'en') for part in ('sexes', 'juvenile', 'status', 'habitat', 'food', 'call')},
          'media.picture': 'text', 'media.picture_is_outline': 'yes/no', 'media.call_audio': 'text'}
MONTHS = {m: i % 12 + 1 for i, m in enumerate('jan feb mar apr may jun jul aug sep oct nov dec jan feb maa apr mei jun jul aug sep okt nov des'.split())}


def get(record, path):
    """Reads 'a.b.c' from nested data; a column whose own name has dots in it works too."""
    if isinstance(record, dict) and path in record:
        return record[path]
    for key in path.split('.'):
        if isinstance(record, list) and key.isdigit() and int(key) < len(record):
            record = record[int(key)]
        elif isinstance(record, dict):
            record = record.get(key)
        else:
            return None
    return record


def put(record, path, value):
    *parents, last = path.split('.')
    for key in parents:
        record = record.setdefault(key, {})
    record[last] = value


def same(text):
    """Names compare equal whatever their capitals, accents, hyphens or apostrophes."""
    text = unicodedata.normalize('NFD', str(text).lower())
    return ' '.join(re.sub(r"[^a-z0-9 ]", '', re.sub(r'[-_]', ' ', text)).split())


def month(word):
    word = str(word).strip().lower()
    number = int(word) if word.isdigit() else MONTHS.get(word[:3])
    if not number or number > 12:
        raise ValueError(f'"{word}" is not a month')
    return number


def convert(value, kind):
    """Turns whatever the source holds into the kind of value our field needs. Empty gives None."""
    if value is None or (isinstance(value, str) and not value.strip()):
        return None
    if kind == 'text':
        return str(value).strip()
    if kind == 'number':
        found = re.search(r'-?\d+(?:[.,]\d+)?', str(value))
        if not found:
            raise ValueError(f'"{value}" is not a number')
        number = float(found[0].replace(',', '.'))
        return int(number) if number == int(number) else number
    if kind == 'yes/no':
        return value if isinstance(value, bool) else str(value).strip().lower() in ('1', 'true', 'yes', 'ja')
    parts = value if isinstance(value, list) else [p for p in re.split(r'[;,|]', str(value)) if p.strip()]
    if kind == 'list':
        return [str(p).strip() for p in parts]
    if isinstance(value, list) and len(parts) == 12 and all(isinstance(p, (bool, int)) and p in (0, 1) for p in parts):
        return [i + 1 for i, p in enumerate(parts) if p]          # twelve yes/no values, January first
    months = []
    for part in parts:
        ends = [month(p) for p in re.split(r'\s*(?:-|–|\bto\b|\btot\b)\s*', str(part).strip())]
        first, last = ends[0], ends[-1]
        months += range(first, last + 1) if first <= last else [*range(first, 13), *range(1, last + 1)]
    return sorted(set(months))


def read(path, inside=None):
    """Any supported file, as a list of records."""
    kind = os.path.splitext(path)[1].lower()
    if kind in ('.csv', '.tsv', '.txt'):
        with open(path, encoding='utf-8-sig', newline='') as f:
            first = f.readline(); f.seek(0)
            return list(csv.DictReader(f, delimiter=max('\t;,', key=first.count)))
    if kind in ('.json', '.geojson'):
        with open(path, encoding='utf-8-sig') as f:
            data = json.load(f)
        data = get(data, inside) if inside else data.get('features', data) if isinstance(data, dict) else data
        if isinstance(data, dict):                                # {"some id": {...}, ...}
            data = [{'_key': k, **v} for k, v in data.items() if isinstance(v, dict)]
        if not isinstance(data, list):
            sys.exit('No list of birds found in that file. Say where it is with "inside" in the map file.')
        return data
    if kind == '.xlsx':
        import openpyxl                                           # pip install openpyxl
        book = openpyxl.load_workbook(path, read_only=True, data_only=True)
        rows = (book[inside] if inside else book.active).iter_rows(values_only=True)
        heads = [str(h or '') for h in next(rows)]
        return [dict(zip(heads, r)) for r in rows if any(c is not None for c in r)]
    if kind in ('.db', '.sqlite', '.sqlite3'):
        base = sqlite3.connect(f'file:{os.path.abspath(path)}?mode=ro', uri=True); base.row_factory = sqlite3.Row
        tables = [r[0] for r in base.execute("select name from sqlite_master where type in ('table','view')")]
        if inside not in tables:
            sys.exit(f'Say which table to use with "inside" in the map file. This database has: {", ".join(tables)}')
        return [dict(r) for r in base.execute(f'select * from "{inside}"')]
    sys.exit(f'Cannot read {kind or "that kind of"} files. Use csv, tsv, json, geojson, xlsx, db or sqlite.')


def write(data, ranges):
    """birds.json is the master copy; birds.csv is the same thing for reading and editing as a sheet."""
    files = {BIRDS: json.dumps(data, ensure_ascii=False, indent=1) + '\n',
             RANGES: '{"type":"FeatureCollection","features":[\n' + ',\n'.join(json.dumps(f, ensure_ascii=False, separators=(',', ':')) for f in ranges) + '\n]}\n'}
    for path, text in files.items():
        with open(path + '.new', 'w', encoding='utf-8') as f:
            f.write(text)
        os.replace(path + '.new', path)
    with open(SHEET, 'w', encoding='utf-8-sig', newline='') as f:  # the -sig lets Excel show ë and ê
        sheet = csv.writer(f); sheet.writerow(FIELDS)
        for bird in data['birds']:
            cells = [get(bird, p) for p in FIELDS]
            sheet.writerow(['' if c is None else ';'.join(map(str, c)) if isinstance(c, list) else c for c in cells])


def report(data, ranges):
    birds = data['birds']; print(f'{len(birds)} birds, {len(ranges)} range maps\n')
    print(f'{"field":32}{"filled":>7}   source')
    for path in [p for p in FIELDS if p != 'id'] + ['range map']:
        count = {}
        for bird in birds:
            if path == 'range map':
                source = next((r['properties']['source'] for r in ranges if r['id'] == bird['id']), None)
            else:
                source = bird['sources'].get(path, bird['sources']['default']) if get(bird, path) not in (None, []) else None
            if source:
                count[source] = count.get(source, 0) + 1
        print(f'{path:32}{sum(count.values()):>7}   ' + ', '.join(f'{s} {n}' if len(count) > 1 else s for s, n in count.items()))


def main():
    ask = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ask.add_argument('file', nargs='?'); ask.add_argument('--map'); ask.add_argument('--save', action='store_true')
    ask = ask.parse_args()
    with open(BIRDS, encoding='utf-8') as f:
        data = json.load(f)
    with open(RANGES, encoding='utf-8') as f:
        ranges = json.load(f)['features']
    if not ask.file:
        report(data, ranges)
        return
    if not ask.map:
        sys.exit('Give a map file too: python3 replace.py --map maps/example.json ' + ask.file)
    with open(ask.map, encoding='utf-8') as f:
        plan = json.load(f)
    fields = {theirs: to if isinstance(to, dict) else {'to': to} for theirs, to in plan['fields'].items()}
    for theirs, to in fields.items():
        if to['to'] not in FIELDS and to['to'] != 'range':
            sys.exit(f'"{to["to"]}" is not one of our fields. They are: {", ".join(FIELDS)}, range')
    source = plan['source']['id']; birds = data['birds']; by_id = {b['id']: b for b in birds}; shapes = {r['id']: r for r in ranges}
    look = {}                                                     # (our field, simplified value) -> bird
    for bird in birds:
        for path in plan['match'].values():
            values = [get(bird, path)] + (bird['names']['scientific_other'] if path == 'names.scientific' else [])
            for value in values:
                if value not in (None, ''):
                    look.setdefault((path, same(value)), bird)
    rows = read(ask.file, plan.get('inside')); changed, untouched, unknown, bad, matched, added = {}, 0, [], [], set(), 0
    for row in rows:
        keys = {path: get(row, theirs) for theirs, path in plan['match'].items()}
        bird = next((look[p, same(v)] for p, v in keys.items() if v not in (None, '') and (p, same(v)) in look), None)
        if not bird and plan.get('add_new_birds'):
            name = keys.get('names.en') or next((get(row, t) for t, to in fields.items() if to['to'] == 'names.en'), None)
            if name:
                bird = {'id': same(name).replace(' ', '-')}
                for path, kind in FIELDS.items():
                    if path != 'id':
                        put(bird, path, [] if kind in ('list', 'months') else None)
                bird['sources'] = {'default': source}
                for path, value in keys.items():
                    if path != 'id' and value not in (None, ''):
                        put(bird, path, convert(value, FIELDS[path]))
                        look[path, same(value)] = bird
                if bird['id'] not in by_id:
                    birds.append(bird); by_id[bird['id']] = bird; added += 1
        if not bird:
            unknown.append(' / '.join(str(v) for v in keys.values() if v) or '(empty row)')
            continue
        matched.add(bird['id'])
        for theirs, to in fields.items():
            value, path = get(row, theirs), to['to']
            if path == 'range':
                if value:
                    old = shapes.get(bird['id'])
                    if not old or old['geometry'] != value:
                        new = {'type': 'Feature', 'id': bird['id'], 'properties': {'bird_id': bird['id'], 'scientific': bird['names']['scientific'], 'source': source}, 'geometry': value}
                        ranges[:] = [new if r is old else r for r in ranges] if old else ranges + [new]
                        shapes[bird['id']] = new; changed.setdefault(path, []).append((bird, 'old map', 'new map'))
                continue
            swap = to.get('values')                               # their words -> ours, such as "Aves de rapina" -> "roofvoels"
            if swap and value is not None:
                value = [swap.get(str(v).strip(), v) for v in (value if isinstance(value, list) else re.split(r'[;,|]', str(value)))] if FIELDS[path] == 'list' else swap.get(str(value).strip(), value)
            try:
                value = convert(value, FIELDS[path])
            except ValueError as why:
                bad.append(f'{bird["names"]["en"]}, {theirs}: {why}'); continue
            if value is None:                                     # an empty cell never wipes what we have
                continue
            if value == get(bird, path):
                untouched += 1
                if plan.get('mark_unchanged') is False:            # for our own sheet: only real edits get a new source
                    continue
            else:
                changed.setdefault(path, []).append((bird, get(bird, path), value)); put(bird, path, value)
            if bird['sources']['default'] != source:
                bird['sources'][path] = source
    data['sources'][source] = {k: v for k, v in plan['source'].items() if k != 'id'}
    print(f'{len(rows)} rows read, {len(matched)} birds matched' + (f' ({added} of them new)' if added else ''))
    for path, list_ in changed.items():
        bird, old, new = list_[0]; short = lambda v: (str(v)[:48] + '…') if len(str(v)) > 49 else str(v)
        print(f'  {path}: {len(list_)} changed, such as {bird["names"]["en"]}: {short(old)} -> {short(new)}')
    if untouched:
        print(f'  {untouched} values were already the same')
    for title, list_ in (('No bird of ours matches', unknown), ('Could not use', bad)):
        if list_:
            print(f'{title} ({len(list_)}): ' + '; '.join(list_[:8]) + (' …' if len(list_) > 8 else ''))
    left = len(birds) - len(matched)
    if left:
        print(f'{left} of our birds are not in this file and keep what they had')
    if ask.save:
        write(data, ranges); print('Saved in birds.json, birds.csv and ranges.geojson.')
    else:
        print('Nothing saved yet. Add --save to keep these changes.')


if __name__ == '__main__':
    main()
