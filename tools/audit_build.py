"""يفحص ناتج البناء الفعلي: أذونات البيان المدمج، المكوّنات، المكتبات، وحجم الصوت. يفشل عند مخالفة."""
import re
import subprocess
import sys
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parents[1]
out = root / "app/build/outputs"
lines, bad = [], []


def manifest(variant):
    found = list((root / "app/build/intermediates/merged_manifest" / variant).rglob("AndroidManifest.xml"))
    assert found, f"no merged manifest for {variant}"
    return found[0].read_text(encoding="utf-8")


for variant in ("demoDebug", "storeRelease"):
    xml = manifest(variant)
    pkg = re.search(r'package="([^"]+)"', xml).group(1)
    perms = sorted(set(re.findall(r'<uses-permission[^>]*android:name="([^"]+)"', xml)))
    parts = sorted(set(re.findall(r"<(activity|service|receiver|provider)\b[^>]*?android:name=\"([^\"]+)\"", xml, re.S)))
    lines += [f"[{variant}] {pkg}", "permissions: " + (", ".join(perms) or "none")]
    lines += [f"  {kind}: {name}" for kind, name in parts]
    for p in perms:
        # إذن داخلي توقيعي تضيفه AndroidX ولا يمنح وصولًا لبيانات.
        if not p.endswith("DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"):
            bad.append(f"{variant}: permission {p}")
    if 'android:allowBackup="false"' not in xml:
        bad.append(f"{variant}: allowBackup")

deps = subprocess.run(
    [str(root / "gradlew"), "-q", ":app:dependencies", "--configuration", "storeReleaseRuntimeClasspath"],
    cwd=root, capture_output=True, text=True, check=True,
).stdout
groups = sorted(set(re.findall(r"[+\\]--- ([\w.\-]+):[\w.\-]+", deps)))
lines.append("dependency groups: " + ", ".join(groups))
allowed = ("androidx.", "org.jetbrains", "com.google.guava", "org.jspecify")
bad += [f"dependency {g}" for g in groups if not g.startswith(allowed)]

for f in sorted(out.rglob("*.apk")) + sorted(out.rglob("*.aab")):
    z = zipfile.ZipFile(f)
    voice = [i for i in z.infolist() if "assets/voice/" in i.filename]
    signed = any(n.startswith("META-INF/") and n.endswith((".RSA", ".EC", ".DSA")) for n in z.namelist())
    lines.append(f"{f.name}: {f.stat().st_size} bytes, voice clips {len(voice)}, jar signature {'yes' if signed else 'no'}")
report = "\n".join(lines + ["RESULT: " + ("; ".join(bad) if bad else "ok"), ""])
(out / "audit.txt").write_text(report, encoding="utf-8")
print(report)
sys.exit(1 if bad else 0)
