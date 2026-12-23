#!/usr/bin/env python3
"""Creates the version tags and releases of CubicDreams - Mob Map Icons on GitHub, oldest first.

Usage: python3 -I publish-releases.py OWNER/REPO KEYFILE [LAST_VERSION]
KEYFILE holds a GitHub key with "Contents: read and write" for this one repository.
Needs only Python 3. Safe to run again: finished versions are skipped, missing files are added.
Older versions get one line in their text that points to the newest one; nothing else is changed or deleted.
It never prints the key, and stops if the repository isn't private,
unless PUBLIC=yes is set.
"""
import hashlib, json, os, sys, time, urllib.error, urllib.request
API = os.environ.get("GH_API", "https://api.github.com")          # both only changed for the trial run
UPLOADS = os.environ.get("GH_UPLOADS", "https://uploads.github.com")
PAUSE = float(os.environ.get("PAUSE", "3"))
repo, keyfile = sys.argv[1], sys.argv[2]
last = sys.argv[3] if len(sys.argv) > 3 else None
here = os.path.dirname(os.path.abspath(__file__))
key = open(keyfile).read().strip()

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a): return None                    # a renamed repository must be given by its new name
opener = urllib.request.build_opener(NoRedirect)

def call(method, url, data=None, kind="application/json"):
    body = data if isinstance(data, (bytes, type(None))) else json.dumps(data).encode()
    r = urllib.request.Request(url, data=body, method=method, headers={
        "Authorization": "Bearer " + key, "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "release-script", "Content-Type": kind})
    try:
        with opener.open(r, timeout=120) as a: return json.load(a)
    except urllib.error.HTTPError as e:
        if e.code == 404 and method == "GET": return None
        sys.exit(f"Stop: GitHub answered {e.code} to {method} {url.split('?')[0]}: {e.read()[:300].decode('utf8', 'replace')}")

info = call("GET", f"{API}/repos/{repo}")
if not info: sys.exit("Stop: repository not found, or the key has no access to it.")
if not info["private"] and os.environ.get("PUBLIC") != "yes": sys.exit("Stop: the repository is public. Set PUBLIC=yes if that is intended.")
versions = [l.split() for l in open(f"{here}/versions.txt") if l.strip()]
newest = versions[-1][0]
if last: versions = versions[:[v[0] for v in versions].index(last) + 1]
sums = {l.split()[1].lstrip("*"): l.split()[0] for l in open(f"{here}/jars/SHA256SUMS.txt")}
files = {}
for tag, _ in versions:                                            # check every file before anything is created
    jar = f"cubicdreams_mob_map_icons-1.21.1-{tag[1:]}.jar"
    data = open(f"{here}/jars/{jar}", "rb").read()
    if hashlib.sha256(data).hexdigest() != sums[jar]: sys.exit(f"Stop: {jar} is damaged.")
    files[tag] = {jar: data, "SHA256SUMS.txt": f"{sums[jar]}  {jar}\n".encode()}

POINTER = f"*This is an older version. Playing? Take the [newest version](https://github.com/{repo}/releases/latest) instead.*"
bad = 0
for tag, commit in versions:
    rel = call("GET", f"{API}/repos/{repo}/releases/tags/{tag}")
    new = rel is None
    if new:
        rel = call("POST", f"{API}/repos/{repo}/releases", {"tag_name": tag, "target_commitish": commit,
            "name": f"CubicDreams - Mob Map Icons {tag[1:]}", "body": open(f"{here}/notes/{tag}.md", encoding="utf8").read(),
            "make_latest": "true" if tag == newest else "false"})
    if tag != newest and POINTER not in (rel["body"] or ""):         # players should not pick an old version by accident
        rel = call("PATCH", f"{API}/repos/{repo}/releases/{rel['id']}", {"body": POINTER + "\n\n" + (rel["body"] or ""), "make_latest": "false"})
        time.sleep(PAUSE / 2)
    have = {a["name"]: a["size"] for a in rel["assets"]}
    for name, data in files[tag].items():
        if name not in have:
            a = call("POST", f"{UPLOADS}/repos/{repo}/releases/{rel['id']}/assets?name={name}", data, "application/octet-stream")
            have[name] = a["size"]
    ref = call("GET", f"{API}/repos/{repo}/commits/{tag}")
    ok = bool(ref) and ref["sha"] == commit and all(have[n] == len(d) for n, d in files[tag].items())
    bad += not ok
    print(tag, "created" if new else "already there", "" if ok else "PROBLEM: tag or file differs", flush=True)
    if new: time.sleep(PAUSE)
print("All good." if not bad else f"{bad} versions need a look.")
sys.exit(bool(bad))
