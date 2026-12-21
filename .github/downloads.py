import json
import re
import subprocess
from pathlib import Path

repo = "III85III/Free-Vpn"
base = "https://github.com/" + repo
exe, portable, apk, sums = names = ("ONYX-VPN-Setup.exe", "ONYX-Windows-x64.zip", "ONYX-VPN.apk", "SHA256SUMS.txt")
pages = json.loads(subprocess.check_output([
    "gh", "api", "--paginate", "--slurp", f"repos/{repo}/releases?per_page=100"
]))
assets = {}
for r in sorted((r for page in pages for r in page if r.get("published_at")),
                key=lambda r: r["published_at"], reverse=True):
    tag = r["tag_name"]
    if r["draft"] or r["prerelease"] or not re.fullmatch(r"v?\d+(?:\.\d+){2,3}", tag):
        continue
    for a in r["assets"]:
        if a["state"] == "uploaded" and a["size"] > 0 and a["name"] in names:
            assets.setdefault(a["name"], tag)
if not all(n in assets for n in names[:3]):
    raise SystemExit("Missing stable downloads. Check release filenames.")

def link(name):
    return f"{base}/releases/download/{assets[name]}/{name}"

rows = ["### 📥 Direct Downloads", "", "| Platform | Version | Download |", "| --- | --- | --- |"]
for platform, kind, name in [("Windows 10/11 x64", "Installer (.exe)", exe),
                             ("Windows x64 portable", "Portable (.zip)", portable),
                             ("Android 8.0+", "Universal APK (.apk)", apk)]:
    tag = assets[name]
    rows.append(f"| {platform} | [{tag}]({base}/releases/tag/{tag}) | **[{kind}]({link(name)})** |")
rows += ["", f"[View all releases]({base}/releases)"]
if assets.get(sums) and assets[sums] in [assets[n] for n in names[:3]]:
    rows[-1] += f" · [SHA-256 ({assets[sums]})]({link(sums)})"
for path in [Path(".github/README.md"), *Path(".").glob("README*.md")]:
    text = path.read_text(encoding="utf-8")
    if path.parent.name == ".github":
        start = text.index("### 📥 Direct Downloads")
        end = text.index("## Core Capabilities", start)
        text = text[:start] + "\n".join(rows) + "\n\n" + text[end:]
    else:
        for name in names[:3]:
            pattern = re.escape(base) + r"/releases/(?:latest/download|download/[^/\s]+)/" + re.escape(name)
            text = re.sub(pattern, link(name), text)
    path.write_text(text, encoding="utf-8", newline="\n")
print(assets)
