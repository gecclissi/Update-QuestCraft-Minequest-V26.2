import json, re, io, zipfile, urllib.request, sys, os

# Curated mods list to audit. Defaults to the repo's config/mods.json; override via argv:
#   python audit_deps.py [path/to/mods.json]
_HERE = os.path.dirname(os.path.abspath(__file__))
MODS = sys.argv[1] if len(sys.argv) > 1 else os.path.join(_HERE, "..", "..", "config", "mods.json")

def norm(v):
    # strip build metadata (+...)
    v = v.split('+')[0]
    # strip leading mcX.Y.Z- prefix if present (e.g. mc1.21.11-0.8.13)
    m = re.match(r'^mc[0-9].*?-(.*)$', v)
    if m: v = m.group(1)
    # strip trailing loader tag (e.g. 0.8.13-fabric) which is NOT a semver prerelease
    v = re.sub(r'-(fabric|forge|neoforge|quilt)$', '', v, flags=re.I)
    return v

def parse(v):
    v = norm(v)
    pre = ''
    if '-' in v:
        base, pre = v.split('-', 1)
    else:
        base = v
    nums = []
    for p in base.split('.'):
        try: nums.append(int(re.sub(r'[^0-9].*','',p)))
        except: nums.append(0)
    while len(nums) < 3: nums.append(0)
    return (nums[0], nums[1], nums[2], pre)

def cmp_ver(a, b):
    pa, pb = parse(a), parse(b)
    for i in range(3):
        if pa[i] != pb[i]: return -1 if pa[i] < pb[i] else 1
    # prerelease: absence > presence
    if pa[3] == pb[3]: return 0
    if pa[3] == '': return 1
    if pb[3] == '': return -1
    return -1 if pa[3] < pb[3] else 1

def satisfies(actual, constraint):
    # handle ">=x", "*", "x", ranges with spaces
    constraint = constraint.strip()
    if constraint in ('*',''): return True
    ok = True
    for part in constraint.split():
        m = re.match(r'^(>=|<=|>|<|=|\^|~)?\s*(.+)$', part)
        if not m: continue
        op, ver = m.group(1) or '>=', m.group(2)
        c = cmp_ver(actual, ver)
        if op in ('>=','^','~') and not (c >= 0): ok = False
        elif op == '>' and not (c > 0): ok = False
        elif op == '<=' and not (c <= 0): ok = False
        elif op == '<' and not (c < 0): ok = False
        elif op == '=' and not (c == 0): ok = False
    return ok

def get_dep_sodium(url):
    try:
        req = urllib.request.Request(url, headers={'User-Agent':'audit'})
        data = urllib.request.urlopen(req, timeout=60).read()
        z = zipfile.ZipFile(io.BytesIO(data))
        fmj = json.loads(z.read('fabric.mod.json').decode('utf-8', 'replace'))
        dep = (fmj.get('depends') or {}).get('sodium')
        return dep, fmj.get('version')
    except Exception as e:
        return f"ERR:{e}", None

data = json.load(open(MODS, encoding='utf-8'))
versions = data['versions'] if isinstance(data, dict) else data
problems = []
for ver in versions:
    name = ver.get('name')
    mods = []
    for key in ('coreMods','defaultMods'):
        mods += ver.get(key) or []
    sod = {m.get('slug'): m for m in mods if m.get('slug') in ('Sodium','Sodium-Extra','Reeses-Sodium-Options')}
    if 'Sodium' not in sod:
        continue
    sodium_ver = sod['Sodium'].get('version','')
    line = f"[{name}] Sodium={norm(sodium_ver)}"
    for dep_slug in ('Sodium-Extra','Reeses-Sodium-Options'):
        if dep_slug in sod:
            url = sod[dep_slug].get('download_link','')
            if url.startswith('bundled:'):
                line += f" | {dep_slug}=bundled(skip)"; continue
            dep, depver = get_dep_sodium(url)
            if isinstance(dep,str) and dep.startswith('ERR'):
                line += f" | {dep_slug}={dep}"
                problems.append((name, dep_slug, dep))
            elif dep is None:
                line += f" | {dep_slug}(v{depver}) no-sodium-dep"
            else:
                ok = satisfies(sodium_ver, dep)
                mark = 'OK' if ok else 'CONFLICT'
                line += f" | {dep_slug}(v{depver}) needs '{dep}' -> {mark}"
                if not ok:
                    problems.append((name, dep_slug, f"needs {dep}, have {norm(sodium_ver)}"))
    print(line)

print("\n==== PROBLEMS ====")
if problems:
    for p in problems: print("  CONFLICT", p)
    sys.exit(2)
else:
    print("  none - all versions consistent")
